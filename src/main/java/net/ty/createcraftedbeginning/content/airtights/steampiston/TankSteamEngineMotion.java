package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
final class TankSteamEngineMotion {
    private static final float EXHAUST_LEAD_DEGREES = 75;
    private static final float EXHAUST_VOLUME = 1.5f;
    private float previousAngle = Float.NaN;

    static float getPistonAngle(SteamDriveShaftBlockEntity shaft, Axis axis, Direction facing, Linkage linkage) {
        float angle = KineticBlockEntityRenderer.getAngleForBe(shaft, shaft.getBlockPos(), axis);
        if (axis.isHorizontal() && facing.getAxis() == Axis.X ^ facing.getAxisDirection() == AxisDirection.POSITIVE) {
            angle = -angle;
        }
        if (axis == Axis.X && facing == Direction.DOWN) {
            angle = -angle;
        }

        if (linkage == Linkage.SINGLE) {
            return angle;
        }

        float phase = axis.isVertical() ? -AngleHelper.horizontalAngle(facing) : AngleHelper.verticalAngle(facing);
        return angle + AngleHelper.rad(phase);
    }

    void tick(Level level, BlockPos enginePos, BlockState state) {
        BlockPos target = SteamEngineBlock.getShaftPos(state, enginePos);
        if (!level.isLoaded(target) || !(level.getBlockEntity(target) instanceof SteamDriveShaftBlockEntity shaft) || !shaft.isPoweredBy(enginePos) || shaft.getGeneratedSpeed() == 0 || shaft.getSpeed() == 0) {
            previousAngle = Float.NaN;
            return;
        }

        Direction facing = SteamEngineBlock.getFacing(state);
        Axis axis = KineticBlockEntityRenderer.getRotationAxisOf(shaft);
        if (axis == facing.getAxis()) {
            previousAngle = Float.NaN;
            return;
        }

        Linkage linkage = Linkage.resolve(level, target, axis, facing);
        float angle = AngleHelper.deg(getPistonAngle(shaft, axis, facing, linkage));
        if (!advanceExhaustPhase(angle)) {
            return;
        }

        float pitch = 1.18f - level.random.nextFloat() * 0.25f;
        level.playLocalSound(enginePos.getX(), enginePos.getY(), enginePos.getZ(), SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, EXHAUST_VOLUME, pitch, false);
        AllSoundEvents.STEAM.playAt(level, enginePos, EXHAUST_VOLUME / 16, 0.8f, false);
    }

    private boolean advanceExhaustPhase(float angle) {
        float travel = Mth.wrapDegrees(angle - previousAngle);
        previousAngle = angle;
        if (travel < 0) {
            return Mth.positiveModulo(180 - EXHAUST_LEAD_DEGREES - angle, 360) < -travel;
        }

        return Mth.positiveModulo(angle - EXHAUST_LEAD_DEGREES, 360) < travel;
    }

    enum Linkage {
        SINGLE, SHARED_CRANK, ROD_ONLY;

        static Linkage resolve(Level level, BlockPos shaftPos, Axis axis, Direction facing) {
            Linkage linkage = SINGLE;
            for (Direction other : Iterate.directions) {
                if (other == facing || other.getAxis() == axis) {
                    continue;
                }

                BlockPos pos = shaftPos.relative(other.getOpposite(), 2);
                if (!level.isLoaded(pos)) {
                    continue;
                }

                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof TankSteamEngineBlock) || SteamEngineBlock.getFacing(state) != other) {
                    continue;
                }

                if (other.get3DDataValue() < facing.get3DDataValue()) {
                    return ROD_ONLY;
                }

                linkage = SHARED_CRANK;
            }
            return linkage;
        }
    }
}
