package net.ty.createcraftedbeginning.gas.network.segment.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AtmosphericPumpExhaust {
    private static final long UNAVAILABLE_PRESSURE_PA = -1;

    private final ServerLevel level;
    private final AirtightPumpBlockEntity pump;
    private final Direction face;
    private final BlockPos mouthPos;
    private final int axialFaces;
    private long previousAmbientPressurePa = UNAVAILABLE_PRESSURE_PA;
    private long previousRatedFlowGuPerTick;
    private long previousBoostPa;

    public AtmosphericPumpExhaust(ServerLevel level, AirtightPumpBlockEntity pump, Direction face) {
        this.level = level;
        this.pump = pump;
        this.face = face;
        mouthPos = pump.getBlockPos().relative(face);
        axialFaces = 1 << face.ordinal() | 1 << face.getOpposite().ordinal();
    }

    public boolean sampleChanged() {
        long ambientPressurePa = readAmbientPressurePa();
        long ratedFlowGuPerTick = pump.getPumpFlowRateLimit();
        long boostPa = pump.getPumpMaxPressureBoostPa();
        boolean changed = ambientPressurePa != previousAmbientPressurePa || ratedFlowGuPerTick != previousRatedFlowGuPerTick || boostPa != previousBoostPa;
        previousAmbientPressurePa = ambientPressurePa;
        previousRatedFlowGuPerTick = ratedFlowGuPerTick;
        previousBoostPa = boostPa;
        return changed;
    }

    public void exchange(long now, GasPressureTransferEndpoint source, BlockPos inventoryPos, long boundaryLimitGu, Predicate<GasStack> availableForGas, ObjLongConsumer<GasStack> receipt) {
        long ratedFlowGuPerTick = pump.getPumpFlowRateLimit();
        if (ratedFlowGuPerTick <= 0) {
            return;
        }

        GasStack gas = source.getGasStack();
        if (gas.isEmpty()) {
            return;
        }

        long ambientPressurePa = readAmbientPressurePa();
        if (ambientPressurePa == UNAVAILABLE_PRESSURE_PA) {
            return;
        }

        long boostPa = pump.getPumpMaxPressureBoostPa();
        long quotedDeliveryGu = pump.getDeliveredThisTick(now);
        long assistRoomGu = Math.max(0, ratedFlowGuPerTick - quotedDeliveryGu);
        double sourcePressurePa = source.getDrainPressurePa(gas);
        long naturalFlowGu = 0;
        if (assistRoomGu < boundaryLimitGu && sourcePressurePa > ambientPressurePa) {
            naturalFlowGu = GasPressureTransferService.transferPassive(source, AtmosphericSink.at(ambientPressurePa), boundaryLimitGu, GasAction.SIMULATE).transferableAmount();
        }

        boolean usesAssistBudget = naturalFlowGu <= assistRoomGu;
        long transferLimitGu = Math.min(boundaryLimitGu, usesAssistBudget ? assistRoomGu : naturalFlowGu);
        long drainFloorPa = usesAssistBudget ? Math.max(GasPressure.VACUUM_PA, ambientPressurePa - boostPa) : ambientPressurePa;
        long releasePressurePa = GasPressureLimits.clampToHardLimit(GasPressure.floor(sourcePressurePa) + boostPa);
        long emittedGu = GasPressureTransferService.transferPassiveAtomically(source, AtmosphericSink.at(drainFloorPa), transferLimitGu, () -> availableForGas.test(gas) && pump.getPumpFlowRateLimit() == ratedFlowGuPerTick && pump.getPumpMaxPressureBoostPa() == boostPa && readAmbientPressurePa() == ambientPressurePa && (!usesAssistBudget || pump.getDeliveredThisTick(now) == quotedDeliveryGu), custody -> custody.settleAndRetain(amount -> settleExhaustDelivery(now, gas, releasePressurePa, amount, receipt), entry -> UnresolvedGasCustody.retainTransfer(level, inventoryPos, mouthPos, entry)));
        settleExhaustDelivery(now, gas, releasePressurePa, emittedGu, receipt);
    }

    private void settleExhaustDelivery(long now, GasStack gas, long releasePressurePa, long emittedGu, ObjLongConsumer<GasStack> receipt) {
        GasPressureTransferService.settleConfirmedDelivery(emittedGu, amount -> GasPressureTransferService.settleConfirmedDelivery(amount, confirmed -> pump.recordDelivery(now, confirmed), confirmed -> receipt.accept(gas, confirmed)), amount -> pump.releaseExhaust(level, GasReleaseRequest.directional(gas.copyWithAmount(amount), pump.getBlockPos(), face, GasReleaseCause.ATMOSPHERIC_OUTLET, releasePressurePa)));
    }

    private long readAmbientPressurePa() {
        BlockPos pumpPos = pump.getBlockPos();
        if (!GasNetworkChunks.isLoaded(level, pumpPos) || !GasNetworkChunks.isLoaded(level, mouthPos) || level.getBlockEntity(pumpPos) != pump) {
            return UNAVAILABLE_PRESSURE_PA;
        }

        BlockState state = pump.getBlockState();
        if (!AirtightPumpBlock.isMechanicalPump(state) || state.getValue(AirtightPumpBlock.FACING) != face || !GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, mouthPos).blockPos())) {
            return UNAVAILABLE_PRESSURE_PA;
        }

        GasTransportBehaviour transport = pump.getBehaviour(GasTransportBehaviour.TYPE);
        if (transport == null || (transport.getPendingFaces() & axialFaces) != 0 || !GasConnectionResolver.resolveAdjacentConnection(level, pumpPos, face).isAtmospheric()) {
            return UNAVAILABLE_PRESSURE_PA;
        }

        return AtmosphereStateResolver.resolvePressurePa(level, mouthPos);
    }
}
