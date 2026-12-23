package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineMotion.Linkage;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TankSteamEngineRenderer extends SafeBlockEntityRenderer<TankSteamEngineBlockEntity> {
    public TankSteamEngineRenderer(Context ignoredContext) {
    }

    @Override
    protected void renderSafe(TankSteamEngineBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || VisualizationManager.supportsVisualization(level)) {
            return;
        }

        TankSteamEnginePose pose = TankSteamEnginePose.resolve(be, level);
        if (pose == null) {
            return;
        }

        BlockState state = be.getBlockState();
        SuperByteBuffer piston = CachedBuffers.partial(AllPartialModels.ENGINE_PISTON, state);
        SuperByteBuffer rod = CachedBuffers.partial(pose.rodModel(), state);
        Linkage linkage = pose.linkage();
        SuperByteBuffer connector = linkage == Linkage.ROD_ONLY ? null : CachedBuffers.partial(AllPartialModels.ENGINE_CONNECTOR, state);
        SuperByteBuffer pin = linkage == Linkage.SHARED_CRANK ? CachedBuffers.partial(CCBPartialModels.STEAM_ENGINE_CRANK_PIN, state) : null;
        pose.apply(piston, rod, connector, pin);
        VertexConsumer vertices = buffer.getBuffer(RenderType.solid());
        piston.light(light).renderInto(ms, vertices);
        rod.light(light).renderInto(ms, vertices);
        if (connector == null) {
            return;
        }

        connector.light(light).renderInto(ms, vertices);
        if (pin == null) {
            return;
        }

        pin.light(light).renderInto(ms, vertices);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
