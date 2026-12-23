package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.ExperienceConversionUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.HarvestOptimizationUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.LiquidReplacementUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.MagnetUpgrade;
import net.ty.createcraftedbeginning.gas.interaction.GasInteractionFeedback;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class AirtightHandheldDrillEvents {
    private static final float HARDNESS_PER_EXPERIENCE_POINT = 10;

    private AirtightHandheldDrillEvents() {
    }

    @SubscribeEvent
    private static void onLiquidBreak(BreakEvent event) {
        Player player = event.getPlayer();
        ItemStack drill = player.getMainHandItem();
        if (!(event.getState().getBlock() instanceof LiquidBlock) || !drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
            return;
        }

        if (!LiquidReplacementUpgrade.INSTANCE.canApply(drill)) {
            event.setCanceled(true);
            return;
        }

        if (AirtightHandheldDrillMining.isAdditionalBlockBreak(player, event.getPos())) {
            return;
        }

        float breakSpeed = AirtightHandheldDrillMining.calculateFinalBreakSpeed(1, player, drill, event.getPos());
        if (!(breakSpeed < 0)) {
            return;
        }

        event.setCanceled(true);
    }

    @SubscribeEvent
    private static void onLeftClickBlock(LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack drill = player.getMainHandItem();
        if (!drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
            return;
        }

        if (event.getAction() != Action.START) {
            return;
        }

        Level level = player.level();
        BlockPos blockPos = event.getPos();
        if (level.isLoaded(blockPos) && level.isEmptyBlock(blockPos)) {
            return;
        }

        float drillBreakSpeed = AirtightHandheldDrillMining.calculateFinalBreakSpeed(1, player, drill, blockPos);
        if (drillBreakSpeed >= 0) {
            return;
        }

        if (drillBreakSpeed == AirtightHandheldDrillMining.INSUFFICIENT_GAS) {
            AirtightHandheldDrillFuel.displayInsufficientGasWarning(player);
            return;
        }

        if (drillBreakSpeed != AirtightHandheldDrillMining.INVALID_MINING_TARGET) {
            return;
        }

        GasInteractionFeedback.sendWarningFeedback(player, "gui.warnings.invalid_mining_target");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    private static void onDrillMiningEnchantmentDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player)) {
            return;
        }

        ItemStack drill = event.getTool();
        if (!drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL) || !HarvestOptimizationUpgrade.INSTANCE.isInstalled(drill) || ExperienceConversionUpgrade.INSTANCE.canApply(drill)) {
            return;
        }

        ServerLevel level = event.getLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS) || level.restoringBlockSnapshots) {
            return;
        }

        BlockPos blockPos = event.getPos();
        BlockState blockState = event.getState();
        ItemStack usedTool = AirtightHandheldDrillMining.createDrillUsedTool(drill, level);
        event.getDrops().clear();
        for (ItemStack dropStack : Block.getDrops(blockState, level, blockPos, event.getBlockEntity(), player, usedTool)) {
            if (dropStack.isEmpty()) {
                continue;
            }

            event.getDrops().add(new ItemEntity(level, blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5, dropStack));
        }

        int experience = EnchantmentHelper.processBlockExperience(level, usedTool, blockState.getExpDrop(level, blockPos, event.getBlockEntity(), player, usedTool));
        event.setDroppedExperience(experience);
    }

    @SubscribeEvent
    private static void onDrillLiquidReplacement(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player) || !LiquidReplacementUpgrade.INSTANCE.canApply(event.getTool())) {
            return;
        }

        AirtightHandheldDrillMining.clearRemainingLiquid(event.getLevel(), event.getPos(), event.getState());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onDrillBlockDropUpgrades(BlockDropsEvent event) {
        ItemStack drill = event.getTool();
        if (!drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL) || event.getState().getBlock() instanceof LiquidBlock) {
            return;
        }

        ServerLevel level = event.getLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS) || level.restoringBlockSnapshots) {
            return;
        }

        if (ExperienceConversionUpgrade.INSTANCE.canApply(drill)) {
            BlockState blockState = event.getState();
            if (new ItemStack(blockState.getBlock().asItem()).canFitInsideContainerItems()) {
                event.getDrops().clear();
                event.setDroppedExperience(Mth.ceil(blockState.getDestroySpeed(event.getLevel(), event.getPos()) / HARDNESS_PER_EXPERIENCE_POINT));
            }
        }

        if (!MagnetUpgrade.INSTANCE.canApply(drill) || !(event.getBreaker() instanceof Player player)) {
            AirtightHandheldDrillHarvest.observeDrops(event, false);
            return;
        }

        AirtightHandheldDrillHarvest.observeDrops(event, true);
        for (ItemEntity dropEntity : event.getDrops()) {
            ItemStack dropStack = dropEntity.getItem();
            if (dropStack.isEmpty()) {
                continue;
            }

            ItemHandlerHelper.giveItemToPlayer(player, dropStack);
        }
        event.getDrops().clear();

        int experience = event.getDroppedExperience();
        if (experience <= 0) {
            return;
        }

        player.giveExperiencePoints(experience);
        event.setDroppedExperience(0);
    }

    @SubscribeEvent
    private static void onBreakSpeed(BreakSpeed event) {
        Player player = event.getEntity();
        ItemStack drill = player.getMainHandItem();
        if (!drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
            return;
        }

        BlockPos blockPos = event.getPosition().orElse(null);
        if (blockPos == null) {
            return;
        }

        float currentBreakSpeed = event.getNewSpeed();
        float drillBreakSpeed = Math.max(0, AirtightHandheldDrillMining.calculateFinalBreakSpeed(currentBreakSpeed, player, drill, blockPos));
        if (currentBreakSpeed == drillBreakSpeed) {
            return;
        }

        event.setNewSpeed(drillBreakSpeed);
    }
}
