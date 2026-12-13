package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.GasRouteConnections.Endpoint;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.storage.NetworkStorageSlots.RoutedCompartment;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private final boolean routedBanks;
    private int leftStart;
    private int rightStart;

    StorageBankRoute(LocalGasExchange exchange, ServerLevel level, Direction axis, GasDevicePath path, List<Endpoint> left, List<Endpoint> right, BooleanSupplier routeLive) {
        super(exchange, routeLive);
        this.level = level;
        this.axis = axis;
        this.path = path;
        this.left = left;
        this.right = right;
        routedBanks = allSlotsRouted(left) && allSlotsRouted(right);
    }

    private static boolean allSlotsRouted(List<Endpoint> endpoints) {
        return endpoints.stream().allMatch(endpoint -> endpoint.routedSlots() && endpoint.node().inventory instanceof RoutedCompartment);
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
        TargetSlots slots = null;
        for (int offset = 0; offset < sources.size(); offset++) {
            if (!current(version) || !isRouteLive()) {
                break;
            }

            int index = (start + offset) % sources.size();
            Endpoint source = sources.get(index);
            LocalGasNode sender = source.node();
            GasStack gas = sender.contents().getGasStack();
            if (gas.isEmpty()) {
                continue;
            }

            if (!source.available().getAsBoolean() || !path.accepts(path.devices(), flow, gas)) {
                slots = null;
                continue;
            }

            int matchingStart = 0;
            int emptyStart = 0;
            if (routedBanks) {
                RoutedCompartment routed = (RoutedCompartment) sender.inventory;
                if (!routed.isFirstMatchingSlot(gas)) {
                    continue;
                }

                if (slots == null) {
                    slots = new TargetSlots(targets);
                }

                GasStack kind = gas.copyWithAmount(1);
                matchingStart = slots.firstMatching(kind);
                if (matchingStart == targets.size()) {
                    emptyStart = slots.firstEmpty(kind);
                    if (emptyStart == targets.size()) {
                        continue;
                    }
                }

                slots = null;
            }

            if (deliver(now, source, targets, flow, gas, version, false, matchingStart) || deliver(now, source, targets, flow, gas, version, true, emptyStart)) {
                next = (index + 1) % sources.size();
            }
        }

        return next;
    }

    private boolean deliver(long now, Endpoint source, List<Endpoint> targets, Direction flow, GasStack gas, long version, boolean empty, int start) {
        for (int index = start; index < targets.size(); index++) {
            Endpoint target = targets.get(index);
            LocalGasNode receiver = target.node();
            GasStack stored = receiver.contents().getGasStack();
            if (stored.isEmpty() != empty || !empty && !GasStack.isSameGasSameComponents(stored, gas) || source.node().endpoint.identifiesSameCompartment(receiver.endpoint)) {
                continue;
            }

            if (routedBanks && !receiver.inventory.isGasValid(gas)) {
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

    private static final class TargetSlots {
        private final List<Endpoint> targets;
        private final Map<GasStack, Integer> occupied = new HashMap<>();
        private final List<Integer> empty = new ArrayList<>();
        private final Set<GasStack> rejected = new HashSet<>();
        private int scanned;

        private TargetSlots(List<Endpoint> targets) {
            this.targets = targets;
        }

        private int firstMatching(GasStack kind) {
            Integer known = occupied.get(kind);
            if (known != null) {
                return known;
            }

            while (scanned < targets.size()) {
                int index = scanned++;
                GasStack stored = targets.get(index).node().inventory.getGasStack();
                if (stored.isEmpty()) {
                    empty.add(index);
                    continue;
                }

                if (GasStack.isSameGasSameComponents(stored, kind)) {
                    return index;
                }

                occupied.putIfAbsent(stored.copyWithAmount(1), index);
            }
            return targets.size();
        }

        private int firstEmpty(GasStack kind) {
            if (empty.isEmpty() || rejected.contains(kind)) {
                return targets.size();
            }

            for (int index : empty) {
                if (targets.get(index).node().inventory.isGasValid(kind)) {
                    return index;
                }
            }

            rejected.add(kind);
            return targets.size();
        }
    }
}
