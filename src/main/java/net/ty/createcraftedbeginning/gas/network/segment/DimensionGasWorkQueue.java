package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Seeds;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.LinkedHashSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class DimensionGasWorkQueue {
    private static final int FRONTIER_CHECKS = 8;
    private static final int ENROLLMENT_CHECKS = 8;
    private final PipeFairnessFrontier frontier = new PipeFairnessFrontier();
    private final Seeds seeds = new Seeds();
    private final ActiveGasNetworks networks = new ActiveGasNetworks();
    private final PipeAtmosphericDemand atmosphere = new PipeAtmosphericDemand(edge -> networks.offer(edge, false));
    final PipeBoundarySettlement settlement = new PipeBoundarySettlement();
    private final LinkedHashSet<PipePumpStage> strokes = new LinkedHashSet<>();
    private long lastTick = Long.MIN_VALUE;

    ServiceUsage tick(long now) {
        if (now <= lastTick) {
            return new ServiceUsage(0, 0);
        }

        lastTick = now;
        int charged = settlement.resume(now);
        ServiceUsage usage = networks.advance(now, () -> frontier.tick(FRONTIER_CHECKS) + seeds.tick(ENROLLMENT_CHECKS, now));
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

    void schedulePump(PipePumpStage stage) {
        strokes.add(stage);
    }

    @Nullable Service service(LocalGasNode pipe, @Nullable LocalGasNode peer, GasStack gas, long now) {
        if (pipe.owner == null || gas.isEmpty()) {
            return null;
        }

        Region region = frontier.request(pipe);
        if (region == null || region.ports().size() < 2 || peer != null && region.includes(peer)) {
            return null;
        }

        PipeOutletFairness fairness = region.fairness;
        if (fairness == null) {
            fairness = new PipeOutletFairness(region);
            region.fairness = fairness;
        }

        return fairness.service(gas, seeds, now);
    }

    void withdrawOutlet(LocalGasNode pipe, Object identity, GasStack gas) {
        Region region = frontier.currentRegion(pipe);
        if (region == null || region.fairness == null) {
            return;
        }

        region.fairness.withdraw(identity, gas);
    }

    void topologyChanged(LocalGasNode node) {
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

    void offerRemainder(GasTransferEdge edge, LocalGasNode first, LocalGasNode second) {
        atmosphere.offerRemainder(edge, first, second);
    }

    void attach(ScheduledEdge edge, LocalGasNode first, @Nullable LocalGasNode second) {
        networks.attach(edge, first, second);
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
        return networks.hasWork() || atmosphere.hasWork() || settlement.hasWork();
    }

    record ServiceUsage(int attempts, int checks) {
    }
}
