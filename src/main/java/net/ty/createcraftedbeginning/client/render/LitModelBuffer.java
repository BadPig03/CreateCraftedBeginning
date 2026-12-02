package net.ty.createcraftedbeginning.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LitModelBuffer {
    private LitModelBuffer() {
    }

    public static void render(SuperByteBuffer buffer, PoseStack poseStack, MultiBufferSource bufferSource, RenderType renderType, Level level, int light, @Nullable Matrix4f matrixWorld) {
        try {
            if (matrixWorld != null) {
                buffer.useLevelLight(level, matrixWorld);
            }
            buffer.light(light).renderInto(poseStack, bufferSource.getBuffer(renderType));
        }
        finally {
            buffer.reset();
        }
    }
}
