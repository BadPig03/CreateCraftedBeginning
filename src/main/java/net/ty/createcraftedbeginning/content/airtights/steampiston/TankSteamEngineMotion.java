package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
    private static final float EXHAUST_VOLUME = 1.5F;
    private float previousPhase = Float.NaN;

    static float getPistonAngle(SteamDriveShaftBlockEntity shaft, Axis axis, Direction facing) {
        float angle = KineticBlockEntityRenderer.getAngleForBe(shaft, shaft.getBlockPos(), axis);
        if (axis.isHorizontal() && (facing.getAxis() == Axis.X ^ facing.getAxisDirection() == AxisDirection.POSITIVE)) {
            angle = -angle;
        }
        if (axis == Axis.X && facing == Direction.DOWN) {
            angle = -angle;
        }

        return angle;
    }

    void tick(Level level, BlockPos enginePos, BlockState state) {
        BlockPos target = SteamEngineBlock.getShaftPos(state, enginePos);
        if (!level.isLoaded(target) || !(level.getBlockEntity(target) instanceof SteamDriveShaftBlockEntity shaft) || !shaft.isPoweredBy(enginePos) || shaft.engineEfficiency <= 0 || shaft.hasSource() || shaft.getSpeed() == 0) {
            previousPhase = Float.NaN;
            return;
        }

        Direction facing = SteamEngineBlock.getFacing(state);
        Axis axis = KineticBlockEntityRenderer.getRotationAxisOf(shaft);
        if (axis == facing.getAxis()) {
            previousPhase = Float.NaN;
            return;
        }

        float angle = AngleHelper.deg(getPistonAngle(shaft, axis, facing));
        if (!advanceExhaustPhase(angle)) {
            return;
        }

        float pitch = 1.18F - level.random.nextFloat() * 0.25F;
        level.playLocalSound(enginePos.getX(), enginePos.getY(), enginePos.getZ(), SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, EXHAUST_VOLUME, pitch, false);
        AllSoundEvents.STEAM.playAt(level, enginePos, EXHAUST_VOLUME / 16, 0.8F, false);
    }

    private boolean advanceExhaustPhase(float angle) {
        boolean negative = angle < 0;
        float phase = (angle + (negative ? EXHAUST_LEAD_DEGREES - 180 : 360 - EXHAUST_LEAD_DEGREES)) % 360;
        float lastPhase = previousPhase;
        previousPhase = phase;
        if (negative) {
            return lastPhase < -180 && phase > -180;
        }

        return lastPhase > 180 && phase < 180;
    }
}
