package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades;

import net.createmod.catnip.data.Couple;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandler;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandlers;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.ChestplateRocket;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeIcon;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradePowerMode;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers.AffordableFuel;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum ElytraUpgrade implements AirtightUpgrade {
    INSTANCE;

    private static final ResourceLocation ID = CCBAPI.asResource("elytra");
    private static final Couple<Integer> OFFSET = Couple.create(36, 31);
    private static final int BOOST_COOLDOWN_TICKS = 40;

    public static boolean shouldInterceptBoostInput(Player player) {
        if (!player.isFallFlying() || !player.getMainHandItem().isEmpty()) {
            return false;
        }

        ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
        return chestplate.is(CCBItems.AIRTIGHT_CHESTPLATE) && INSTANCE.isEnabled(chestplate);
    }

    public static boolean canRequestBoost(Player player) {
        if (!shouldInterceptBoostInput(player)) {
            return false;
        }

        ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
        return !player.getCooldowns().isOnCooldown(chestplate.getItem());
    }

    public static boolean canAffordBoost(Player player) {
        return findBoostFuel(player).isPresent();
    }

    public static boolean tryLaunchRocket(Player player) {
        if (player.level().isClientSide || !canRequestBoost(player)) {
            return false;
        }

        Optional<AffordableFuel> boostFuel = findBoostFuel(player);
        if (boostFuel.isEmpty()) {
            GasStack first = CanisterContainerSuppliers.getFirstEquipmentFuel(player);
            if (!first.isEmpty() && AirtightArmorsHandlers.resolveForEquipment(first.getGasType()).getElytraRocketDuration() == 0) {
                GasStack boostable = CanisterContainerSuppliers.findFirstGasContent(player, gas -> gas.isUsableInEquipment() && AirtightArmorsHandlers.resolveForEquipment(gas).getElytraRocketDuration() > 0);
                if (boostable.isEmpty()) {
                    GasInteractionFeedback.sendWarningFeedback(player, "gui.airtight_armors.elytra_boost_disabled");
                    return false;
                }

                first = boostable;
            }
            GasInteractionFeedback.sendInsufficientEquipmentFuelWarning(player, first);
            return false;
        }

        AffordableFuel fuel = boostFuel.get();
        AirtightArmorsHandler handler = AirtightArmorsHandlers.resolveForEquipment(fuel.gasType());
        int flightDuration = handler.getElytraRocketDuration();
        if (flightDuration < 1 || flightDuration > 255) {
            return false;
        }

        MutableBoolean spawnAttempted = new MutableBoolean();
        if (!CanisterContainerConsumers.executeWithFuel(player, fuel, () -> {
            spawnAttempted.setTrue();
            return ChestplateRocket.launch(player, flightDuration);
        })) {
            if (spawnAttempted.isFalse()) {
                GasInteractionFeedback.sendInsufficientGasWarning(player, fuel.gasContent());
            }
            return false;
        }

        player.getCooldowns().addCooldown(CCBItems.AIRTIGHT_CHESTPLATE.get(), BOOST_COOLDOWN_TICKS);
        return true;
    }

    private static Optional<AffordableFuel> findBoostFuel(Player player) {
        int baseGasCost = CCBConfig.server().equipment.airtightChestplate.gasPerElytraBoost.get();
        return CanisterContainerConsumers.findAffordableEquipmentFuel(player, context -> {
            AirtightArmorsHandler armorHandler = AirtightArmorsHandlers.resolveForEquipment(context.gasType());
            int duration = armorHandler.getElytraRocketDuration();
            if (duration < 1 || duration > 255) {
                return -1;
            }

            return baseGasCost * armorHandler.getConsumptionMultiplier(EquipmentSlot.CHEST);
        });
    }

    @Override
    public @Unmodifiable List<Component> getComponents(Player player, ItemStack item) {
        int gasCost = CCBConfig.server().equipment.airtightChestplate.gasPerElytraBoost.get();
        if (gasCost == 0) {
            return List.of(CCBLang.translateDirect("gui.gas_consumption.supply_require_only"));
        }

        return List.of(CCBLang.translateDirect("gui.gas_consumption_per_boost", gasCost));
    }

    @Override
    public boolean canApply(Player player) {
        return isActive(player, player.getItemBySlot(EquipmentSlot.CHEST));
    }

    @Override
    public boolean meetsConditions(Player player, ItemStack item) {
        return player.isFallFlying();
    }

    @Override
    public boolean isRightIndicator() {
        return false;
    }

    @Override
    public AirtightUpgradeIcon getIcon() {
        return AirtightUpgradeIcon.ELYTRA;
    }

    @Override
    public Component getDescription() {
        return CCBLang.translateDirect("gui.airtight_chestplate.elytra_upgrade.description");
    }

    @Override
    public Component getTitle() {
        return CCBLang.translateDirect("gui.airtight_chestplate.elytra_upgrade");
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
        return Items.ELYTRA;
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
        return item.is(CCBItems.AIRTIGHT_CHESTPLATE) && AirtightUpgrade.super.isActive(player, item);
    }

    public boolean canFly(Player player, ItemStack item) {
        return item.is(CCBItems.AIRTIGHT_CHESTPLATE) && isEnabled(item) && !CanisterContainerSuppliers.getFirstEquipmentFuel(player).isEmpty();
    }
}
