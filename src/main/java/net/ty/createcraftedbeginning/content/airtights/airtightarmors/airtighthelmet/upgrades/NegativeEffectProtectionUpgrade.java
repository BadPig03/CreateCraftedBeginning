package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtighthelmet.upgrades;

import net.createmod.catnip.data.Couple;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandler;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandlers;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeIcon;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradePowerMode;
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
public enum NegativeEffectProtectionUpgrade implements AirtightUpgrade {
    INSTANCE;

    private static final float BASE_GAS_MULTIPLIER = 0.5F;
    private static final long MAX_CONSECUTIVE_FLOAT_INTEGER = 16777216;

    private static final ResourceLocation ID = CCBAPI.asResource("negative_effect_protection");
    private static final Couple<Integer> OFFSET = Couple.create(36, 31);

    @Override
    public @Unmodifiable List<Component> getComponents(Player player, ItemStack item) {
        if (getGasConsumptionMultiplier(player) == 0) {
            return List.of(CCBLang.translateDirect("gui.gas_consumption.supply_require_only"));
        }

        return List.of(CCBLang.translateDirect("gui.airtight_helmet.negative_effect_protection_upgrade.gas_cost"));
    }

    @Override
    public boolean canApply(Player player) {
        return isActive(player, player.getItemBySlot(EquipmentSlot.HEAD));
    }

    @Override
    public boolean meetsConditions(Player player, ItemStack item) {
        return true;
    }

    @Override
    public boolean isRightIndicator() {
        return false;
    }

    @Override
    public AirtightUpgradeIcon getIcon() {
        return AirtightUpgradeIcon.NEGATIVE_EFFECT_PROTECTION;
    }

    @Override
    public Component getDescription() {
        return CCBLang.translateDirect("gui.airtight_helmet.negative_effect_protection_upgrade.description");
    }

    @Override
    public Component getTitle() {
        return CCBLang.translateDirect("gui.airtight_helmet.negative_effect_protection_upgrade");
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
        return Items.MILK_BUCKET;
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public void applyEffect(Player player) {
    }

    @Override
    public float getGasConsumptionMultiplier(Player player) {
        return BASE_GAS_MULTIPLIER * CCBConfig.server().equipment.airtightHelmet.negativeEffectProtectionGasMultiplier.getF();
    }

    @Override
    public boolean isActive(Player player, ItemStack item) {
        return item.is(CCBItems.AIRTIGHT_HELMET) && AirtightUpgrade.super.isActive(player, item);
    }

    public boolean tryBlockEffect(Player player, MobEffectInstance incomingEffect) {
        if (!canApply(player)) {
            return false;
        }

        boolean infinite = incomingEffect.isInfiniteDuration();
        long durationCost = infinite ? 0 : (incomingEffect.getAmplifier() + 1L) * incomingEffect.getDuration();
        if (durationCost < 0) {
            return false;
        }

        float costMultiplier = getGasConsumptionMultiplier(player);
        Optional<AffordableFuel> fuel = CanisterContainerConsumers.findAffordableEquipmentFuel(player, context -> {
            AirtightArmorsHandler handler = AirtightArmorsHandlers.resolveForEquipment(context.gasType());
            float headMultiplier = handler.getConsumptionMultiplier(EquipmentSlot.HEAD);
            if (!handler.canCureEffect(incomingEffect) || infinite && costMultiplier != 0 && headMultiplier != 0) {
                return -1;
            }

            if (durationCost <= MAX_CONSECUTIVE_FLOAT_INTEGER) {
                return (float) durationCost * headMultiplier * costMultiplier;
            }

            return (double) durationCost * headMultiplier * costMultiplier;
        });

        return fuel.map(availableFuel -> player.level().isClientSide || CanisterContainerConsumers.interactContainer(player, availableFuel, () -> true, false)).orElse(false);
    }
}
