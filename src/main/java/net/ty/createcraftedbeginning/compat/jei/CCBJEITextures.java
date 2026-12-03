package net.ty.createcraftedbeginning.compat.jei;

import net.createmod.catnip.gui.TextureSheetSegment;
import net.createmod.catnip.gui.UIRenderHelper;
import net.createmod.catnip.gui.element.ScreenElement;
import net.createmod.catnip.theme.Color;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum CCBJEITextures implements ScreenElement, TextureSheetSegment {
    JEI_CONDENSATION(33, 40, 13, 17),
    JEI_CONDENSATION_ARROW(48, 40, 18, 15),
    JEI_COOLING(72, 40, 16, 16),
    JEI_COOLING_BACKGROUND(90, 40, 16, 16),
    JEI_FRACTIONATION(0, 40, 10, 13),
    JEI_FRACTIONATION_ARROW(12, 40, 17, 15),
    JEI_HEAT_BAR(0, 0, 169, 19),
    JEI_NO_HEAT_BAR(0, 20, 169, 19),
    JEI_PRESS_HEAD_TOOL(150, 40, 19, 19),
    JEI_WIND_CHARGING(110, 40, 16, 16),
    JEI_WIND_CHARGING_BACKGROUND(128, 40, 16, 16);

    public final ResourceLocation location;
    private final int width;
    private final int height;
    private final int startX;
    private final int startY;

    CCBJEITextures(int startX, int startY, int width, int height) {
        location = CCBAPI.asResource("textures/gui/jei/widgets.png");
        this.width = width;
        this.height = height;
        this.startX = startX;
        this.startY = startY;
    }

    @Override
    public ResourceLocation getLocation() {
        return location;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void render(GuiGraphics graphics, int x, int y) {
        graphics.blit(location, x, y, startX, startY, width, height);
    }

    @Override
    public int getStartX() {
        return startX;
    }

    @Override
    public int getStartY() {
        return startY;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @OnlyIn(Dist.CLIENT)
    public void render(GuiGraphics graphics, int x, int y, Color color) {
        bind();
        UIRenderHelper.drawColoredTexture(graphics, color, x, y, startX, startY, width, height);
    }
}
