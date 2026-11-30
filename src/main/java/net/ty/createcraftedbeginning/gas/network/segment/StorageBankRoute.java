package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.GasRouteConnections.Endpoint;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;

import static net.ty.createcraftedbeginning.gas.network.segment.BoundRoute.runBoth;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StorageBankRoute extends ScheduledEdge {
    private final ServerLevel level;
    private final Direction axis;
    private final GasDevicePath path;
    private final List<Endpoint> left;
    private final List<Endpoint> right;
    private int leftStart;
    private int rightStart;

    StorageBankRoute(LocalGasExchange exchange, ServerLevel level, Direction axis, GasDevicePath path, List<Endpoint> left, List<Endpoint> right, BooleanSupplier routeLive) {
        super(exchange, routeLive);
        this.level = level;
        this.axis = axis;
        this.path = path;
        this.left = left;
        this.right = right;
    }

    @Override
    void disconnect() {
        super.disconnect();
        left.forEach(endpoint -> removeFromNeighbors(endpoint.node()));
        right.forEach(endpoint -> removeFromNeighbors(endpoint.node()));
    }

    @Override
    void validateRetryBindings() {
    }

    @Override
    void exchange(long now) {
        Direction drive = path.driveOutput();
        if (!isRouteLive() || !path.areContactsAvailable(path.devices())) {
            return;
        }

        if (drive == null || drive == axis) {
            leftStart = exchange(now, left, right, axis, leftStart);
        }
        if (drive == null || drive == axis.getOpposite()) {
            rightStart = exchange(now, right, left, axis.getOpposite(), rightStart);
        }
    }

    void attach() {
        left.forEach(endpoint -> endpoint.node().edges.add(this));
        right.forEach(endpoint -> endpoint.node().edges.add(this));
        workQueue().attach(this, left.getFirst().node(), right.getFirst().node());
        workQueue().offer(this, false);
    }

    private int exchange(long now, List<Endpoint> sources, List<Endpoint> targets, Direction flow, int start) {
        int next = start;
        long version = version();
        for (int offset = 0; offset < sources.size(); offset++) {
            if (!current(version) || !isRouteLive()) {
                break;
            }

            int index = (start + offset) % sources.size();
            Endpoint source = sources.get(index);
            GasStack gas = source.node().contents().getGasStack();
            if (gas.isEmpty() || !source.available().getAsBoolean() || !path.accepts(path.devices(), flow, gas)) {
                continue;
            }

            if (deliver(now, source, targets, flow, gas, version, false) || deliver(now, source, targets, flow, gas, version, true)) {
                next = (index + 1) % sources.size();
            }
        }

        return next;
    }

    private boolean deliver(long now, Endpoint source, List<Endpoint> targets, Direction flow, GasStack gas, long version, boolean empty) {
        for (Endpoint target : targets) {
            LocalGasNode receiver = target.node();
            GasStack stored = receiver.contents().getGasStack();
            if (stored.isEmpty() != empty || !empty && !GasStack.isSameGasSameComponents(stored, gas) || source.node().endpoint.identifiesSameCompartment(receiver.endpoint)) {
                continue;
            }

            BooleanSupplier available = () -> current(version) && isRouteLive() && source.available().getAsBoolean() && target.available().getAsBoolean() && path.areContactsAvailable(path.devices());
            if (!available.getAsBoolean()) {
                continue;
            }

            ObjLongConsumer<GasStack> confirm = (kind, amount) -> record(now, source, target, kind, amount);
            Consumer<TransferCustody> retain = custody -> custody.settleAndRetain(amount -> confirm.accept(custody.gas(), amount), entry -> UnresolvedGasCustody.retainTransfer(level, source.storagePos(), target.storagePos(), entry));
            long filled = path.transfer(now, source.node().access(), receiver.access(), Long.MAX_VALUE, flow, available, retain, confirm);
            if (filled > 0) {
                return true;
            }
        }

        return false;
    }

    private void record(long now, Endpoint source, Endpoint target, GasStack gas, long amount) {
        Runnable receipts = () -> runBoth(source.commit(), target.commit());
        Runnable flow = () -> path.recordConfirmedFlow(path.devices(), now, gas, amount);
        runBoth(receipts, () -> runBoth(flow, () -> workQueue().offer(this, false)));
    }
}
