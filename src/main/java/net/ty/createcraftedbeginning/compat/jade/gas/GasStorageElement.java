package net.ty.createcraftedbeginning.compat.jade.gas;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.compat.jade.internal.JadeClientInternalBridge;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import snownee.jade.api.ui.Element;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasStorageElement extends Element {
    private final int tint;

    GasStorageElement(int tint) {
        this.tint = tint;
    }

    private static void fill(GuiGraphics graphics, float minX, float minY, float maxX, float maxY, int color) {
        Matrix4f matrix = graphics.pose().last().pose();
        if (minX < maxX) {
            float swapX = minX;
            minX = maxX;
            maxX = swapX;
        }
        if (minY < maxY) {
            float swapY = minY;
            minY = maxY;
            maxY = swapY;
        }

        color = JadeClientInternalBridge.applyOverlayAlpha(color);
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        buffer.addVertex(matrix, minX, maxY, 0).setColor(color);
        buffer.addVertex(matrix, maxX, maxY, 0).setColor(color);
        buffer.addVertex(matrix, maxX, minY, 0).setColor(color);
        buffer.addVertex(matrix, minX, minY, 0).setColor(color);
        graphics.flush();
    }

    @Override
    public Vec2 getSize() {
        return new Vec2(16, 16);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void render(GuiGraphics guiGraphics, float x, float y, float maxX, float maxY) {
        if (tint == 0) {
            return;
        }

        float gasHeight = Math.max(1, size.y);
        int color = JadeClientInternalBridge.applyOverlayAlpha(tint);
        float bottom = y + size.y;
        fill(guiGraphics, x, bottom - gasHeight, x + size.x, bottom, color);
    }

    @Override
    public @Nullable String getMessage() {
        return null;
    }
}
