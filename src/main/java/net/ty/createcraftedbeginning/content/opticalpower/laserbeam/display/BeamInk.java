package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.IOException;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class BeamInk extends RenderType {
    static final double CAP_LIFT = 0.002;

    private static ShaderInstance bodyShader;
    private static ShaderInstance coverageShader;
    private static ShaderInstance compositeShader;
    private static ShaderInstance cloudShader;
    private static ShaderInstance moteShader;
    private static ShaderInstance wallShader;
    static final VertexFormat WALL_FORMAT = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR).add("UV0", VertexFormatElement.UV0).add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    static final RenderType WALL = create("ccb_wall_spot", WALL_FORMAT, Mode.QUADS, 1536, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> wallShader(-1))).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    static final RenderType BODY = create("ccb_beam_body", DefaultVertexFormat.POSITION_COLOR_LIGHTMAP, Mode.QUADS, 1536, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> bodyShader)).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    static final RenderType MOTES = create("ccb_beam_motes", DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS, 2048, false, false, CompositeState.builder().setShaderState(new ShaderStateShard(() -> moteShader)).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));

    private BeamInk(String name, VertexFormat format, Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    static ShaderInstance coverageShader(int cloudDepth) {
        return cloudDepth(coverageShader, cloudDepth);
    }

    static ShaderInstance wallShader(int cloudDepth) {
        return cloudDepth(wallShader, cloudDepth);
    }

    static ShaderInstance compositeShader(RenderTarget[] layers) {
        ShaderInstance shader = compositeShader;
        shader.setSampler("Outer", layers[0]);
        shader.setSampler("Middle", layers[1]);
        shader.setSampler("Core", layers[2]);
        shader.setSampler("Highlight", layers[3]);
        return shader;
    }

    static ShaderInstance cloudLayer(RenderTarget clouds, RenderTarget foreground) {
        ShaderInstance shader = cloudShader;
        shader.setSampler("CloudsSampler", clouds.getColorTextureId());
        shader.setSampler("ForegroundSampler", foreground.getColorTextureId());
        return shader;
    }

    static int sample(BeamSkin skin, Vec3 p, double first) {
        Vec3 delta = p.subtract(skin.start());
        Vec3 direction = skin.direction();
        double along = delta.dot(direction);
        double width = skin.profile().widthAt(along);
        Vec3 across = skin.across();
        int u = channel(delta.dot(across) / width);
        int v = channel(delta.dot(direction.cross(across)) / width);
        int station = positiveHalf(Math.max(0, along - first), 5);
        byte tip = skin.tip();
        if (tip > 0) {
            double remaining = tip - skin.travel() - along;
            station = remaining <= 1 ? 768 + (int) Math.round(Math.max(0, remaining) * 128) : 896 + positiveHalf(remaining, 6) - 240;
        }

        return u | v << 5 | station << 10 | positiveHalf(width, 3) << 20;
    }

    static int endFace(int sample) {
        return sample | 1047552;
    }

    static void write(VertexConsumer vertex, int packed, short brightness, BeamShell shell) {
        vertex.setColor(packed & 255, packed >>> 8 & 255, packed >>> 16 & 255, packed >>> 24).setUv2(brightness, shell.ordinal());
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
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_coverage"), DefaultVertexFormat.POSITION_COLOR_LIGHTMAP), loaded -> coverageShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_composite"), DefaultVertexFormat.BLIT_SCREEN), loaded -> compositeShader = loaded);
        event.registerShader(new ShaderInstance(resources, CCBAPI.asResource("beam_mote"), DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> moteShader = loaded);
    }

    private static int channel(double offset) {
        return Math.clamp(Math.round((offset + 0.5) * 31), 0, 31);
    }

    private static int positiveHalf(double value, int shift) {
        int half = Short.toUnsignedInt(Float.floatToFloat16((float) value));
        return Math.min(0x7BFF, half + (1 << shift - 1)) >>> shift;
    }
}
