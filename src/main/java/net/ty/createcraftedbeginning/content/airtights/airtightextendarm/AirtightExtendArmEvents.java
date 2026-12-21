package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.canister.event.GasTypeChangedEvent;
import net.ty.createcraftedbeginning.content.airtights.airtightextendarm.AirtightArmPower.PowerUseResult;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillMining;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class AirtightExtendArmEvents {
    private static final int ADVANCEMENT_CHECK_INTERVAL = 20;

    private AirtightExtendArmEvents() {}

    @SubscribeEvent
    private static void onPlayerTick(Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }

        AirtightArmInteractions.tick(player);
        AirtightArmPower.tick(player);
        if (!Mth.isMultipleOf(player.tickCount, ADVANCEMENT_CHECK_INTERVAL) || !player.getMainHandItem().is(CCBItems.AIRTIGHT_EXTEND_ARM) || !player.getOffhandItem().is(CCBItems.AIRTIGHT_EXTEND_ARM)) {
            return;
        }

        CCBAdvancements.THREE_WAY_HANDSHAKE.awardTo(player);
    }

    @SubscribeEvent
    private static void onLogout(PlayerLoggedOutEvent event) {
        AirtightArmInteractions.finish(event.getEntity());
    }

    @SubscribeEvent
    private static void onDimensionChange(PlayerChangedDimensionEvent event) {
        AirtightArmInteractions.finish(event.getEntity());
    }

    @SubscribeEvent
    private static void onGasTypeChanged(GasTypeChangedEvent event) {
        Player player = event.getPlayer();
        if (player.level().isClientSide || !AirtightArmPower.isHoldingArms(player)) {
            return;
        }

        AirtightArmPower.refreshArmModifiers(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onBreakBlocks(BreakEvent event) {
        Player player = event.getPlayer();
        BlockPos pos = event.getPos();
        if (player.level().isClientSide || AirtightHandheldDrillMining.isAdditionalBlockBreak(player, pos)) {
            return;
        }

        AirtightArmInteractions.finish(player);
        PowerUseResult result = AirtightArmPower.tryUseBlockPower(player, pos);
        if (result.allowed()) {
            return;
        }

        event.setCanceled(true);
        warn(player, result);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onRightClickBlock(RightClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || event.getUseBlock() == TriState.FALSE && event.getUseItem() == TriState.FALSE) {
            return;
        }

        if (AirtightArmInteractions.allowBlock(player, event.getHand(), event.getPos(), false)) {
            return;
        }

        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onRightClickItem(RightClickItem event) {
        Player player = event.getEntity();
        Level level = player.level();
        ItemStack stack = event.getItemStack();
        if (level.isClientSide || !stack.is(Items.BUCKET) || !AirtightArmPower.isHoldingArms(player)) {
            return;
        }

        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, Fluid.SOURCE_ONLY);
        BlockPos pos = hit.getBlockPos();
        Direction face = hit.getDirection();
        if (hit.getType() != Type.BLOCK || !(level.getBlockState(pos).getBlock() instanceof BucketPickup) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos.relative(face), face, stack)) {
            return;
        }

        if (AirtightArmInteractions.allowBlock(player, event.getHand(), pos, true)) {
            return;
        }

        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            return;
        }

        AirtightArmInteractions.finish(player);
        PowerUseResult result = AirtightArmPower.tryUseAttackPower(player, event.getTarget());
        if (result.allowed()) {
            return;
        }

        event.setCanceled(true);
        warn(player, result);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onEntityInteractSpecific(EntityInteractSpecific event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || AirtightArmInteractions.allowEntity(player, event.getHand(), event.getTarget(), true)) {
            return;
        }

        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onEntityInteract(EntityInteract event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || AirtightArmInteractions.allowEntity(player, event.getHand(), event.getTarget(), false)) {
            return;
        }

        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    private static void warn(Player player, PowerUseResult result) {
        if (!result.shouldWarn()) {
            return;
        }

        GasInteractionFeedback.sendInsufficientEquipmentFuelWarning(player, result.attemptedGas());
    }
}
