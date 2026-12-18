package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades;

import net.createmod.catnip.data.Couple;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillSettings;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeIcon;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradePowerMode;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum OreVisionUpgrade implements AirtightUpgrade {
    INSTANCE;

    public static final int RADIUS = 24;

    private static final ResourceLocation ID = CCBAPI.asResource("ore_vision");
    private static final Couple<Integer> OFFSET = Couple.create(206, 74);

    @Override
    public List<Component> getComponents(Player player, ItemStack item) {
        return List.of(CCBLang.translateDirect("gui.gas_consumption.supply_require_only"));
    }

    @Override
    public boolean canApply(Player player) {
        return isActive(player, player.getMainHandItem());
    }

    @Override
    public boolean meetsConditions(Player player, ItemStack item) {
        return !player.isSpectator() && player.getMainHandItem() == item && !AirtightHandheldDrillSettings.getFilterSample(item).isEmpty();
    }

    @Override
    public boolean isRightIndicator() {
        return false;
    }

    @Override
    public AirtightUpgradeIcon getIcon() {
        return AirtightUpgradeIcon.ORE_VISION;
    }

    @Override
    public Component getDescription() {
        return CCBLang.translateDirect("gui.airtight_handheld_drill.ore_vision.description", RADIUS);
    }

    @Override
    public Component getTitle() {
        return CCBLang.translateDirect("gui.airtight_handheld_drill.ore_vision");
    }

    @Override
    public Couple<Integer> getOffset() {
        return OFFSET.copy();
    }

    @Override
    public AirtightUpgradePowerMode getPowerMode() {
        return AirtightUpgradePowerMode.SUPPLY_REQUIRED;
    }

    @Override
    public Item getDefaultUpgradeItem() {
        return CCBBlocks.AMETHYST_CONVEX_LENS_BLOCK.asItem();
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public void applyEffect(Player player) {
    }

    @Override
    public boolean isActive(Player player, ItemStack item) {
        return item.is(CCBItems.AIRTIGHT_HANDHELD_DRILL) && AirtightUpgrade.super.isActive(player, item);
    }
}
