package net.ty.createcraftedbeginning.client.gui;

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
public enum CCBGUITextures implements ScreenElement, TextureSheetSegment {
    CHUNK_STABILIZER("chunk_stabilizer", 0, 0, 234, 220),
    CHUNK_STABILIZER_STRIP("chunk_stabilizer", 4, 246, 3, 1),
    CHUNK_STABILIZER_NODE("chunk_stabilizer", 0, 231, 11, 21),
    CHUNK_STABILIZER_EMPTY_STRIP("chunk_stabilizer", 16, 231, 11, 21),
    CHUNK_STABILIZER_EDIT_NAME("chunk_stabilizer", 32, 231, 13, 13),
    CHUNK_STABILIZER_ENTRY_BEAM_SLOT("chunk_stabilizer_map", 104, 167, 46, 36),
    CHUNK_STABILIZER_ENTRY("chunk_stabilizer_map", 0, 167, 182, 36),
    CHUNK_STABILIZER_DETAILS("chunk_stabilizer_map", 0, 0, 204, 146),
    CHUNK_STABILIZER_COLOR("chunk_stabilizer_color", 0, 0, 166, 84),
    ARMORS("armors", 0, 0, 190, 138),
    HANDHELD_DRILL("handheld_drill", 0, 0, 249, 138) {
        @Override
        @OnlyIn(Dist.CLIENT)
        public void render(GuiGraphics graphics, int x, int y) {
            graphics.blit(location, x, y, 0, 0, 110, 138);
            for (int column = 110; column < 238; column += 32) {
                graphics.blit(location, x + column, y, 110, 0, 32, 138);
                graphics.blit(location, x + column, y + 70, 110, 40, 32, 28);
            }
            graphics.blit(location, x + 238, y, 204, 0, 11, 138);
            graphics.blit(location, x + 210, y + 108, 176, 108, 39, 30);
            graphics.blit(location, x + 124, y + 44, 144, 24, 28, 34);
            graphics.blit(location, x + 166, y + 34, 119, 70, 58, 28);
            graphics.blit(location, x + 166, y + 66, 119, 70, 58, 28);
        }
    },
    GAS_CANISTER_PACK("gas_canister_pack", 0, 0, 196, 144),
    GAS_CANISTER_PACK_CANISTER("gas_canister_pack", 0, 144, 16, 38),
    GAS_CANISTER_PACK_CREATIVE_CANISTER("gas_canister_pack", 16, 144, 16, 38),
    GAS_FILTER("gas_filter", 0, 0, 214, 104),

    GAS_FACTORY_GAUGE_RECIPE("gas_factory_gauge", 0, 0, 200, 160),
    GAS_FACTORY_GAUGE_RESTOCK("gas_factory_gauge_restocker", 0, 0, 200, 125),
    GAS_FACTORY_GAUGE_SET_GAS("gas_factory_gauge_set_gas", 0, 0, 184, 88),

    INDICATOR_RIGHT("widgets", 0, 0, 6, 18),
    INDICATOR_WHITE_RIGHT("widgets", 6, 0, 6, 18),
    INDICATOR_GREEN_RIGHT("widgets", 12, 0, 6, 18),
    INDICATOR_YELLOW_RIGHT("widgets", 18, 0, 6, 18),
    INDICATOR_RED_RIGHT("widgets", 24, 0, 6, 18),
    INDICATOR_LEFT("widgets", 0, 18, 6, 18),
    INDICATOR_WHITE_LEFT("widgets", 6, 18, 6, 18),
    INDICATOR_GREEN_LEFT("widgets", 12, 18, 6, 18),
    INDICATOR_YELLOW_LEFT("widgets", 18, 18, 6, 18),
    INDICATOR_RED_LEFT("widgets", 24, 18, 6, 18);

    public final ResourceLocation location;
    private final int width;
    private final int height;
    private final int startX;
    private final int startY;

    CCBGUITextures(String texturePath, int startX, int startY, int width, int height) {
        location = CCBAPI.asResource("textures/gui/" + texturePath + ".png");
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
