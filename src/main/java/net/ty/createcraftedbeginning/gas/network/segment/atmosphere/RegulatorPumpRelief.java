package net.ty.createcraftedbeginning.gas.network.segment.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class RegulatorPumpRelief {
    private static final long UNAVAILABLE_RELIEF_FLOOR_PA = -1;

    private final ServerLevel level;
    private final AirtightRegulatorPumpBlockEntity pump;
    private final Direction output;
    private long previousReliefFloorPa = UNAVAILABLE_RELIEF_FLOOR_PA;

    public RegulatorPumpRelief(ServerLevel level, AirtightRegulatorPumpBlockEntity pump, Direction output) {
        this.level = level;
        this.pump = pump;
        this.output = output;
    }

    public boolean sampleChanged() {
        long reliefFloorPa = readReliefFloorPa();
        boolean changed = reliefFloorPa != previousReliefFloorPa;
        previousReliefFloorPa = reliefFloorPa;
        return changed;
    }

    public void relieve(long now, GasPressureTransferEndpoint inventory, BlockPos inventoryPos, long boundaryLimitGu, Predicate<GasStack> availableForGas, ObjLongConsumer<GasStack> receipt, Runnable retryNextTick) {
        long ratedFlowGuPerTick = pump.getFlowRateLimit();
        if (boundaryLimitGu <= 0 || ratedFlowGuPerTick <= 0) {
            return;
        }

        GasStack gas = inventory.getGasStack();
        if (gas.isEmpty() || !availableForGas.test(gas)) {
            return;
        }

        long reliefFloorPa = readReliefFloorPa();
        if (reliefFloorPa == UNAVAILABLE_RELIEF_FLOOR_PA) {
            return;
        }

        double sourcePressurePa = inventory.getDrainPressurePa(gas);
        if (sourcePressurePa <= reliefFloorPa) {
            return;
        }

        BooleanSupplier quoteCurrent = () -> readReliefFloorPa() == reliefFloorPa && availableForGas.test(gas) && pump.getFlowRateLimit() == ratedFlowGuPerTick;
        GasPressureTransferEndpoint sink = AtmosphericSink.at(reliefFloorPa);
        long transferLimitGu = Math.min(boundaryLimitGu, pump.remainingFlow(now));
        if (transferLimitGu > 0) {
            long releasePressurePa = GasPressure.floor(sourcePressurePa);
            BlockPos pumpPos = pump.getBlockPos();
            long emittedGu = GasPressureTransferService.transferPassiveAtomically(inventory, sink, transferLimitGu, () -> quoteCurrent.getAsBoolean() && pump.remainingFlow(now) >= transferLimitGu, custody -> custody.settleAndRetain(amount -> settleRelief(now, gas, releasePressurePa, amount, receipt), entry -> UnresolvedGasCustody.retainTransfer(level, inventoryPos, pumpPos, entry)));
            if (emittedGu > 0) {
                settleRelief(now, gas, releasePressurePa, emittedGu, receipt);
                return;
            }

            if (pump.remainingFlow(now) >= transferLimitGu) {
                return;
            }
        }

        if (!quoteCurrent.getAsBoolean() || GasPressureTransferService.transferPassive(inventory, sink, boundaryLimitGu, GasAction.SIMULATE).transferableAmount() <= 0) {
            return;
        }

        retryNextTick.run();
    }

    private void settleRelief(long now, GasStack gas, long releasePressurePa, long emittedGu, ObjLongConsumer<GasStack> receipt) {
        GasPressureTransferService.settleConfirmedDelivery(emittedGu, amount -> GasPressureTransferService.settleConfirmedDelivery(amount, confirmed -> pump.recordFlow(now, confirmed), confirmed -> receipt.accept(gas, confirmed)), amount -> pump.releaseExhaust(level, gas.copyWithAmount(amount), releasePressurePa));
    }

    private long readReliefFloorPa() {
        BlockPos pumpPos = pump.getBlockPos();
        if (!GasNetworkChunks.isLoaded(level, pumpPos) || level.getBlockEntity(pumpPos) != pump) {
            return UNAVAILABLE_RELIEF_FLOOR_PA;
        }

        BlockState state = pump.getBlockState();
        if (!(state.getBlock() instanceof AirtightRegulatorPumpBlock) || AirtightRegulatorPumpBlock.getOutputDirection(state) != output || !GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, pumpPos).blockPos())) {
            return UNAVAILABLE_RELIEF_FLOOR_PA;
        }

        return pump.getReliefPressurePa();
    }
}
