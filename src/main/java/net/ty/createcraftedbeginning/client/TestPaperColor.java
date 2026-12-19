package net.ty.createcraftedbeginning.client;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.FastColor.ABGR32;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.textures.FluidSpriteCache;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.content.fluids.testpaper.FluidSamples;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TestPaperColor {
    private static final int PAPER_HIGHLIGHT = 0xFFF7E47A;

    private TestPaperColor() {
    }

    static int get(ItemStack stack, int tintIndex) {
        if (tintIndex != 1) {
            return -1;
        }

        FluidStack fluid = FluidSamples.copySample(stack);
        if (fluid.isEmpty()) {
            return -1;
        }

        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(fluid.getFluid());
        if (extensions == IClientFluidTypeExtensions.DEFAULT) {
            return -1;
        }

        int tint = ARGB32.opaque(extensions.getTintColor(fluid));
        if (tint == -1) {
            TextureAtlasSprite sprite = FluidSpriteCache.getSprite(extensions.getStillTexture(fluid));
            SpriteContents contents = sprite.contents();
            int x = contents.width() / 4;
            int y = contents.height() / 4;
            int top = ARGB32.average(sprite.getPixelRGBA(0, x, y), sprite.getPixelRGBA(0, 3 * x, y));
            int bottom = ARGB32.average(sprite.getPixelRGBA(0, x, 3 * y), sprite.getPixelRGBA(0, 3 * x, 3 * y));
            int color = ARGB32.average(top, bottom);
            tint = ARGB32.color(ABGR32.red(color), ABGR32.green(color), ABGR32.blue(color));
        }

        float red = (float) ARGB32.red(tint) / ARGB32.red(PAPER_HIGHLIGHT);
        float green = (float) ARGB32.green(tint) / ARGB32.green(PAPER_HIGHLIGHT);
        float blue = (float) ARGB32.blue(tint) / ARGB32.blue(PAPER_HIGHLIGHT);
        float scale = 255.0f / Math.max(1.0f, Math.max(red, Math.max(green, blue)));
        return ARGB32.color(Math.round(red * scale), Math.round(green * scale), Math.round(blue * scale));
    }
}
