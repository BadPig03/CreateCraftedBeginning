package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtighthelmet.upgrades;

import net.createmod.catnip.data.Couple;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeIcon;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradePowerMode;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.GlobalAirtightUpgradesConsumptionManager;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.TickingAirtightUpgrade;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers.AffordableFuel;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
enum AutoFeedingUpgrade implements TickingAirtightUpgrade {
    INSTANCE;

    private static final ResourceLocation ID = CCBAPI.asResource("auto_feeding");
    private static final Couple<Integer> OFFSET = Couple.create(132, 55);

    private static final int FEEDING_INTERVAL = 20;

    @Override
    public @Unmodifiable List<Component> getComponents(Player player, ItemStack item) {
        int gasCost = CCBConfig.server().equipment.airtightHelmet.gasPerFeeding.get();
        if (gasCost == 0) {
            return List.of(CCBLang.translateDirect("gui.gas_consumption.supply_require_only"));
        }

        return List.of(CCBLang.translateDirect("gui.gas_consumption_per_feeding", gasCost));
    }

    @Override
    public boolean canApply(Player player) {
        return isActive(player, player.getItemBySlot(EquipmentSlot.HEAD));
    }

    @Override
    public boolean meetsConditions(Player player, ItemStack item) {
        return player.isAlive() && !player.isSpectator() && player.getFoodData().needsFood() && !player.hasEffect(MobEffects.SATURATION);
    }

    @Override
    public boolean isRightIndicator() {
        return true;
    }

    @Override
    public AirtightUpgradeIcon getIcon() {
        return AirtightUpgradeIcon.AUTO_FEEDING;
    }

    @Override
    public Component getDescription() {
        return CCBLang.translateDirect("gui.airtight_helmet.auto_feeding_upgrade.description");
    }

    @Override
    public Component getTitle() {
        return CCBLang.translateDirect("gui.airtight_helmet.auto_feeding_upgrade");
    }

    @Override
    public Couple<Integer> getOffset() {
        return OFFSET.copy();
    }

    @Override
    public AirtightUpgradePowerMode getPowerMode() {
        return AirtightUpgradePowerMode.ON_DEMAND;
    }

    @Override
    public Item getDefaultUpgradeItem() {
        return CCBItems.CHOCOLATE_ICE_CREAM.get();
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public void applyEffect(Player player) {
        int gasCost = CCBConfig.server().equipment.airtightHelmet.gasPerFeeding.get();
        Optional<AffordableFuel> fuel = GlobalAirtightUpgradesConsumptionManager.findAffordableFuel(player, this, EquipmentSlot.HEAD, gasCost, handler -> true);
        if (fuel.isEmpty()) {
            return;
        }

        CanisterContainerConsumers.executeWithFuel(player, fuel.get(), () -> player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 1, 0, false, false)));
    }

    @Override
    public boolean isActive(Player player, ItemStack item) {
        return item.is(CCBItems.AIRTIGHT_HELMET) && TickingAirtightUpgrade.super.isActive(player, item);
    }

    @Override
    public boolean shouldApplyEffect(Player player, ItemStack item) {
        return Mth.isMultipleOf(player.tickCount, FEEDING_INTERVAL);
    }

    @Override
    public void tick(Player player, ItemStack item) {
        if (!shouldApplyEffect(player, item) || !isActive(player, item)) {
            return;
        }

        applyEffect(player);
    }
}
