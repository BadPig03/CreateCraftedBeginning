package net.ty.createcraftedbeginning.content.airtights.pressureregulation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform.Sided;
import dev.engine_room.flywheel.lib.transform.PoseTransformStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.gas.visual.GasPipeOrientation;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OutletPressureValueBox extends Sided {
    @Override
    protected Vec3 getSouthLocation() {
        return VecHelper.voxelSpace(8, 8, 14.5);
    }

    @Override
    protected boolean isSideActive(BlockState state, Direction side) {
        return side == GasPipeOrientation.panel(state, state.getValue(BlockStateProperties.FACING).getAxis());
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack poseStack) {
        Direction panel = getSide();
        TransformStack<PoseTransformStack> transform = TransformStack.of(poseStack);
        if (panel == Direction.UP) {
            transform.rotateXDegrees(90);
            return;
        }

        if (panel == Direction.DOWN) {
            transform.rotateXDegrees(-90);
            return;
        }

        transform.rotateYDegrees(180 - panel.toYRot());
    }

    @Override
    public float getScale() {
        return super.getScale() * 1.02F;
    }
}
