package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderStateShard.ShaderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.IOException;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
public final class BeamInk {
    static final double CAP_LIFT = 0.002;

    private static ShaderInstance bodyShader;
    private static ShaderInstance coverageShader;
    private static ShaderInstance compositeShader;
    private static ShaderInstance depthStoreShader;
    private static ShaderInstance depthResolveShader;
    private static ShaderInstance cloudShader;
    private static ShaderInstance moteShader;
    private static ShaderInstance particleShader;
    private static ShaderInstance wallShader;
    private static boolean hasParticleDepth;
    static final VertexFormat WALL_FORMAT = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR).add("UV0", VertexFormatElement.UV0).add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    static final RenderType WALL = RenderType.create("ccb_wall_spot", WALL_FORMAT, Mode.QUADS, 1536, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> wallShader(-1))).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(false));
    static final RenderType BODY = RenderType.create("ccb_beam_body", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, Mode.QUADS, 1536, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> bodyShader)).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(false));
    static final RenderType MOTES = RenderType.create("ccb_beam_motes", DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS, 2048, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> moteShader)).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setWriteMaskState(RenderStateShard.COLOR_WRITE).setCullState(RenderStateShard.NO_CULL).createCompositeState(false));

    private BeamInk() {
    }

    public static void drawParticles(Camera camera, Runnable draw) {
        if (!hasParticleDepth || camera != Minecraft.getInstance().gameRenderer.getMainCamera() || RenderSystem.getShader() != GameRenderer.getParticleShader()) {
            draw.run();
            return;
        }

        RenderSystem.setShader(() -> particleShader);
        try {
            draw.run();
        }
        finally {
            RenderSystem.setShader(GameRenderer::getParticleShader);
        }
    }

    static ShaderInstance coverageShader(int cloudDepth) {
        return cloudDepth(coverageShader, cloudDepth);
    }

    static void setParticleDepth(@Nullable RenderTarget depth) {
        hasParticleDepth = depth != null;
        Object sampler = depth == null ? -1 : depth;
        moteShader.safeGetUniform("UseBeamDepth").set(hasParticleDepth ? 1 : 0);
        moteShader.setSampler("BeamDepth", sampler);
        particleShader.setSampler("BeamDepth", sampler);
    }

    static ShaderInstance wallShader(int cloudDepth) {
        return cloudDepth(wallShader, cloudDepth);
    }

    static ShaderInstance compositeShader(RenderTarget[] layers, boolean store) {
        ShaderInstance shader = store ? depthStoreShader : compositeShader;
        shader.setSampler("Shells", layers[0]);
        shader.setSampler("Core", layers[1]);
        shader.setSampler("Highlight", layers[2]);
        return shader;
    }

    static ShaderInstance depthResolveShader(RenderTarget atlas) {
        ShaderInstance shader = depthResolveShader;
        shader.setSampler("Surfaces", atlas);
        return shader;
    }

    static ShaderInstance cloudLayer(RenderTarget clouds, RenderTarget foreground) {
        ShaderInstance shader = cloudShader;
        shader.setSampler("CloudsSampler", clouds.getColorTextureId());
        shader.setSampler("ForegroundSampler", foreground.getColorTextureId());
        return shader;
    }

    static int sample(BeamSkin skin, Vec3 p) {
        Vec3 delta = p.subtract(skin.start());
        Vec3 direction = skin.direction();
        double along = delta.dot(direction);
        double width = skin.profile().widthAt(along);
        Vec3 across = skin.across();
        int u = channel(delta.dot(across) / width);
        int v = channel(delta.dot(direction.cross(across)) / width);
        int range = skin.boundary().path().range();
        int station = range == 0 ? 0 : (int) Math.round(1022 * Math.clamp((skin.travel() + along) / range, 0, 1));

        return u | v << 5 | station << 10 | packWidth(width) << 20;
    }

    static int endFace(int sample) {
        return sample | 1047552;
    }

    static void write(VertexConsumer vertex, int packed, short brightness, BeamShell shell, boolean hitsBlock) {
        int material = shell.ordinal() | (hitsBlock ? 8 : 0);
        vertex.setColor(packed & 255, packed >>> 8 & 255, packed >>> 16 & 255, packed >>> 24).setUv2(brightness, material);
    }

    private static ShaderInstance cloudDepth(ShaderInstance shader, int cloudDepth) {
        shader.safeGetUniform("CloudForeground").set(cloudDepth >= 0 ? 1 : 0);
        shader.setSampler("CloudDepth", cloudDepth);
        return shader;
    }

    @SubscribeEvent
    private static void register(RegisterShadersEvent event) throws IOException {
        ResourceProvider resources = event.getResourceProvider();
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("laser_clouds"), DefaultVertexFormat.BLIT_SCREEN), loaded -> cloudShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("wall_spot"), WALL_FORMAT), loaded -> wallShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_body"), DefaultVertexFormat.POSITION_COLOR_LIGHTMAP), loaded -> bodyShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_mote"), DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> moteShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_particle"), DefaultVertexFormat.PARTICLE), loaded -> particleShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_coverage"), DefaultVertexFormat.POSITION_COLOR_LIGHTMAP), loaded -> {
            coverageShader = loaded;
            try (CloudDrawState ignored = new CloudDrawState()) {
                AxialLaserDisplay.reload();
                BeamCoverage.release();
            }
        });
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_composite"), DefaultVertexFormat.BLIT_SCREEN), loaded -> compositeShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_depth_store"), DefaultVertexFormat.BLIT_SCREEN), loaded -> depthStoreShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_depth_resolve"), DefaultVertexFormat.BLIT_SCREEN), loaded -> depthResolveShader = loaded);
    }

    private static int channel(double offset) {
        return Math.clamp(Math.round((offset + 0.5) * 31), 0, 31);
    }

    private static int packWidth(double width) {
        int half = Short.toUnsignedInt(Float.floatToFloat16((float) width));
        return Math.min(0x7BFF, half + 4) >>> 3;
    }
}
