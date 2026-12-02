package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TeslaTurbineRenderer extends KineticBlockEntityRenderer<TeslaTurbineBlockEntity> {
    private static final double ROTOR_OVERHANG = 1.5 * Math.sqrt(2) - 0.5;

    public TeslaTurbineRenderer(Context context) {
        super(context);
    }

    private static SuperByteBuffer rotateToAxis(SuperByteBuffer buffer, Axis axis) {
        switch (axis) {
            case Z -> buffer.rotateCentered(Mth.HALF_PI, Axis.X);
            case X -> buffer.rotateCentered(-Mth.HALF_PI, Axis.Z);
        }
        return buffer;
    }

    @Override
    public AABB getRenderBoundingBox(TeslaTurbineBlockEntity turbine) {
        BlockState state = turbine.getBlockState();
        AABB shaft = new AABB(turbine.getBlockPos());
        if (state.getValue(TeslaTurbineBlock.ROTOR) == 0) {
            return shaft;
        }

        Axis axis = state.getValue(TeslaTurbineBlock.AXIS);
        return shaft.inflate(axis == Axis.X ? 0 : ROTOR_OVERHANG, axis == Axis.Y ? 0 : ROTOR_OVERHANG, axis == Axis.Z ? 0 : ROTOR_OVERHANG);
    }

    @Override
    protected void renderSafe(TeslaTurbineBlockEntity blockEntity, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (VisualizationManager.supportsVisualization(blockEntity.getLevel())) {
            return;
        }

        BlockState blockState = blockEntity.getBlockState();
        Axis rotationAxis = blockState.getValue(TeslaTurbineBlock.AXIS);
        SuperByteBuffer shaft = rotateToAxis(getRotatedModel(blockEntity, blockState), rotationAxis);
        float rotationAngle = getAngleForBe(blockEntity, blockEntity.getBlockPos(), rotationAxis);
        kineticRotationTransform(shaft, blockEntity, Axis.Y, rotationAngle, light).renderInto(poseStack, buffer.getBuffer(RenderType.cutoutMipped()));

        int rotorCount = blockState.getValue(TeslaTurbineBlock.ROTOR);
        if (rotorCount == 0) {
            return;
        }

        float rotorSpacing = 14.0F / (rotorCount + 1);
        for (int rotorIndex = 0; rotorIndex < rotorCount; rotorIndex++) {
            SuperByteBuffer rotorBuffer = rotateToAxis(CachedBuffers.partial(CCBPartialModels.TESLA_TURBINE_ROTOR, blockState), rotationAxis);
            rotorBuffer.translate(0, (rotorSpacing * (rotorIndex + 1) - 7) / 16, 0);
            kineticRotationTransform(rotorBuffer, blockEntity, Axis.Y, rotationAngle, light).renderInto(poseStack, buffer.getBuffer(RenderType.cutoutMipped()));
        }
    }

    @Override
    protected SuperByteBuffer getRotatedModel(TeslaTurbineBlockEntity blockEntity, BlockState blockState) {
        return CachedBuffers.partial(AllPartialModels.SHAFT, blockState);
    }

}
