package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshRenderer;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.CYCLE_TICKS;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.IDLE_TICKS;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.NOZZLE_TICKS;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.TIP_TICKS;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasExchangeChamberRenderer extends SmartBlockEntityRenderer<GasExchangeChamberBlockEntity> {
    public GasExchangeChamberRenderer(Context context) {
        super(context);
    }

    static float getNozzleSqueeze(float ticks) {
        float travel = Math.min(ticks, CYCLE_TICKS - ticks) - IDLE_TICKS;
        return 0.75F * -Mth.clamp(travel / NOZZLE_TICKS, 0, 1);
    }

    static float getNozzleSqueezePart(float ticks) {
        float travel = Math.min(ticks, CYCLE_TICKS - ticks) - IDLE_TICKS - NOZZLE_TICKS;
        return 0.2F * -Mth.clamp(travel / TIP_TICKS, 0, 1);
    }

    private static void renderPart(PartialModel model, BlockState state, PoseStack poseStack, MultiBufferSource buffer, int light) {
        CachedBuffers.partial(model, state).light(light).renderInto(poseStack, buffer.getBuffer(RenderType.cutoutMipped()));
    }

    @Override
    protected void renderSafe(GasExchangeChamberBlockEntity blockEntity, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(blockEntity, partialTicks, poseStack, buffer, light, overlay);
        if (VisualizationManager.supportsVisualization(blockEntity.getLevel())) {
            return;
        }

        poseStack.pushPose();

        BlockState blockState = blockEntity.getBlockState();
        float processingTicks = blockEntity.getRenderedProcessingTicks(partialTicks);

        poseStack.translate(0, getNozzleSqueeze(processingTicks), 0);
        renderPart(CCBPartialModels.GAS_EXCHANGE_CHAMBER_NOZZLE, blockState, poseStack, buffer, light);
        poseStack.translate(0, getNozzleSqueezePart(processingTicks), 0);
        renderPart(CCBPartialModels.GAS_EXCHANGE_CHAMBER_NOZZLE_TOP, blockState, poseStack, buffer, light);
        renderPart(CCBPartialModels.GAS_EXCHANGE_CHAMBER_NOZZLE_BOTTOM, blockState, poseStack, buffer, light);

        ItemStack installedFilter = blockEntity.getInstalledFilter();
        if (!installedFilter.isEmpty()) {
            FilterMeshRenderer.render(installedFilter, blockState, poseStack, buffer, light, overlay);
        }

        poseStack.popPose();
    }
}
