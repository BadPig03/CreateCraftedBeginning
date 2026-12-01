package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.AirtightChestplateUpgradeRegistry;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.CreativeFlightUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.ElytraUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.InvisibilityUpgrade;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBAttachmentTypes;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public class AirtightChestplateEvents {
    private static final int ADVANCEMENT_CHECK_INTERVAL = 20;

    private AirtightChestplateEvents() {
    }

    @SubscribeEvent
    public static void onPlayerVisibility(LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof Player player) || !InvisibilityUpgrade.INSTANCE.canApply(player)) {
            return;
        }

        event.modifyVisibility(0);
    }

    @SubscribeEvent
    public static void onPlayerIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !event.getSource().is(DamageTypes.FLY_INTO_WALL)) {
            return;
        }

        ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!ElytraUpgrade.INSTANCE.canFly(player, chestplate)) {
            return;
        }

        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        Player player = event.getEntity();
        Level level = player.level();
        if (level.isClientSide) {
            return;
        }

        ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean wearing = chestplate.is(CCBItems.AIRTIGHT_CHESTPLATE);
        if (wearing) {
            AirtightChestplateUpgradeRegistry.tick(player, chestplate);
        }
        boolean exhaust = wearing && !player.isCreative() && !player.isSpectator() && player.getAbilities().flying && CreativeFlightUpgrade.INSTANCE.isActive(player, chestplate) && player.hasEffect(CCBMobEffects.JETPACK_FLIGHT);
        if (exhaust && !player.hasData(CCBAttachmentTypes.CHESTPLATE_EXHAUST)) {
            player.setData(CCBAttachmentTypes.CHESTPLATE_EXHAUST, true);
        }
        else if (!exhaust && player.hasData(CCBAttachmentTypes.CHESTPLATE_EXHAUST)) {
            player.removeData(CCBAttachmentTypes.CHESTPLATE_EXHAUST);
        }

        if (!wearing || level.getGameTime() % ADVANCEMENT_CHECK_INTERVAL != 0 || player.getY() < level.getMaxBuildHeight() || player.onGround() || !player.isFallFlying() && !player.getAbilities().flying) {
            return;
        }

        CCBAdvancements.SKY_IS_NOT_THE_LIMIT.awardTo(player);
    }
}
