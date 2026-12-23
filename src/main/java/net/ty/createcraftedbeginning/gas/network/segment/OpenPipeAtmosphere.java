package net.ty.createcraftedbeginning.gas.network.segment;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.advancement.GasIntakeAdvancement;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeConnections;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.PassivePipeTransportBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AbstractAirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.flow.GasFlowForces;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryQuota;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowDirection;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSink;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSource;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpenPipeAtmosphere implements AtmosphericPipeMouth {
    private final ServerLevel level;
    private final SmartBlockEntity pipe;
    private final PassivePipeTransportBehaviour transport;
    private final Direction face;
    private final BlockPos mouthPos;
    private @Nullable AtmosphereState previousWakeSample;

    private OpenPipeAtmosphere(ServerLevel level, SmartBlockEntity pipe, PassivePipeTransportBehaviour transport, Direction face) {
        this.level = level;
        this.pipe = pipe;
        this.transport = transport;
        this.face = face;
        mouthPos = pipe.getBlockPos().relative(face);
    }

    static @Nullable OpenPipeAtmosphere find(ServerLevel level, BlockPos pipePos, Direction face) {
        if (!GasNetworkChunks.isLoaded(level, pipePos) || !(level.getBlockEntity(pipePos) instanceof SmartBlockEntity pipe) || !AirtightPipeConnections.isStoragePipe(pipe.getBlockState().getBlock()) || !(pipe.getBehaviour(GasTransportBehaviour.TYPE) instanceof PassivePipeTransportBehaviour transport) || !transport.isConnectionFaceEnabled(pipe.getBlockState(), face) || !GasConnectionResolver.resolveAdjacentConnection(level, pipePos, face).isAtmospheric()) {
            return null;
        }

        return new OpenPipeAtmosphere(level, pipe, transport, face);
    }

    @Override
    public long exhaustPressure(@Nullable GasStack gas) {
        AtmosphereState atmosphere = resolveAtmosphere();
        if (atmosphere == null || !permits(true)) {
            return -1;
        }

        return atmosphere.pressurePa();
    }

    @Override
    public @Nullable AtmosphereState sampleIntake() {
        AtmosphereState atmosphere = resolveAtmosphere();
        if (atmosphere == null || atmosphere.gas().isEmpty() || !permits(false)) {
            return null;
        }

        return atmosphere;
    }

    @Override
    public long refillRemainder(long now, GasPressureTransferEndpoint inventory, BlockPos destination, AtmosphereState atmosphere, long supplyPressurePa, BooleanSupplier connected, ObjLongConsumer<GasStack> receipt) {
        return refill(now, inventory, destination, atmosphere, supplyPressurePa, 1, connected, receipt);
    }

    long refill(long now, GasPressureTransferEndpoint inventory, BlockPos destination, AtmosphereState atmosphere, long supplyPressurePa, long limit, BooleanSupplier connected, ObjLongConsumer<GasStack> receipt) {
        long pressure = atmosphere.pressurePa();
        ObjLongConsumer<GasStack> settle = (gas, amount) -> GasPressureTransferService.settleConfirmedDelivery(amount, filled -> receipt.accept(gas, filled), filled -> {
            GasStack moved = gas.copyWithAmount(filled);
            recordIntake(now, moved);
            transport.showMouthOutline(level, face, false, pressure, moved);
        });
        return GasPressureTransferService.transferAtomically(AtmosphericSource.at(atmosphere, supplyPressurePa), inventory, limit, () -> matchesExchangeAtmosphere(atmosphere, false) && connected.getAsBoolean(), null, custody -> custody.settleAndRetain(amount -> settle.accept(custody.gas(), amount), entry -> UnresolvedGasCustody.retainTransfer(level, mouthPos, destination, entry)), settle);
    }

    @Nullable PipeTerminal terminal(long now, @Nullable GasStack gas) {
        AtmosphereState sample = resolveAtmosphere();
        if (sample == null || !permits(gas != null)) {
            return null;
        }

        boolean exhaust = gas != null;
        long pressure = sample.pressurePa();
        if (!exhaust && (pressure <= 0 || sample.gas().isEmpty())) {
            return null;
        }

        BlockPos pos = pipe.getBlockPos();
        GasPressureTransferEndpoint port = exhaust ? AtmosphericSink.at(pressure) : AtmosphericSource.at(sample, pressure);
        return new PipeTerminal(port, null, () -> matchesExchangeAtmosphere(sample, exhaust), PipeTerminal.UNLIMITED, (moved, amount, delivery) -> {
            GasStack actual = moved.copyWithAmount(amount);
            long effectPressure = exhaust ? delivery : pressure;
            recordMouthFlow(now, actual, exhaust, effectPressure);
        }, mouthPos, null);
    }

    boolean sampleChanged() {
        AtmosphereState atmosphere = resolveAtmosphere();
        boolean changed = !Objects.equals(previousWakeSample, atmosphere);
        previousWakeSample = atmosphere;
        return changed;
    }

    void exchange(long now, GasPressureTransferEndpoint inventory, BooleanSupplier connected, BoundaryQuota quota) {
        AtmosphereState atmosphere = resolveAtmosphere();
        previousWakeSample = atmosphere;
        if (atmosphere == null) {
            return;
        }

        GasStack stored = inventory.getGasStack();
        double inventoryPressurePa = stored.isEmpty() ? GasPressure.VACUUM_PA : inventory.getDrainPressurePa(stored);
        long ambientPressurePa = atmosphere.pressurePa();
        boolean exhaust = AtmosphericPipeMouth.canExhaustPassively(inventory, inventoryPressurePa, ambientPressurePa);
        Gas ambientGas = atmosphere.gas();
        if (!permits(exhaust) || !exhaust && (ambientGas.isEmpty() || !quota.allowsAtmosphericIntake(atmosphere))) {
            return;
        }

        GasPressureTransferEndpoint port = inventory;
        if (exhaust || GasPressure.amount(inventory.getVolume(), ambientPressurePa) > 0) {
            port = quota.atmosphericPort(inventory, !exhaust, exhaust ? stored : new GasStack(ambientGas, 1));
        }

        if (!exhaust && port == inventory && inventoryPressurePa >= ambientPressurePa) {
            return;
        }

        FlowDirection direction = exhaust ? FlowDirection.OUT : FlowDirection.IN;
        GasPressureTransferEndpoint boundary = exhaust ? AtmosphericSink.at(ambientPressurePa) : AtmosphericSource.at(atmosphere, ambientPressurePa);
        BlockPos pipePos = pipe.getBlockPos();
        long effectPressurePa = GasPressure.floor(inventoryPressurePa);
        ObjLongConsumer<GasStack> settleConfirmed = (gas, amount) -> {
            quota.record(direction, gas, amount);
            GasStack moved = exhaust ? stored.copyWithAmount(amount) : new GasStack(ambientGas, amount);
            recordMouthFlow(now, moved, exhaust, effectPressurePa);
        };
        GasPressureTransferService.transferAtomically(exhaust ? port : boundary, exhaust ? boundary : port, Long.MAX_VALUE, () -> matchesExchangeAtmosphere(atmosphere, exhaust) && connected.getAsBoolean() && (exhaust || quota.allowsAtmosphericIntake(atmosphere)), null, custody -> custody.settleAndRetain(amount -> settleConfirmed.accept(custody.gas(), amount), entry -> UnresolvedGasCustody.retainTransfer(level, exhaust ? pipePos : mouthPos, exhaust ? mouthPos : pipePos, entry)), settleConfirmed);
    }

    private boolean permits(boolean exhaust) {
        if (pipe instanceof AirtightRegulatorPumpBlockEntity pump) {
            return pump.getFlowRateLimit() > 0 && pump.getOutletSetPressurePa() != 0 && (AirtightRegulatorPumpBlock.getOutputDirection(pump.getBlockState()) == face) == exhaust;

        }

        return !(pipe instanceof AirtightPumpBlockEntity pump) || pump.getPumpFlowRateLimit() > 0 && (pump.getBlockState().getValue(AirtightPumpBlock.FACING) == face) == exhaust;
    }

    private void recordMouthFlow(long now, GasStack gas, boolean exhaust, long pressurePa) {
        if (exhaust) {
            GasReleaseRequest request = GasReleaseRequest.directional(gas, pipe.getBlockPos(), face, GasReleaseCause.ATMOSPHERIC_OUTLET, pressurePa);
            if (pipe instanceof AirtightRegulatorPumpBlockEntity pump) {
                pump.releaseExhaust(level, request);
                return;
            }

            transport.releaseToAtmosphere(level, request);
        }
        else {
            recordIntake(now, gas);
        }

        transport.showMouthOutline(level, face, exhaust, pressurePa, gas);
    }

    private void recordIntake(long now, GasStack gas) {
        GasFlowForces.intake(level, pipe.getBlockPos(), face, gas.getAmount());
        transport.recordIncoming(now, gas);
        if (pipe instanceof AbstractAirtightPumpBlockEntity pump) {
            pump.awardAtmosphericIntakeAdvancement(gas.getGasType());
            return;
        }

        GasIntakeAdvancement.award(pipe.getBehaviour(CCBAdvancementBehaviour.TYPE), gas.getGasType());
    }

    private boolean matchesExchangeAtmosphere(AtmosphereState atmosphere, boolean exhaust) {
        if (!permits(exhaust)) {
            return false;
        }

        if (!exhaust) {
            return atmosphere.equals(resolveAtmosphere());
        }

        return isOpenMouth() && AtmosphereStateResolver.resolvePressurePa(level, mouthPos) == atmosphere.pressurePa();
    }

    private @Nullable AtmosphereState resolveAtmosphere() {
        if (!isOpenMouth()) {
            return null;
        }

        if (!CCBConfig.server().gas.atmosphere.allowEnvironmentAirExtraction.get()) {
            return new AtmosphereState(Gas.EMPTY_GAS_HOLDER.value(), AtmosphereStateResolver.resolvePressurePa(level, mouthPos));
        }

        return AtmosphereStateResolver.resolve(level, mouthPos);
    }

    private boolean isOpenMouth() {
        BlockPos pipePos = pipe.getBlockPos();
        return GasNetworkChunks.isLoaded(level, pipePos) && level.getBlockEntity(pipePos) == pipe && transport.getPendingFaces() == 0 && transport.isConnectionFaceEnabled(pipe.getBlockState(), face) && GasNetworkChunks.isLoaded(level, mouthPos) && GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, mouthPos).blockPos()) && GasConnectionResolver.resolveAdjacentConnection(level, pipePos, face).isAtmospheric();
    }
}
