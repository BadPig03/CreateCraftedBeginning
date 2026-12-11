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
    private static final List<AABB> RECEIVING_SHAPE = List.of(new AABB(0, 0, 0, 1, 1, 1));

    private final Map<BlockPos, Map<BlockPos, Double>> sources = new HashMap<>();
    private final Set<BlockPos> hits = new HashSet<>();

    static double fraction(BlockPos pos, Vec3 start, SquareBeamSweep frame, BeamWidthProfile profile, double range) {
        List<Double> fractions = VisibleBeamFaces.measure(start.subtract(Vec3.atLowerCornerOf(pos)), frame, profile, range, RECEIVING_SHAPE, 0, null, (side, patch, share) -> share);
        return Math.min(1, fractions.stream().mapToDouble(Double::doubleValue).sum());
    }

    void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        if (previous != null) {
            StraightLaserHit end = previous.hit().terminal();
            if (end.cageFraction() >= 0) {
                sources.get(end.obstacle()).remove(previous.emitter());
            }
        }
        if (next == null) {
            return;
        }

        StraightLaserHit end = next.hit().terminal();
        if (end.cageFraction() < 0 || end.obstacle() == null) {
            return;
        }

        sources.computeIfAbsent(end.obstacle(), ignored -> new HashMap<>()).put(next.emitter(), next.fluxLm() * end.cageFraction());
    }

    void hit(BlockPos pos) {
        hits.add(pos);
    }

    void settle(ServerLevel level) {
        for (BlockPos pos : List.copyOf(sources.keySet())) {
            Map<BlockPos, Double> contributions = sources.get(pos);
            if (contributions == null) {
                continue;
            }

            boolean noSources = contributions.isEmpty();
            if (noSources) {
                sources.remove(pos);
            }

            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof AmethystCaptureCageBlockEntity cage)) {
                continue;
            }

            double fluxLm = contributions.values().stream().mapToDouble(Double::doubleValue).sum();
            cage.updateReceivedFluxLm(fluxLm);
            if (noSources) {
                continue;
            }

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
}
