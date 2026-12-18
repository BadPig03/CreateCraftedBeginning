package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.BoxEntry;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBEntityFlags;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class EntityBeamPath {
    final StraightLaserBeam beam;
    final @Nullable BlockPos terminalBlock;
    private final BearingBeamFrame direct;
    private final AABB bounds;
    private final BoxEntry contact;
    private final @Nullable ShutterOpticalPath outgoing;

    EntityBeamPath(StraightLaserBeam beam, @Nullable ShutterOpticalPath outgoing) {
        this.beam = beam;
        this.outgoing = outgoing;
        StraightLaserHit hit = beam.hit();
        StraightLaserHit terminal = hit.terminal();
        terminalBlock = terminal.reason() == Stop.BLOCK ? terminal.obstacle() : null;
        SquareBeamSweep frame = new SquareBeamSweep(beam.direction(), beam.transverse());
        direct = new BearingBeamFrame(beam.start(), frame.direction, frame.transverse, hit.distance(), BeamWidthProfile.ONE_PIXEL, true);
        bounds = direct.bounds(direct.start(), hit.center(), frame);
        contact = direct.contact(frame);
    }

    static @Nullable Blockage first(List<Entity> candidates, BearingBeamFrame frame, BoxEntry contact) {
        Vec3 start = frame.start();
        double nearest = frame.length();
        Entity target = null;
        for (Entity entity : candidates) {
            AABB box = entity.getBoundingBox();
            double distance = contact.first(box.minX - start.x, box.minY - start.y, box.minZ - start.z, box.maxX - start.x, box.maxY - start.y, box.maxZ - start.z);
            if (distance >= nearest) {
                continue;
            }

            nearest = distance;
            target = entity;
        }
        if (target == null) {
            return null;
        }

        Vec3 center = start.add(frame.direction().scale(nearest));
        return new Blockage(new StraightLaserHit(nearest, center, Stop.ENTITY, null), target);
    }

    private static boolean canBlock(Entity entity) {
        return entity.isAlive() && !entity.isSpectator() && !(entity instanceof AbstractContraptionEntity) && !CCBEntityFlags.LASER_TRANSPARENT.matches(entity);
    }

    @Nullable Blockage sample(ServerLevel level) {
        return first(area -> level.getEntities((Entity) null, area, EntityBeamPath::canBlock));
    }

    @Nullable Blockage reclip(Entity blocker) {
        if (!canBlock(blocker)) {
            return null;
        }

        List<Entity> candidates = List.of(blocker);
        AABB box = blocker.getBoundingBox();
        return first(area -> {
            if (!area.intersects(box)) {
                return List.of();
            }

            return candidates;
        });
    }

    private @Nullable Blockage first(Function<AABB, List<Entity>> candidates) {
        Blockage hit = first(candidates.apply(bounds), direct, contact);
        if (hit != null || outgoing == null) {
            return hit;
        }

        return outgoing.firstEntity(candidates);
    }

    record Blockage(StraightLaserHit stop, Entity entity) {
    }
}
