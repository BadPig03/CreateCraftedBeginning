package net.ty.createcraftedbeginning.gas.network.segment.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.flow.GasFlowForces;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AtmosphericPumpIntake {
    private static final AtmosphereState NO_ATMOSPHERE = new AtmosphereState(Gas.EMPTY_GAS_HOLDER.value(), GasPressure.VACUUM_PA);

    private final ServerLevel level;
    private final BlockPos mouthPos;
    private final AirtightPumpBlockEntity pump;
    private final Direction inlet;
    private final int axialFaces;
    private long atmosphereSampleTick = Long.MIN_VALUE;
    private @Nullable AtmosphereState previousAtmosphere;
    private long sampledRateGuPerTick;
    private long sampledBoostPa;

    public AtmosphericPumpIntake(ServerLevel level, BlockPos mouthPos, AirtightPumpBlockEntity pump, Direction inlet) {
        this.level = level;
        this.mouthPos = mouthPos;
        this.pump = pump;
        this.inlet = inlet;
        axialFaces = 1 << inlet.ordinal() | 1 << inlet.getOpposite().ordinal();
    }

    public boolean shouldWake(long now) {
        boolean driveChanged = refreshDriveSample();
        if (sampledRateGuPerTick <= 0 || atmosphereSampleTick == now && previousAtmosphere != null) {
            return driveChanged;
        }

        atmosphereSampleTick = now;
        AtmosphereState previous = previousAtmosphere;
        previousAtmosphere = NO_ATMOSPHERE;
        if (CCBConfig.server().gas.atmosphere.allowEnvironmentAirExtraction.get() && GasNetworkChunks.isLoaded(level, mouthPos) && GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, mouthPos).blockPos())) {
            previousAtmosphere = AtmosphereStateResolver.resolve(level, mouthPos);
        }

        return driveChanged || !previousAtmosphere.equals(previous);
    }

    public void transferTo(long now, AtmosphereState atmosphere, GasPressureTransferEndpoint target, long limitGu, BooleanSupplier connected, BlockPos destination, LongConsumer settleBoundary) {
        transferTo(now, atmosphere, target, limitGu, connected, destination, settleBoundary, null);
    }

    public void transferTo(long now, AtmosphereState atmosphere, GasPressureTransferEndpoint target, long limitGu, BooleanSupplier connected, BlockPos destination, LongConsumer settleBoundary, @Nullable LongConsumer offerPressure) {
        refreshDriveSample();
        long rateGuPerTick = sampledRateGuPerTick;
        if (rateGuPerTick <= 0) {
            return;
        }

        long ambientPressurePa = atmosphere.pressurePa();
        Gas gas = atmosphere.gas();
        if (ambientPressurePa <= GasPressure.VACUUM_PA || gas.isEmpty()) {
            return;
        }

        long boostPa = sampledBoostPa;
        long boundedAmbientPressurePa = GasPressureLimits.clampToHardLimit(ambientPressurePa);
        long boostedPressurePa = boundedAmbientPressurePa + boostPa;
        GasPressureTransferEndpoint source = AtmosphericSource.at(atmosphere, GasPressureLimits.clampToHardLimit(boostedPressurePa));
        long quotedDeliveryGu = pump.getDeliveredThisTick(now);
        long assistRoomGu = Math.max(0, rateGuPerTick - quotedDeliveryGu);
        if (offerPressure != null && assistRoomGu > 0) {
            offerPressure.accept(GasPressureLimits.clampToHardLimit(boostedPressurePa));
        }

        long naturalFlowGu = 0;
        if (assistRoomGu < limitGu && target.getFillPressurePa(source.getGasStack()) < ambientPressurePa) {
            GasPressureTransferEndpoint natural = AtmosphericSource.at(atmosphere, boundedAmbientPressurePa);
            naturalFlowGu = GasPressureTransferService.transferPassive(natural, target, limitGu, GasAction.SIMULATE).transferableAmount();
            if (naturalFlowGu > assistRoomGu) {
                source = natural;
            }
        }

        boolean usesAssistBudget = naturalFlowGu <= assistRoomGu;
        long transferLimitGu = Math.clamp(assistRoomGu, naturalFlowGu, limitGu);
        LongConsumer settleDelivery = amount -> GasPressureTransferService.settleConfirmedDelivery(amount, confirmed -> pump.recordDelivery(now, confirmed), settleBoundary);
        long filledGu = GasPressureTransferService.transferPassiveAtomically(source, target, transferLimitGu, () -> availableRate() == rateGuPerTick && pump.getPumpMaxPressureBoostPa() == boostPa && connected.getAsBoolean() && (!usesAssistBudget || pump.getDeliveredThisTick(now) == quotedDeliveryGu), custody -> custody.settleAndRetain(settleDelivery, entry -> UnresolvedGasCustody.retainTransfer(level, mouthPos, destination, entry)));
        GasPressureTransferService.settleConfirmedDelivery(filledGu, settleDelivery, amount -> {
            GasFlowForces.intake(level, pump.getBlockPos(), inlet, amount);
            pump.awardAtmosphericIntakeAdvancement(gas);
            pump.getBehaviour(GasTransportBehaviour.TYPE).showMouthOutline(level, inlet, false, ambientPressurePa, new GasStack(gas, amount));
        });
    }

    private boolean refreshDriveSample() {
        long rateGuPerTick = availableRate();
        long boostPa = rateGuPerTick > 0 ? pump.getPumpMaxPressureBoostPa() : 0;
        boolean changed = rateGuPerTick != sampledRateGuPerTick || boostPa != sampledBoostPa;
        sampledRateGuPerTick = rateGuPerTick;
        sampledBoostPa = boostPa;
        return changed;
    }

    private long availableRate() {
        long rateGuPerTick = pump.getPumpFlowRateLimit();
        BlockPos pumpPos = pump.getBlockPos();
        if (rateGuPerTick <= 0 || pump.getBlockState().getValue(AirtightPumpBlock.FACING) != inlet.getOpposite() || !GasNetworkChunks.isLoaded(level, pumpPos) || !GasNetworkChunks.isLoaded(level, mouthPos)) {
            return 0;
        }

        GasTransportBehaviour transport = pump.getBehaviour(GasTransportBehaviour.TYPE);
        if (transport == null || (transport.getPendingFaces() & axialFaces) != 0 || !GasConnectionResolver.resolveAdjacentConnection(level, pumpPos, inlet).isAtmospheric()) {
            return 0;
        }

        return rateGuPerTick;
    }
}
