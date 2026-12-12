package net.ty.createcraftedbeginning.mixin.client.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamInk;
import net.ty.createcraftedbeginning.platform.access.client.ParticleEngineAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Queue;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin implements ParticleEngineAccess {
    @Shadow
    @Final
    private Map<ParticleRenderType, Queue<Particle>> particles;

    @Override
    public boolean ccb$hasRenderableParticles() {
        for (Entry<ParticleRenderType, Queue<Particle>> entry : particles.entrySet()) {
            if (entry.getKey() == ParticleRenderType.NO_RENDER || entry.getValue().isEmpty()) {
                continue;
            }

            return true;
        }

        return false;
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "render(Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;Ljava/util/function/Predicate;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V"))
    private void ccb$render(MeshData mesh, Operation<Void> original, @Local(argsOnly = true) Camera camera) {
        BeamInk.drawParticles(camera, () -> original.call(mesh));
    }
}
