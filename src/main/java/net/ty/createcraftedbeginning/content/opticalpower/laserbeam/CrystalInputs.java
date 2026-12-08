package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalFootprint.Spot;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.IlluminatedSurface.Measure;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.VisibleBeamFaces.Surface;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CrystalInputs {
    private final Map<BlockPos, Receiver> receivers = new HashMap<>();
    private final Map<BlockPos, BlockPos> publishedTargets = new HashMap<>();
    private final Map<BlockPos, @Nullable Input> pending = new HashMap<>();

    CrystalLight at(BlockPos pos) {
        Receiver receiver = receivers.get(pos);
        if (receiver == null) {
            return CrystalLight.DARK;
        }

        return receiver.light();
    }

    void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        if (previous != null && !previous.hit().terminal().crystal().isEmpty()) {
            pending.put(previous.emitter(), null);
        }

        if (next == null) {
            return;
        }

        StraightLaserHit hit = next.hit().terminal();
        List<Spot> spots = hit.crystal();
        BlockPos target = hit.obstacle();
        if (spots.isEmpty() || target == null) {
            return;
        }

        pending.put(next.emitter(), new Input(target, next.fluxLm(), spots));
    }

    void removeEmitter(BlockPos emitter) {
        pending.remove(emitter);
        update(emitter, null);
    }

    void publish() {
        pending.forEach(this::update);
        pending.clear();
    }

    private void update(BlockPos emitter, @Nullable Input input) {
        BlockPos oldTarget;
        if (input == null) {
            oldTarget = publishedTargets.remove(emitter);
        }
        else {
            BlockPos target = input.target();
            oldTarget = publishedTargets.put(emitter, target);
            Receiver receiver = receivers.computeIfAbsent(target, ignored -> new Receiver());
            receiver.sources.put(emitter, input);
            receiver.light = null;
            if (target.equals(oldTarget)) {
                return;
            }
        }
        if (oldTarget == null) {
            return;
        }

        Receiver old = receivers.get(oldTarget);
        old.sources.remove(emitter);
        old.light = null;
        if (!old.sources.isEmpty()) {
            return;
        }

        receivers.remove(oldTarget);
    }

    private record Input(BlockPos target, double fluxLm, List<Spot> spots) {
    }

    private static final class Receiver {
        private final Map<BlockPos, Input> sources = new HashMap<>();
        private @Nullable CrystalLight light;

        private CrystalLight light() {
            if (light != null) {
                return light;
            }

            Map<Surface, IlluminatedSurface> surfaces = new HashMap<>();
            double receivedFluxLm = 0;
            for (Input input : sources.values()) {
                double fluxLm = input.fluxLm;
                double fraction = 0;
                for (Spot spot : input.spots) {
                    fraction += spot.fraction();
                    surfaces.computeIfAbsent(spot.surface(), ignored -> new IlluminatedSurface(CrystalFootprint.SHAPE.max(Axis.Y))).add(spot.patch(), fluxLm);
                }
                receivedFluxLm += fluxLm * Math.min(1, fraction);
            }

            double qualifiedArea = 0;
            double qualifiedFluxLm = 0;
            for (IlluminatedSurface surface : surfaces.values()) {
                Measure measure = surface.measure();
                qualifiedArea += measure.area();
                qualifiedFluxLm += measure.flux();
            }

            if (qualifiedArea + IlluminatedSurface.AREA_TOLERANCE < IlluminatedSurface.MIN_AREA) {
                light = new CrystalLight(receivedFluxLm, 0);
                return light;
            }

            light = new CrystalLight(receivedFluxLm, Math.min(receivedFluxLm, qualifiedFluxLm));
            return light;
        }
    }
}
