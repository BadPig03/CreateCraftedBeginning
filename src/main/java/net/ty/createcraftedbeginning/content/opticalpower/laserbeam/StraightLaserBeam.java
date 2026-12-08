package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record StraightLaserBeam(BlockPos emitter, Direction facing, int range, double fluxLm, StraightLaserHit hit, @Nullable Launch mounted) {
    public static final int MAX_RANGE = 32;

    public StraightLaserBeam(BlockPos emitter, Direction facing, int range, double fluxLm, StraightLaserHit hit) {
        this(emitter, facing, range, fluxLm, hit, null);
    }

    public static StraightLaserBeam forScene(Level level, BlockPos source, Direction facing, int range, double fluxLm) {
        StraightLaserHit hit = TaperedLaserQuery.scene(level, source, facing, range);
        return new StraightLaserBeam(source, facing, range, fluxLm, hit);
    }

    public Vec3 start() {
        if (mounted == null) {
            return Vec3.atCenterOf(emitter).relative(facing, 0.5);
        }

        return mounted.start();
    }

    public Vec3 direction() {
        if (mounted == null) {
            return Vec3.atLowerCornerOf(facing.getNormal());
        }

        return mounted.direction();
    }

    public Vec3 transverse() {
        if (mounted == null) {
            return Launch.across(facing);
        }

        return mounted.transverse();
    }

    public record Launch(Vec3 start, Vec3 direction, Vec3 transverse) {
        public static Launch of(Vec3 center, Direction facing, CoordinateTransform pose) {
            return new Launch(pose.transformPosition(center.relative(facing, 0.5)), pose.transformNormal(Vec3.atLowerCornerOf(facing.getNormal())).normalize(), pose.transformNormal(across(facing)).normalize());
        }

        static @Nullable Launch of(ServerLevel level, BlockPos owner, Direction facing) {
            Vec3 center = Vec3.atCenterOf(owner);
            CoordinateTransform pose = SubLevelBridge.createLogicalTransform(level, center);
            if (!pose.inSubLevel()) {
                return null;
            }

            return of(center, facing, pose);
        }

        private static Vec3 across(Direction facing) {
            if (facing.getAxis().isVertical()) {
                return Vec3.atLowerCornerOf(Direction.EAST.getNormal());
            }

            return Vec3.atLowerCornerOf(Direction.UP.getNormal());
        }

        BearingBeamFrame frame(double length) {
            return new BearingBeamFrame(start, direction, transverse, length, BeamWidthProfile.ONE_PIXEL, false);
        }

        @Nullable ShutterOpticalPath path(StraightLaserHit hit) {
            return ShutterOpticalPath.of(hit, direction, transverse);
        }
    }
}
