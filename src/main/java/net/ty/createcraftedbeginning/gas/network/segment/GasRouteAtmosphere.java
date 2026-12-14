package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.advancement.GasIntakeAdvancement;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.PassivePipeTransportBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AbstractAirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeBlockEntity;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.flow.GasFlowForces;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.BoundaryQuota;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowDirection;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericPumpExhaust;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericPumpIntake;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSink;
import net.ty.createcraftedbeginning.gas.network.segment.atmosphere.AtmosphericSource;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasRouteDevice;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseState;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;
import java.util.function.ObjLongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasRouteAtmosphere implements AtmosphericPipeMouth {
    private final ServerLevel level;
    private final GasRouteDevice terminal;
    private final Direction face;
    private final BlockPos mouthPos;
    private final GasDevicePath path;
    private final GasReleaseState effects = new GasReleaseState();

    GasRouteAtmosphere(ServerLevel level, GasRouteDevice terminal, Direction face, GasDevicePath path) {
        this.level = level;
        this.terminal = terminal;
        this.face = face;
        this.path = path;
        mouthPos = terminal.pos().relative(face);
    }

    @Override
    public long exhaustPressure(@Nullable GasStack gas) {
        AtmosphereState atmosphere = resolveAtmosphere();
        if (atmosphere == null || path.driveOutput() != null || gas != null && !path.accepts(path.devices(), face, gas)) {
            return -1;
        }

        return atmosphere.pressurePa();
    }

    @Override
    public @Nullable AtmosphereState sampleIntake() {
        AtmosphereState atmosphere = resolveAtmosphere();
        if (atmosphere == null || atmosphere.gas().isEmpty() || path.driveOutput() != null || !path.accepts(path.devices(), face.getOpposite(), new GasStack(atmosphere.gas(), 1))) {
            return null;
        }

        return atmosphere;
    }

    @Override
    public long refillRemainder(long now, GasPressureTransferEndpoint inventory, BlockPos destination, AtmosphereState atmosphere, long supplyPressurePa, BooleanSupplier connected, ObjLongConsumer<GasStack> receipt) {
        long pressurePa = atmosphere.pressurePa();
        ObjLongConsumer<GasStack> settle = (gas, confirmed) -> GasPressureTransferService.settleConfirmedDelivery(confirmed, amount -> settleRouteDelivery(now, destination, gas, false, amount, delivered -> receipt.accept(gas, delivered), () -> {}), amount -> applyAtmosphereEffects(gas.copyWithAmount(amount), pressurePa, false));
        return path.transfer(now, AtmosphericSource.at(atmosphere, supplyPressurePa), inventory, 1, face.getOpposite(), () -> atmosphere.equals(sampleIntake()) && connected.getAsBoolean(), custody -> custody.settleAndRetain(amount -> settle.accept(custody.gas(), amount), entry -> UnresolvedGasCustody.retainTransfer(level, mouthPos, destination, entry)), settle);
    }

    boolean isMouthUnavailable() {
        return face.getAxis() != terminal.positiveFace().getAxis() || terminal.isContactUnavailable(level) || !GasNetworkChunks.isLoaded(level, mouthPos) || !GasNetworkChunks.isLoaded(level, SubLevelBridge.resolve(level, mouthPos).blockPos()) || !GasConnectionResolver.resolveAdjacentConnection(level, terminal.pos(), face).isAtmospheric();
    }

    GasBoundaryEdge bindBoundary(LocalGasExchange exchange, LocalGasNode node, BlockPos inventoryPos, BooleanSupplier routeLive, BooleanSupplier inventoryAvailable, Runnable storageReceipt) {
        BooleanSupplier connected = () -> path.wasAvailableAtBind() && routeLive.getAsBoolean() && inventoryAvailable.getAsBoolean() && routeLive.getAsBoolean();
        if (terminal.entity() instanceof AirtightPumpBlockEntity pump && path.hasSingleDrive(terminal)) {
            if (path.driveOutput() == face) {
                AtmosphericPumpExhaust exhaust = new AtmosphericPumpExhaust(level, pump, face);
                GasBoundaryEdge edge = exchange.connectBoundary(node, ignored -> exhaust.sampleChanged(), (now, access, current, quota) -> exhaust.exchange(now, access, inventoryPos, Long.MAX_VALUE, gas -> path.accepts(path.devices(), face, gas) && current.getAsBoolean(), (gas, amount) -> settleRouteDelivery(now, inventoryPos, gas, true, amount, confirmed -> quota.record(FlowDirection.OUT, gas, confirmed), storageReceipt)), connected, true);
                edge.bindTerminal((tick, gas) -> terminal(tick, inventoryPos, gas), false, path.devices().size());
                edge.admitAtmosphericOutlet((now, inlet, gas) -> drawsAtmosphere(now, node, inlet, gas));
                return edge;
            }

            AtmosphericPumpIntake intake = new AtmosphericPumpIntake(level, mouthPos, pump, face);
            GasBoundaryEdge edge = exchange.connectRouteBoundary(node, intake::shouldWake, (now, access, current, quota) -> {
                AtmosphereState state = resolveAtmosphere();
                if (state == null) {
                    return;
                }

                Gas ambientGas = state.gas();
                if (ambientGas.isEmpty()) {
                    return;
                }

                GasStack gas = new GasStack(ambientGas, 1);
                LongConsumer settle = amount -> settleRouteDelivery(now, inventoryPos, gas, false, amount, confirmed -> quota.record(FlowDirection.IN, gas, confirmed), storageReceipt);
                intake.transferTo(now, state, access, Long.MAX_VALUE, () -> state.equals(resolveAtmosphere()) && path.accepts(path.devices(), face.getOpposite(), gas) && current.getAsBoolean(), inventoryPos, settle);
            }, connected, routeLive);
            edge.bindTerminal((tick, gas) -> terminal(tick, inventoryPos, gas), true, path.devices().size());
            return edge;
        }

        AtmosphereWakeSample wakeSample = new AtmosphereWakeSample();
        GasBoundaryEdge edge = exchange.connectBoundary(node, now -> wakeSample.sampleChanged(), (now, access, current, quota) -> exchangeWithAtmosphere(now, access, inventoryPos, current, quota, storageReceipt), connected, true);
        Direction output = path.driveOutput();
        if (output == null) {
            edge.admitAtmosphericMouth(this);
            edge.bindTerminal((tick, gas) -> terminal(tick, inventoryPos, gas), false, path.devices().size());
        }
        else if (output == face) {
            edge.bindTerminal((tick, gas) -> terminal(tick, inventoryPos, gas), false, path.devices().size());
            edge.admitAtmosphericOutlet((now, inlet, gas) -> drawsAtmosphere(now, node, inlet, gas));
        }
        else {
            edge.bindTerminal((tick, gas) -> terminal(tick, inventoryPos, gas), true, path.devices().size());
        }

        return edge;
    }

    private @Nullable PipeTerminal terminal(long now, BlockPos pos, @Nullable GasStack gas) {
        AtmosphereState state = resolveAtmosphere();
        boolean exhaust = gas != null;
        if (state == null || !exhaust && (state.pressurePa() <= 0 || state.gas().isEmpty())) {
            return null;
        }

        Direction flow = exhaust ? face : face.getOpposite();
        Direction drive = path.driveOutput();
        GasStack moved = gas == null ? new GasStack(state.gas(), 1) : gas;
        if (drive != null && drive != flow || !path.accepts(path.devices(), flow, moved)) {
            return null;
        }

        long pressure = state.pressurePa();
        GasPressureTransferEndpoint port = exhaust ? AtmosphericSink.at(pressure) : AtmosphericSource.at(state, pressure);
        BooleanSupplier valid = () -> state.equals(resolveAtmosphere()) && path.areContactsAvailable(path.devices()) && path.accepts(path.devices(), flow, moved);
        return new PipeTerminal(port, path, valid, PipeTerminal.UNLIMITED, (sent, amount, delivery) -> GasPressureTransferService.settleConfirmedDelivery(amount,
            filled -> publishConfirmedFlow(now, pos, sent, exhaust, filled),
            filled -> applyAtmosphereEffects(sent.copyWithAmount(filled), exhaust ? delivery : pressure, exhaust)),
            mouthPos, null);
    }

    private boolean drawsAtmosphere(long now, LocalGasNode node, AtmosphereState inlet, GasStack gas) {
        if (isMouthUnavailable()) {
            return false;
        }

        long outletPressurePa = AtmosphereStateResolver.resolvePressurePa(level, mouthPos);
        if (outletPressurePa == GasPressureLimits.HARD_PRESSURE_PA) {
            return path.canExhaustAtHardLimit(now, face, inlet, gas, node.contents());
        }

        return path.drawsAtmosphere(now, face, inlet, gas, AtmosphericSink.at(outletPressurePa));
    }

    private @Nullable AtmosphereState resolveAtmosphere() {
        if (isMouthUnavailable()) {
            return null;
        }

        if (!CCBConfig.server().gas.atmosphere.allowEnvironmentAirExtraction.get()) {
            return new AtmosphereState(Gas.EMPTY_GAS_HOLDER.value(), AtmosphereStateResolver.resolvePressurePa(level, mouthPos));
        }

        return AtmosphereStateResolver.resolve(level, mouthPos);
    }

    private void exchangeWithAtmosphere(long now, GasPressureTransferEndpoint inventory, BlockPos inventoryPos, BooleanSupplier connected, BoundaryQuota quota, Runnable storageReceipt) {
        AtmosphereState state = resolveAtmosphere();
        if (state == null) {
            return;
        }

        GasStack stored = inventory.getGasStack();
        Direction driveOutput = path.driveOutput();
        long ambientPressurePa = state.pressurePa();
        double drainPressurePa = driveOutput == null && !stored.isEmpty() ? inventory.getDrainPressurePa(stored) : GasPressure.VACUUM_PA;
        boolean exhaust = driveOutput == null ? AtmosphericPipeMouth.canExhaustPassively(inventory, drainPressurePa, ambientPressurePa) : driveOutput == face;
        if (!exhaust && (ambientPressurePa == GasPressure.VACUUM_PA || state.gas().isEmpty())) {
            return;
        }

        if (!exhaust && driveOutput == null && (!path.accepts(path.devices(), face.getOpposite(), new GasStack(state.gas(), 1)) || !quota.allowsAtmosphericIntake(state) || drainPressurePa >= ambientPressurePa)) {
            return;
        }

        FlowDirection direction = exhaust ? FlowDirection.OUT : FlowDirection.IN;
        Direction flow = exhaust ? face : face.getOpposite();
        GasPressureTransferEndpoint boundary = exhaust ? AtmosphericSink.at(ambientPressurePa) : AtmosphericSource.at(state, ambientPressurePa);
        if (exhaust && driveOutput != null) {
            drainPressurePa = inventory.getDrainPressurePa(stored);
        }

        long pressurePa = exhaust ? GasPressure.floor(drainPressurePa) : ambientPressurePa;
        ObjLongConsumer<GasStack> settle = (gas, confirmedGu) -> {
            LongConsumer chargeBoundary = amount -> quota.record(direction, gas, amount);
            GasPressureTransferService.settleConfirmedDelivery(confirmedGu, amount -> settleRouteDelivery(now, inventoryPos, gas, exhaust, amount, chargeBoundary, storageReceipt), amount -> applyAtmosphereEffects(gas.copyWithAmount(amount), pressurePa, exhaust));
        };
        path.transfer(now, exhaust ? inventory : boundary, exhaust ? boundary : inventory, Long.MAX_VALUE, flow, () -> state.equals(resolveAtmosphere()) && connected.getAsBoolean() && (exhaust || driveOutput != null || quota.allowsAtmosphericIntake(state)), custody -> custody.settleAndRetain(amount -> settle.accept(custody.gas(), amount), entry -> UnresolvedGasCustody.retainTransfer(level, exhaust ? inventoryPos : mouthPos, exhaust ? mouthPos : inventoryPos, entry)), settle);
    }

    private void settleRouteDelivery(long now, BlockPos inventoryPos, GasStack gas, boolean exhaust, long confirmedGu, LongConsumer chargeBoundary, Runnable storageReceipt) {
        GasPressureTransferService.settleConfirmedDelivery(confirmedGu, chargeBoundary, amount -> GasPressureTransferService.settleConfirmedDelivery(amount, ignored -> storageReceipt.run(), recorded -> publishConfirmedFlow(now, inventoryPos, gas, exhaust, recorded)));
    }

    private void publishConfirmedFlow(long now, BlockPos inventoryPos, GasStack gas, boolean exhaust, long confirmedGu) {
        if (exhaust) {
            path.recordConfirmedFlow(path.devices(), now, gas, confirmedGu);
            return;
        }

        GasPressureTransferService.settleConfirmedDelivery(confirmedGu, amount -> path.recordConfirmedFlow(path.devices(), now, gas, amount), amount -> recordReceiverInflow(now, inventoryPos, gas, amount));
    }

    private void recordReceiverInflow(long now, BlockPos inventoryPos, GasStack gas, long confirmedGu) {
        GasTransportBehaviour receiver = GasConnectionResolver.getTransportBehaviour(level, inventoryPos);
        if (receiver == null || !receiver.watchesIncoming(now)) {
            return;
        }

        receiver.recordIncoming(now, gas.copyWithAmount(confirmedGu));
    }

    private void applyAtmosphereEffects(GasStack gas, long pressurePa, boolean exhaust) {
        BlockPos terminalPos = terminal.pos();
        if (!exhaust) {
            GasFlowForces.intake(level, terminalPos, face, gas.getAmount());
            switch (terminal.entity()) {
                case AbstractAirtightPumpBlockEntity pump -> pump.awardAtmosphericIntakeAdvancement(gas.getGasType());
                case AirtightCheckValveBlockEntity valve -> valve.awardAtmosphericIntakeAdvancement(gas.getGasType());
                case SmartAirtightPipeBlockEntity pipe -> pipe.awardAtmosphericIntakeAdvancement(gas.getGasType());
                case AirtightValveBlockEntity valve -> GasIntakeAdvancement.award(valve.getBehaviour(CCBAdvancementBehaviour.TYPE), gas.getGasType());
                default -> {
                }
            }

            terminal.transport().showMouthOutline(level, face, false, pressurePa, gas);
            return;
        }

        GasReleaseRequest request = GasReleaseRequest.directional(gas, terminalPos, face, GasReleaseCause.ATMOSPHERIC_OUTLET, pressurePa);
        if (terminal.transport() instanceof PassivePipeTransportBehaviour passive) {
            passive.releaseToAtmosphere(level, request);
            passive.showMouthOutline(level, face, true, pressurePa, gas);
            return;
        }

        if (terminal.entity() instanceof AbstractAirtightPumpBlockEntity pump) {
            pump.releaseExhaust(level, request);
            return;
        }

        GasReleaseService.release(level, request, effects, false);
        terminal.transport().showMouthOutline(level, face, true, pressurePa, gas);
    }

    private final class AtmosphereWakeSample {
        private @Nullable AtmosphereState previous;

        private boolean sampleChanged() {
            AtmosphereState current = resolveAtmosphere();
            boolean changed = !Objects.equals(previous, current);
            previous = current;
            return changed;
        }
    }
}
