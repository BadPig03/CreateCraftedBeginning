package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.TaperedLaserQuery.Stationary;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.VisibleEntityClip.Body;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBEntityFlags;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class EntityBeamPath {
    final StraightLaserBeam beam;
    private final List<AABB> bounds = new ArrayList<>();
    private List<Body> previous = List.of();
    private @Nullable Blockage result;

    EntityBeamPath(StraightLaserBeam beam, @Nullable ShutterOpticalPath outgoing) {
        this.beam = beam;
        StraightLaserHit hit = beam.hit();
        SquareBeamSweep frame = new SquareBeamSweep(beam.direction(), beam.transverse());
        PortFootprint light = hit.portLight();
        double length = light == null ? hit.distance() : Math.max(hit.distance(), light.far());
        BearingBeamFrame direct = new BearingBeamFrame(beam.start(), frame.direction, frame.transverse, length, BeamWidthProfile.ONE_PIXEL, true);
        bounds.add(direct.bounds(direct.start(), direct.start().add(frame.direction.scale(length)), frame));
        if (outgoing != null) {
            outgoing.addBounds(bounds);
        }
    }

    private static boolean canBlock(Entity entity) {
        return entity.isAlive() && !entity.isSpectator() && !(entity instanceof AbstractContraptionEntity) && !CCBEntityFlags.LASER_TRANSPARENT.matches(entity);
    }

    @Nullable Blockage sample(ServerLevel level, @Nullable StraightLaserCache cache) {
        List<Entity> candidates = new ArrayList<>();
        for (AABB area : bounds) {
            for (Entity entity : level.getEntities((Entity) null, area, EntityBeamPath::canBlock)) {
                if (!candidates.contains(entity)) {
                    candidates.add(entity);
                }
            }
        }
        return project(level, cache, candidates);
    }

    @Nullable Blockage reclip(ServerLevel level, @Nullable StraightLaserCache cache, List<Entity> blockers) {
        List<Entity> candidates = new ArrayList<>();
        for (Entity entity : blockers) {
            if (canBlock(entity) && bounds.stream().anyMatch(entity.getBoundingBox()::intersects)) {
                candidates.add(entity);
            }
        }
        return project(level, cache, candidates);
    }

    private @Nullable Blockage project(ServerLevel level, @Nullable StraightLaserCache cache, List<Entity> candidates) {
        if (candidates.isEmpty()) {
            previous = List.of();
            result = null;
            return null;
        }

        candidates.sort(Comparator.comparingInt(Entity::getId));
        List<Body> bodies = new ArrayList<>(candidates.size());
        for (Entity entity : candidates) {
            AABB box = entity.getBoundingBox();
            if (box.minX < box.maxX && box.minY < box.maxY && box.minZ < box.maxZ) {
                bodies.add(new Body(entity, box));
            }
        }
        if (previous.equals(bodies)) {
            return result;
        }

        VisibleEntityClip clip = new VisibleEntityClip(bodies);
        List<Target> targets = StraightLaserRuntime.mountedTargets(level);
        MountedTrace moving = targets.isEmpty() ? null : new MountedTrace(level, beam.emitter(), targets);
        List<Stationary> prefix = cache == null ? null : cache.prefix();
        StraightLaserHit hit = TaperedLaserQuery.project(level, beam.emitter(), beam.facing(), beam.range(), beam.mounted(), moving, prefix, clip).hit();
        List<Entity> illuminated = clip.targets();
        previous = bodies;
        result = illuminated.isEmpty() ? null : new Blockage(hit, illuminated);
        return result;
    }

    record Blockage(StraightLaserHit stop, List<Entity> targets) {
    }
}
