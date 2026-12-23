package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.Affine;
import net.createmod.catnip.math.AngleHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineMotion.Linkage;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record TankSteamEnginePose(Direction facing, boolean roll90, Linkage linkage, float angle) {
    private static final float CRANK_RADIUS = 0.375f;
    private static final float ROD_LENGTH = 0.875f;

    static @Nullable TankSteamEnginePose resolve(TankSteamEngineBlockEntity be, Level level) {
        BlockState blockState = be.getBlockState();
        Direction facing = SteamEngineBlock.getFacing(blockState);
        Axis facingAxis = facing.getAxis();
        BlockPos target = SteamEngineBlock.getShaftPos(blockState, be.getBlockPos());
        if (!level.isLoaded(target) || !(level.getBlockEntity(target) instanceof SteamDriveShaftBlockEntity shaft)) {
            return null;
        }

        Axis axis = KineticBlockEntityRenderer.getRotationAxisOf(shaft);
        if (axis == facingAxis) {
            return null;
        }

        Linkage linkage = Linkage.resolve(level, target, axis, facing);
        float angle = TankSteamEngineMotion.getPistonAngle(shaft, axis, facing, linkage);
        boolean roll90 = facingAxis.isHorizontal() && axis == Axis.Y || facingAxis.isVertical() && axis == Axis.Z;
        return new TankSteamEnginePose(facing, roll90, linkage, angle);
    }

    PartialModel rodModel() {
        if (linkage == Linkage.SINGLE) {
            return AllPartialModels.ENGINE_LINKAGE;
        }

        return CCBPartialModels.STEAM_ENGINE_SHARED_LINKAGE;
    }

    <T extends Affine<T>> void apply(T piston, T rod, @Nullable T connector, @Nullable T pin) {
        float transverse = CRANK_RADIUS * Mth.cos(angle);
        float offset = 1.25f + CRANK_RADIUS * Mth.sin(angle) - Mth.sqrt(Mth.square(ROD_LENGTH) - Mth.square(transverse));
        float linkageAngle = (float) Math.asin(transverse / ROD_LENGTH);
        orient(piston).translateY(offset);
        orient(rod).translate(0, offset + 1.25f, 0.5f).rotateX(linkageAngle).translate(0, -0.25f, -0.5f);
        if (connector == null) {
            return;
        }

        crank(connector);
        if (pin == null) {
            return;
        }

        crank(pin);
    }

    private <T extends Affine<T>> T orient(T model) {
        model.center().rotateYDegrees(AngleHelper.horizontalAngle(facing)).rotateXDegrees(AngleHelper.verticalAngle(facing) + 90);
        if (roll90) {
            model.rotateYDegrees(-90);
        }

        return model.uncenter();
    }

    private <T extends Affine<T>> void crank(T model) {
        orient(model).translateY(2).rotateXCentered(-(angle + Mth.HALF_PI));
    }
}
