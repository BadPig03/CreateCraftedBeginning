package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamMote {
    private BeamMote() {
    }

    static void draw(VertexConsumer vertices, Pose pose, float x, float y, float z, double halfSize, int alpha) {
        int encodedHalfSize = (int) Math.round(halfSize * 8192);
        vertices.addVertex(pose, x, y, z).setUv(-1, -1).setColor(encodedHalfSize, 255, 255, alpha);
        vertices.addVertex(pose, x, y, z).setUv(1, -1).setColor(encodedHalfSize, 255, 255, alpha);
        vertices.addVertex(pose, x, y, z).setUv(1, 1).setColor(encodedHalfSize, 255, 255, alpha);
        vertices.addVertex(pose, x, y, z).setUv(-1, 1).setColor(encodedHalfSize, 255, 255, alpha);
    }
}
