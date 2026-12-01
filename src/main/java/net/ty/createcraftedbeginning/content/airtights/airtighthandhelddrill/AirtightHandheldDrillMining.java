package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.createmod.catnip.math.VecHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.ExperienceConversionUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.HandheldDrillContainerProtectionButton;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.HarvestOptimizationUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.LiquidReplacementUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.MagnetUpgrade;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerConsumers.AffordableFuel;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AirtightHandheldDrillMining {
    private static final int MAX_ADDITIONAL_BREAK_PARTICLE_BLOCKS = 64;
    private static final ThreadLocal<MiningStep> ADDITIONAL_BLOCK_BREAK = new ThreadLocal<>();

    private AirtightHandheldDrillMining() {
    }

    public static boolean mineBlock(ItemStack drill, ServerLevel level, BlockState baseState, BlockPos basePos, ServerPlayer player, BiPredicate<BlockState, Boolean> removal) {
        if (!canMineNow(drill, level, player, basePos, baseState)) {
            return false;
        }

        AirtightHandheldDrillHarvest harvest = new AirtightHandheldDrillHarvest(drill, level, player, basePos, baseState, removal);
        MiningStep step = ADDITIONAL_BLOCK_BREAK.get();
        if (step != null && !step.matches(player, basePos)) {
            step = null;
        }
        if (step != null && (step.drill() != drill || step.level() != level || step.state() != baseState)) {
            return false;
        }

        MiningPlan plan = step == null ? prepareMining(drill, level, baseState, basePos, player) : null;
        boolean paid;
        if (step != null) {
            paid = step.consumption().execute(step.rawCost(), harvest::execute);
        }
        else if (plan != null) {
            double rawCost = AirtightHandheldDrillFuel.calculateRawGasConsumption(plan.baseConsumption(), plan.fuel().gasType());
            paid = plan.consumption().execute(rawCost, harvest::execute);
        }
        else {
            return false;
        }
        if (!paid || !harvest.wasRemoved()) {
            return false;
        }

        if (baseState.is(Blocks.REINFORCED_DEEPSLATE)) {
            CCBAdvancements.EVEN_HARDER_THAN_OBSIDIAN.awardTo(player);
        }
        if (plan != null && plan.areaMining()) {
            mineAreaBlocks(drill, level, basePos, player, plan);
        }
        harvest.finish();
        return true;
    }

    public static boolean isAdditionalBlockBreak(Player player, BlockPos pos) {
        MiningStep step = ADDITIONAL_BLOCK_BREAK.get();
        return step != null && step.matches(player, pos);
    }

    static boolean canMineNow(ItemStack drill, ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        if (!hasDrill(player, level, drill) || !level.isLoaded(pos) || !AirtightHandheldDrillMiningContext.mayMine(level, player, pos, player.gameMode.getGameModeForPlayer()) || level.getBlockState(pos) != state || state.isAir() || state.getDestroySpeed(level, pos) < 0) {
            return false;
        }

        if (state.getBlock() instanceof LiquidBlock && !LiquidReplacementUpgrade.INSTANCE.canApply(drill)) {
            return false;
        }

        return !AirtightHandheldDrillMiningContext.isProtected(level, pos, state, AirtightHandheldDrillMiningContext.getFilter(drill), null, HandheldDrillContainerProtectionButton.INSTANCE.canApply(drill));
    }

    static ItemStack createDrillUsedTool(ItemStack drill, ServerLevel level) {
        ItemStack usedTool = new ItemStack(Items.NETHERITE_PICKAXE);
        usedTool.set(DataComponents.ENCHANTMENTS, drill.getTagEnchantments());
        usedTool.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        if (!HarvestOptimizationUpgrade.INSTANCE.isInstalled(drill)) {
            return usedTool;
        }

        boolean silkTouch = HarvestOptimizationUpgrade.INSTANCE.canApply(drill);
        Holder<Enchantment> miningEnchantment = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(silkTouch ? Enchantments.SILK_TOUCH : Enchantments.FORTUNE);
        int enchantmentLevel = silkTouch ? 1 : HarvestOptimizationUpgrade.FORTUNE_LEVEL;
        EnchantmentHelper.updateEnchantments(usedTool, enchantments -> {
            enchantments.removeIf(enchantment -> enchantment.is(Enchantments.SILK_TOUCH) || enchantment.is(Enchantments.FORTUNE));
            enchantments.set(miningEnchantment, enchantmentLevel);
        });
        return usedTool;
    }

    static float calculateFinalBreakSpeed(float breakSpeed, Player player, ItemStack drill, BlockPos basePos) {
        Level level = player.level();
        AirtightHandheldDrillMiningContext context = AirtightHandheldDrillMiningContext.of(drill, basePos, level, player);
        if (!context.isValidBaseTarget()) {
            return -2;
        }

        if (AirtightHandheldDrillFuel.findAffordableDrillFuel(player, drill, context).isEmpty()) {
            return -1;
        }

        if (isInstantBreakable(basePos, level)) {
            return 1;
        }

        breakSpeed *= calculateMiningSizeMultiplier(context);
        breakSpeed *= calculateMiningHardnessMultiplier(context);
        if (!player.getOffhandItem().is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
            return breakSpeed;
        }

        return breakSpeed * 2;
    }

    static void clearRemainingLiquid(ServerLevel level, BlockPos pos, BlockState originalState) {
        if (originalState.getFluidState().isEmpty()) {
            return;
        }

        if (!(level.getBlockState(pos).getBlock() instanceof LiquidBlock)) {
            return;
        }

        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    private static boolean hasDrill(ServerPlayer player, ServerLevel level, ItemStack drill) {
        return player.level() == level && player.isAlive() && !player.isSpectator() && !player.isCreative() && player.getMainHandItem() == drill && drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL);
    }

    private static @Nullable MiningPlan prepareMining(ItemStack drill, ServerLevel level, BlockState baseState, BlockPos basePos, ServerPlayer player) {
        AirtightHandheldDrillMiningContext context = AirtightHandheldDrillMiningContext.of(drill, basePos, level, baseState, player);
        if (context.isEmpty() || !context.isValidBaseTarget()) {
            return null;
        }

        Map<BlockPos, BlockState> targets = new HashMap<>();
        for (BlockPos pos : context.destructionPos()) {
            if (!level.isLoaded(pos)) {
                continue;
            }

            targets.put(pos, level.getBlockState(pos));
        }

        Optional<AffordableFuel> affordableFuel = AirtightHandheldDrillFuel.findAffordableDrillFuel(player, drill, context);
        if (affordableFuel.isEmpty()) {
            AirtightHandheldDrillFuel.displayInsufficientGasWarning(player);
            return null;
        }

        AffordableFuel selectedFuel = affordableFuel.get();
        boolean areaMining = baseState.getDestroySpeed(level, basePos) != 0 || context.destructionPos().stream().allMatch(pos -> isInstantBreakable(pos, level));

        boolean silkTouch = HarvestOptimizationUpgrade.INSTANCE.canApply(drill);
        boolean magnet = MagnetUpgrade.INSTANCE.canApply(drill);
        boolean experienceConversion = ExperienceConversionUpgrade.INSTANCE.canApply(drill);
        boolean liquidReplacement = LiquidReplacementUpgrade.INSTANCE.canApply(drill);
        double baseConsumption = AirtightHandheldDrillFuel.calculateGasConsumptionForBlock(level, basePos, silkTouch, magnet, experienceConversion, liquidReplacement);
        return new MiningPlan(context, targets, selectedFuel, new AirtightHandheldDrillConsumption(player, selectedFuel), areaMining, baseConsumption, silkTouch, magnet, experienceConversion, liquidReplacement);
    }

    private static void mineAreaBlocks(ItemStack drill, ServerLevel level, BlockPos basePos, ServerPlayer player, MiningPlan plan) {
        AirtightHandheldDrillMiningContext context = plan.context();
        AffordableFuel selectedFuel = plan.fuel();
        boolean liquidReplacement = plan.liquidReplacement();
        int successfulBreakCount = 1;
        int additionalTargetCount = Math.max(0, context.destructionPos().size() - 1);
        int additionalTargetIndex = 0;
        for (BlockPos targetPos : context.destructionPos()) {
            if (targetPos.equals(basePos)) {
                continue;
            }

            if (!hasDrill(player, level, drill)) {
                break;
            }

            BlockState expected = plan.targets().get(targetPos);
            if (expected == null || !canMineNow(drill, level, player, targetPos, expected)) {
                continue;
            }

            boolean showBreakParticles = shouldSpawnAdditionalBreakParticles(additionalTargetIndex, additionalTargetCount);
            additionalTargetIndex++;
            double targetBlockConsumption = AirtightHandheldDrillFuel.calculateGasConsumptionForBlock(level, targetPos, plan.silkTouch(), plan.magnet(), plan.experienceConversion(), liquidReplacement);
            double rawCost = AirtightHandheldDrillFuel.calculateRawGasConsumption(targetBlockConsumption, selectedFuel.gasType());
            if (!destroyAdditionalBlock(level, targetPos, player, liquidReplacement, showBreakParticles, new MiningStep(player, level, drill, expected, targetPos.immutable(), plan.consumption(), rawCost))) {
                if (plan.consumption().hasFailed()) {
                    break;
                }

                continue;
            }

            successfulBreakCount++;
        }

        if (!plan.consumption().hasFailed() && hasDrill(player, level, drill)) {
            HandheldDrillAerogelProtection.apply(player, drill, context.totalPos());
        }

        if (successfulBreakCount < 64) {
            return;
        }

        CCBAdvancements.MINI_TUNNEL_BORER.awardTo(player);
    }

    private static boolean isInstantBreakable(BlockPos basePos, Level level) {
        return level.getBlockState(basePos).getDestroySpeed(level, basePos) == 0;
    }

    private static float calculateMiningHardnessMultiplier(AirtightHandheldDrillMiningContext context) {
        Set<BlockPos> breakSpeedPos = context.breakSpeedPos();
        if (breakSpeedPos.isEmpty()) {
            return 1;
        }

        float baseHardness = context.baseHardness();
        float totalHardness = context.totalBreakHardness();
        if (baseHardness <= 0 || totalHardness <= 0) {
            return 1;
        }

        return baseHardness / totalHardness * breakSpeedPos.size();
    }

    private static float calculateMiningSizeMultiplier(AirtightHandheldDrillMiningContext context) {
        int blockCount = context.breakSpeedPos().size();
        if (blockCount == 0) {
            return 1;
        }

        float logarithmicSize = (float) Math.log10(blockCount + 9);
        return Mth.clamp(1 / logarithmicSize, 0.01F, 1);
    }

    private static boolean destroyAdditionalBlockAsPlayer(ServerPlayer player, BlockPos pos, MiningStep step) {
        MiningStep previousStep = ADDITIONAL_BLOCK_BREAK.get();
        ADDITIONAL_BLOCK_BREAK.set(step);
        try {
            return player.gameMode.destroyBlock(pos);
        }
        finally {
            if (previousStep == null) {
                ADDITIONAL_BLOCK_BREAK.remove();
            }
            else {
                ADDITIONAL_BLOCK_BREAK.set(previousStep);
            }
        }
    }

    private static boolean destroyAdditionalBlock(ServerLevel level, BlockPos pos, ServerPlayer player, boolean liquidReplacement, boolean showBreakParticles, MiningStep step) {
        BlockState originalState = level.getBlockState(pos);
        if (originalState.getBlock() instanceof LiquidBlock) {
            if (!liquidReplacement) {
                return false;
            }

            boolean wasRemoved = destroyAdditionalBlockAsPlayer(player, pos, step);
            if (wasRemoved && showBreakParticles) {
                spawnBreakParticles(level, pos, originalState);
            }
            return wasRemoved;
        }

        if (!destroyAdditionalBlockAsPlayer(player, pos, step)) {
            return false;
        }

        if (liquidReplacement) {
            clearRemainingLiquid(level, pos, originalState);
        }

        if (showBreakParticles) {
            spawnBreakParticles(level, pos, originalState);
        }
        return true;
    }

    private static void spawnBreakParticles(ServerLevel level, BlockPos pos, BlockState state) {
        Vec3 blockCenter = VecHelper.getCenterOf(pos);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), blockCenter.x, blockCenter.y, blockCenter.z, 16, 0, 0, 0, 0);
    }

    private static boolean shouldSpawnAdditionalBreakParticles(int targetIndex, int targetCount) {
        if (targetCount <= MAX_ADDITIONAL_BREAK_PARTICLE_BLOCKS) {
            return true;
        }

        long previousParticleBucket = (long) targetIndex * MAX_ADDITIONAL_BREAK_PARTICLE_BLOCKS / targetCount;
        long currentParticleBucket = (long) (targetIndex + 1) * MAX_ADDITIONAL_BREAK_PARTICLE_BLOCKS / targetCount;
        return currentParticleBucket > previousParticleBucket;
    }

    private record MiningStep(ServerPlayer player, ServerLevel level, ItemStack drill, BlockState state, BlockPos pos, AirtightHandheldDrillConsumption consumption, double rawCost) {
        private boolean matches(Player miner, BlockPos target) {
            return player == miner && pos.equals(target);
        }
    }

    private record MiningPlan(AirtightHandheldDrillMiningContext context, Map<BlockPos, BlockState> targets, AffordableFuel fuel, AirtightHandheldDrillConsumption consumption, boolean areaMining, double baseConsumption, boolean silkTouch, boolean magnet, boolean experienceConversion, boolean liquidReplacement) {
    }
}
