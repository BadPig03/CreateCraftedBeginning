package net.ty.createcraftedbeginning.gas.network.segment;

import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PassivePipePath.Cache;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.OutletMode;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Seeds;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.LinkedHashSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class DimensionGasWorkQueue {
    private static final int FRONTIER_CHECKS = 8;
    private static final int OUTLET_CHECKS = 8;
    private static final int SHARED_RECHECKS = OUTLET_CHECKS / 2;
    private static final int OUTLET_GRACE_TICKS = 256;
    private final PipeFairnessFrontier frontier = new PipeFairnessFrontier();
    private final Cache paths = new Cache();
    private final Seeds seeds = new Seeds();
    private final ReferenceLinkedOpenHashSet<GasTransferEdge> outletRechecks = new ReferenceLinkedOpenHashSet<>();
    private final ActiveGasNetworks networks = new ActiveGasNetworks();
    private final PipeAtmosphericDemand atmosphere = new PipeAtmosphericDemand(ScheduledEdge::wake);
    final PipeBoundarySettlement settlement = new PipeBoundarySettlement();
    private final LinkedHashSet<PipePumpStage> strokes = new LinkedHashSet<>();
    private int reducers;
    private long lastTick = Long.MIN_VALUE;

    ServiceUsage tick(long now) {
        if (now <= lastTick) {
            return new ServiceUsage(0, 0);
        }

        lastTick = now;
        int charged = settlement.resume(now);
        int rechecks = outletRechecks.isEmpty() ? 0 : resumeOutlets(now);
        ServiceUsage usage = networks.advance(now, () -> frontier.tick(FRONTIER_CHECKS) + rechecks + seeds.tick(OUTLET_CHECKS - rechecks, now));
        int strokesDue = strokes.size();
        for (int i = 0; i < strokesDue; i++) {
            strokes.removeFirst().assist(now);
        }

        int settlementChecks = strokesDue + atmosphere.tick(now) + settlement.tick(now, charged);
        if (settlementChecks == 0) {
            return usage;
        }

        return new ServiceUsage(usage.attempts(), usage.checks() + settlementChecks);
    }

    void schedulePump(PipePumpStage stage, boolean preferred) {
        if (preferred) {
            strokes.addFirst(stage);
            return;
        }

        strokes.add(stage);
    }

    boolean allowsPassiveSharing(LocalGasNode pipe) {
        return networks.outletMode(pipe) == OutletMode.PASSIVE;
    }

    @Nullable Service service(LocalGasNode pipe, @Nullable LocalGasNode peer, GasStack gas, long now) {
        if (pipe.owner == null || gas.isEmpty()) {
            return null;
        }

        Region region = frontier.request(pipe);
        if (region == null || region.ports().size() < 2 || peer != null && region.includes(peer)) {
            return null;
        }

        OutletMode mode = networks.outletMode(pipe);
        PipeOutletFairness fairness = region.fairness;
        if (fairness == null || fairness.mode != mode) {
            fairness = new PipeOutletFairness(region, mode);
            region.fairness = fairness;
        }

        return fairness.service(gas, seeds, now);
    }

    @Nullable Service inletService(LocalGasNode pipe, LocalGasNode peer, GasStack gas) {
        Region region = frontier.currentRegion(pipe);
        if (region == null || region.includes(peer)) {
            return null;
        }

        PipeOutletFairness fairness = region.fairness;
        if (fairness == null || fairness.mode != OutletMode.PASSIVE || !allowsPassiveSharing(pipe)) {
            return null;
        }

        return fairness.findService(gas);
    }

    void withdrawOutlet(LocalGasNode pipe, Object identity, GasStack gas) {
        Region region = frontier.currentRegion(pipe);
        if (region == null || region.fairness == null) {
            return;
        }

        region.fairness.withdraw(identity, gas);
    }

    void postponeOutlet(GasTransferEdge edge, long now) {
        edge.outletCheckAt = now + OUTLET_GRACE_TICKS;
        outletRechecks.addAndMoveToLast(edge);
    }

    void cancelOutlet(GasTransferEdge edge) {
        outletRechecks.remove(edge);
    }

    void attachReducer() {
        reducers++;
    }

    void detachReducer() {
        reducers--;
    }

    boolean hasReducers() {
        return reducers != 0;
    }

    @Nullable ReducingBendRoute reducingBend(LocalGasNode pipe) {
        if (!hasReducers() || pipe.owner == null) {
            return null;
        }

        PassivePipePath path = passivePath(pipe);
        if (path == null) {
            return null;
        }

        return path.reducer;
    }

    @Nullable PassivePipePath passivePath(LocalGasNode pipe) {
        return paths.find(pipe);
    }

    void topologyChanged(LocalGasNode node) {
        if (node.owner != null) {
            LocalGasNode.wakeJointOutlets(node, node);
            paths.invalidate(node);
        }

        settlement.changed(node, true);
        atmosphere.topologyChanged(node);
        frontier.invalidate(node);
    }

    void inventoryChanged(LocalGasNode node) {
        settlement.changed(node, false);
        atmosphere.inventoryChanged(node, lastTick);
    }

    boolean allowsAtmosphericIntake(GasBoundaryEdge edge, AtmosphereState sample, long now) {
        return atmosphere.allows(edge, sample, now);
    }

    void sampleAtmosphericReceiver(LocalGasNode node, long now) {
        atmosphere.inventoryChanged(node, now);
    }

    void retireAtmosphericIntake(GasBoundaryEdge edge) {
        atmosphere.retire(edge);
    }

    boolean offerRemainder(GasTransferEdge edge, LocalGasNode source, LocalGasNode target) {
        return atmosphere.offerRemainder(edge, source, target);
    }

    void attach(ScheduledEdge edge, LocalGasNode first, @Nullable LocalGasNode second) {
        networks.attach(edge, first, second);
        edge.wake();
    }

    void setConnected(ScheduledEdge edge, boolean connected) {
        networks.setConnected(edge, connected);
    }

    void detach(ScheduledEdge edge) {
        networks.detach(edge);
    }

    void offer(ScheduledEdge edge, boolean retry) {
        networks.offer(edge, retry);
    }

    void withdraw(ScheduledEdge edge) {
        networks.withdraw(edge);
    }

    boolean isWaitingForAllowance(ScheduledEdge edge) {
        return edge.queuedRetry && edge.readyBatch != null;
    }

    boolean hasWork() {
        return networks.hasWork() || atmosphere.hasWork() || settlement.hasWork() || !outletRechecks.isEmpty();
    }

    private int resumeOutlets(long now) {
        int limit = seeds.hasPending() ? SHARED_RECHECKS : OUTLET_CHECKS;
        int checked = 0;
        while (checked < limit && !outletRechecks.isEmpty() && outletRechecks.first().outletCheckAt <= now) {
            outletRechecks.removeFirst().resumeOutlet();
            checked++;
        }

        return checked;
    }

    record ServiceUsage(int attempts, int checks) {
    }
}
