package net.ty.createcraftedbeginning.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.createmod.ponder.enums.PonderSpecialTextures;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderStateShard.DepthTestStateShard;
import net.minecraft.client.renderer.RenderStateShard.TextureStateShard;
import net.minecraft.client.renderer.RenderStateShard.WriteMaskStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Contract;
import org.lwjgl.opengl.GL11;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public class CCBRenderTypes {
    private static final DepthTestStateShard THROUGH_WALLS = new DepthTestStateShard("always", GL11.GL_ALWAYS) {
        @Override
        public void setupRenderState() {
            RenderSystem.depthFunc(GL11.GL_ALWAYS);
        }

        @Override
        public void clearRenderState() {
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        }
    };

    public static final RenderType SOLID_NO_DEPTH_TEST = createOutline("outline_solid_no_depth_test", RenderStateShard.NO_DEPTH_TEST, RenderStateShard.COLOR_DEPTH_WRITE);
    public static final RenderType ORE_VISION = createOutline("ccb_ore_vision", THROUGH_WALLS, RenderStateShard.COLOR_WRITE);

    @Contract("_, _, _ -> new")
    private static RenderType createOutline(String name, DepthTestStateShard depth, WriteMaskStateShard mask) {
        CompositeState compositeState = CompositeState.builder().setShaderState(RenderStateShard.RENDERTYPE_ENTITY_SOLID_SHADER).setTextureState(new TextureStateShard(PonderSpecialTextures.BLANK.getLocation(), false, false)).setCullState(RenderStateShard.NO_CULL).setLightmapState(RenderStateShard.LIGHTMAP).setOverlayState(RenderStateShard.OVERLAY).setDepthTestState(depth).setWriteMaskState(mask).createCompositeState(false);
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, Mode.QUADS, 256, false, false, compositeState);
    }
}
