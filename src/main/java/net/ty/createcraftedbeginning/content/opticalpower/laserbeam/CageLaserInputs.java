package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CageLaserInputs {
    static final List<AABB> RECEIVING_SHAPE = List.of(new AABB(0, 0, 0, 1, 1, 1));

    private final Map<BlockPos, Receiver> receivers = new HashMap<>();
    private final Set<BlockPos> hits = new HashSet<>();
    private Receiver @Nullable [] snapshot;

    static double fraction(BlockPos pos, Vec3 start, SquareBeamSweep frame, double range) {
        List<Double> fractions = VisibleBeamFaces.measure(start.subtract(Vec3.atLowerCornerOf(pos)), frame, BeamWidthProfile.ONE_PIXEL, range, RECEIVING_SHAPE, 0, (side, patch, share) -> share);
        return Math.min(1, fractions.stream().mapToDouble(Double::doubleValue).sum());
    }

    void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        if (previous != null) {
            for (StraightLaserHit end : previous.hit().receivers()) {
                BlockPos target = end.obstacle();
                if (target == null || end.cageFraction() <= 0) {
                    continue;
                }

                Receiver receiver = receivers.get(target);
                receiver.sources.remove(previous.emitter());
                receiver.dirty = true;
            }
        }
        if (next == null) {
            return;
        }

        for (StraightLaserHit end : next.hit().receivers()) {
            BlockPos target = end.obstacle();
            double fraction = end.cageFraction();
            if (target == null || fraction <= 0) {
                continue;
            }

            Receiver receiver = receivers.computeIfAbsent(target.immutable(), Receiver::new);
            receiver.sources.merge(next.emitter(), next.fluxLm() * fraction, Double::sum);
            receiver.dirty = true;
        }
    }

    void hit(StraightLaserHit path) {
        for (StraightLaserHit end : path.receivers()) {
            BlockPos target = end.obstacle();
            if (target != null && end.cageFraction() > 0) {
                hits.add(target.immutable());
            }
        }
    }

    void settle(ServerLevel level) {
        Receiver[] active = snapshot;
        if (active == null || active.length != receivers.size()) {
            active = receivers.values().toArray(Receiver[]::new);
            snapshot = active;
        }

        for (Receiver receiver : active) {
            BlockPos pos = receiver.pos;
            boolean noSources = receiver.sources.isEmpty();
            if (noSources) {
                receivers.remove(pos);
                snapshot = null;
            }

            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof AmethystCaptureCageBlockEntity cage)) {
                continue;
            }

            if (noSources) {
                cage.updateReceivedFluxLm(0);
                continue;
            }

            double fluxLm = receiver.fluxLm();
            cage.updateReceivedFluxLm(fluxLm);
            if (!cage.components().has(CCBDataComponents.CAGED_ITEM)) {
                if (!hits.contains(pos)) {
                    continue;
                }

                cage.onLaserHit(level);
                continue;
            }

            if (!(fluxLm > 0)) {
                continue;
            }

            cage.onLaserHit(level, fluxLm);
        }
        hits.clear();
    }

    private static final class Receiver {
        private final BlockPos pos;
        private final Map<BlockPos, Double> sources = new HashMap<>();
        private double fluxLm;
        private boolean dirty;

        private Receiver(BlockPos pos) {
            this.pos = pos;
        }

        private double fluxLm() {
            if (!dirty) {
                return fluxLm;
            }

            fluxLm = sources.values().stream().mapToDouble(Double::doubleValue).sum();
            dirty = false;
            return fluxLm;
        }
    }
}
