package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PhotothermalInputs {
    private final Map<BlockPos, Chamber> chambers = new HashMap<>();
    private final Map<BlockPos, Input> published = new HashMap<>();
    private final Map<BlockPos, @Nullable Input> pending = new HashMap<>();

    public Light at(BlockPos pos) {
        Chamber chamber = chambers.get(pos);
        if (chamber == null) {
            return Light.DARK;
        }

        return chamber.light();
    }

    public void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        if (previous != null && previous.hit().terminal().port() != null) {
            pending.put(previous.emitter(), null);
        }
        if (next == null) {
            return;
        }

        StraightLaserHit end = next.hit().terminal();
        PhotothermalChamberPort port = end.port();
        BlockPos target = end.obstacle();
        if (port == null || target == null) {
            return;
        }

        pending.put(next.emitter(), Input.measure(next, end, target, port));
    }

    public void removeEmitter(BlockPos emitter) {
        pending.remove(emitter);
        update(emitter, null);
    }

    public void publish() {
        pending.forEach(this::update);
        pending.clear();
    }

    private void update(BlockPos emitter, @Nullable Input incoming) {
        Input previous = incoming == null ? published.remove(emitter) : published.put(emitter, incoming);
        if (Objects.equals(previous, incoming)) {
            return;
        }

        BlockPos oldTarget = previous == null ? null : previous.target();
        if (incoming != null) {
            BlockPos target = incoming.target();
            Chamber chamber = chambers.computeIfAbsent(target, ignored -> new Chamber());
            chamber.sources.put(emitter, incoming);
            chamber.light = null;
            if (target.equals(oldTarget)) {
                return;
            }
        }
        if (oldTarget == null) {
            return;
        }

        Chamber old = chambers.get(oldTarget);
        old.sources.remove(emitter);
        old.light = null;
        if (!old.sources.isEmpty()) {
            return;
        }

        chambers.remove(oldTarget);
    }

    public record Light(int portMask, double fluxLm) {
        public static final Light DARK = new Light(0, 0);

        public int targetProgress() {
            return PhotothermalHeatState.targetProgressFor(fluxLm);
        }
    }

    private record Input(BlockPos target, PhotothermalChamberPort port, double fluxLm) {
        private static @Nullable Input measure(StraightLaserBeam beam, StraightLaserHit end, BlockPos owner, PhotothermalChamberPort port) {
            PortFootprint patch = end.portLight();
            if (patch == null) {
                Leg leg = beam.hit().lastLeg();
                if (leg instanceof Reflection reflection) {
                    patch = reflection.light();
                }
                else if (leg instanceof Transmission transmission && transmission.light() != null) {
                    patch = transmission.light();
                }
                else {
                    BeamWidthProfile profile = leg instanceof Transmission transmission ? transmission.profile() : BeamWidthProfile.ONE_PIXEL;
                    patch = PortFootprint.axial(owner, port, end, profile);
                }
            }
            if (patch == null || patch.area() == 0) {
                return null;
            }

            return new Input(owner, port, beam.fluxLm() * patch.fraction());
        }
    }

    private static final class Chamber {
        private final Map<BlockPos, Input> sources = new HashMap<>();
        private @Nullable Light light;

        private Light light() {
            if (light != null) {
                return light;
            }

            int mask = 0;
            double total = 0;
            double roundingError = 0;
            for (Input input : sources.values()) {
                mask |= input.port().getMask();
                double adjusted = input.fluxLm() - roundingError;
                double next = total + adjusted;
                roundingError = (next - total) - adjusted;
                total = next;
            }

            light = new Light(mask, total);
            return light;
        }
    }
}
