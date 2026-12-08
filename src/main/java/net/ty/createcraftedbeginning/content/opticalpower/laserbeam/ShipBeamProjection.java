package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlockEntity;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.BodyPose;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.RenderSource;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ShipBeamProjection {
    private final BlockPos source;
    private final List<ShipShutter> shutters = new ArrayList<>();
    private List<BlockPos> anchors = List.of();
    private List<AbstractContraptionEntity> contraptions = List.of();
    private @Nullable AABB firstBounds;
    private @Nullable ShutterOpticalPath rest;
    private @Nullable StraightLaserBeam beam;

    public ShipBeamProjection(BlockPos source) {
        this.source = source;
    }

    public @Nullable StraightLaserBeam sample(Level level, float partialTick, boolean changed) {
        if (!level.isLoaded(source) || !(level.getBlockEntity(source) instanceof LaserEmitterBlockEntity emitter)) {
            beam = null;
            return null;
        }

        Vec3 center = Vec3.atCenterOf(source);
        int range = emitter.getBeamRange();
        CoordinateTransform pose = SubLevelBridge.createRenderTransform(level, center, partialTick);
        if (!pose.inSubLevel()) {
            beam = null;
            return null;
        }

        Direction facing = emitter.getBlockState().getValue(LaserEmitterBlock.FACING);
        Launch launch = Launch.of(center, facing, pose);
        Vec3 start = launch.start();
        if (changed) {
            AABB reach = new AABB(start, start).inflate(range + StraightLaserQuery.OWNER_PADDING);
            anchors = SubLevelBridge.renderBodyAnchors(level, reach);
            contraptions = level.getEntitiesOfClass(AbstractContraptionEntity.class, reach);
            shutters.clear();
        }
        if (anchors.isEmpty()) {
            beam = null;
            return null;
        }

        StraightLaserBeam cached = beam;
        boolean dirty = changed || cached == null || cached.range() != range || cached.facing() != facing || !launch.equals(cached.mounted());
        for (int i = 0; i < anchors.size(); i++) {
            BlockPos anchor = anchors.get(i);
            Vec3 anchorCenter = Vec3.atCenterOf(anchor);
            RenderSource body = SubLevelBridge.captureRenderSource(level, anchorCenter, partialTick);
            AABB bounds = SubLevelBridge.sourceBounds(level, anchorCenter);
            if (body == null || bounds == null || !level.isLoaded(anchor)) {
                beam = null;
                return null;
            }

            BodyPose current = new BodyPose(body.id(), bounds, body.geometry());
            ShipShutter before = i < shutters.size() ? shutters.get(i) : null;
            if (before != null && before.matches(current) && before.owns(current.id())) {
                continue;
            }

            ShipShutter next = new ShipShutter(level, current);
            if (before == null) {
                shutters.add(next);
                dirty = true;
                continue;
            }

            shutters.set(i, next);
            dirty = dirty || crosses(before.bounds(), before) || crosses(next.bounds(), next);
        }
        if (!dirty) {
            return visible();
        }

        List<Target> targets = List.copyOf(shutters);
        StraightLaserHit world = ObliqueLaserQuery.fromShip(level, launch, range).hit();
        ShutterBeamClip shutter = ShutterBeamClip.fromShip(targets, source, launch, world);
        StraightLaserHit hit;
        if (shutter != null) {
            hit = shutter.follow(level, source, launch.frame(range), range, targets).hit();
        }
        else {
            ShutterOpticalPath path = launch.path(world);
            hit = path == null ? world : path.trace(level, source, range, null, targets).hit();
        }
        beam = new StraightLaserBeam(source, facing, range, 0, hit, launch);
        firstBounds = launch.frame(hit.distance()).bounds(start, hit.center(), new SquareBeamSweep(launch.direction(), launch.transverse()));
        rest = launch.path(hit);
        return visible();
    }

    private boolean crosses(AABB bounds, @Nullable ShipShutter body) {
        AABB first = firstBounds;
        if (first != null && first.intersects(bounds) && (body == null || body.overlaps(first))) {
            return true;
        }

        ShutterOpticalPath path = rest;
        return path != null && path.crosses(bounds, body);
    }

    private @Nullable StraightLaserBeam visible() {
        StraightLaserBeam candidate = beam;
        if (candidate == null || candidate.hit().terminal().reason() == Stop.UNLOADED) {
            return null;
        }

        for (AbstractContraptionEntity contraption : contraptions) {
            if (!contraption.isRemoved() && crosses(contraption.getBoundingBox(), null)) {
                return null;
            }
        }
        return candidate;
    }
}
