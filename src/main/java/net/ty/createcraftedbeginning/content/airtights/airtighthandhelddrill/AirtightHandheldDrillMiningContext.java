package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.templates.AirtightHandheldDrillMiningTemplates;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.HandheldDrillContainerProtectionButton;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.HandheldDrillFilterButton;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.LiquidReplacementUpgrade;
import net.ty.createcraftedbeginning.platform.client.ClientContextBridge;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public record AirtightHandheldDrillMiningContext(BlockPos basePos, Set<BlockPos> totalPos, Set<BlockPos> protectedPos, Set<BlockPos> unbreakablePos, Set<BlockPos> liquidPos, Set<BlockPos> instantDestructionPos, Set<BlockPos> destructionPos, int billableBlocks) {
    public static AirtightHandheldDrillMiningContext of(ItemStack drill, BlockPos basePos, Level level, Player player) {
        return collect(drill, basePos, level, player, true);
    }

    static AirtightHandheldDrillMiningContext forBreakSpeed(ItemStack drill, BlockPos basePos, Player player) {
        return collect(drill, basePos, player.level(), player, false);
    }

    static @Nullable FilterItemStack getFilter(ItemStack drill) {
        if (!HandheldDrillFilterButton.INSTANCE.canApply(drill)) {
            return null;
        }

        ItemStack filterStack = AirtightHandheldDrillSettings.getFilterSample(drill);
        if (filterStack.isEmpty()) {
            return null;
        }

        return FilterItemStack.of(filterStack);
    }

    static boolean isProtected(Level level, BlockPos blockPos, BlockState blockState, @Nullable FilterItemStack filter, @Nullable Map<BlockState, Boolean> filterMatches, boolean shouldBreakContainers) {
        if (filter != null) {
            boolean matched = filterMatches == null ? matchesFilter(level, blockState, filter) : filterMatches.computeIfAbsent(blockState, state -> matchesFilter(level, state, filter));
            if (matched) {
                return true;
            }
        }
        return !shouldBreakContainers && level.getCapability(ItemHandler.BLOCK, blockPos, null) != null;
    }

    static boolean mayMine(Level level, Player player, BlockPos pos, @Nullable GameType gameMode) {
        return level.mayInteract(player, pos) && (gameMode == null || !player.blockActionRestricted(level, pos, gameMode));
    }

    static boolean matchesFilter(Level level, BlockState state, FilterItemStack filter) {
        Block block = state.getBlock();
        if (!(block instanceof LiquidBlock) && filter.test(level, new ItemStack(block.asItem()))) {
            return true;
        }

        FluidState fluidState = state.getFluidState();
        if (fluidState.isEmpty()) {
            return false;
        }

        Fluid fluid = fluidState.getType();
        if (fluid instanceof FlowingFluid flowingFluid) {
            fluid = flowingFluid.getSource();
        }
        return filter.test(level, new FluidStack(fluid, FluidType.BUCKET_VOLUME));
    }

    private static AirtightHandheldDrillMiningContext collect(ItemStack drill, BlockPos basePos, Level level, Player player, boolean expandChain) {
        if (!level.isLoaded(basePos)) {
            return new AirtightHandheldDrillMiningContext(basePos.immutable(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), 0);
        }

        AirtightHandheldDrillMiningTemplates miningTemplate = AirtightHandheldDrillSettings.getMiningTemplate(drill);
        FilterItemStack filter = getFilter(drill);
        Map<BlockState, Boolean> filterMatches = new HashMap<>();
        boolean shouldBreakContainers = HandheldDrillContainerProtectionButton.INSTANCE.canApply(drill);
        boolean liquidReplacement = LiquidReplacementUpgrade.INSTANCE.canApply(drill);
        boolean chainMining = miningTemplate == AirtightHandheldDrillMiningTemplates.CHAIN_MINING;
        boolean primaryOnly = chainMining && !expandChain || AirtightHandheldDrillControls.isSingleBlockMining(player, drill);
        GameType gameMode = getGameMode(level, player);
        Set<BlockPos> totalPos;
        if (primaryOnly) {
            totalPos = Set.of(basePos.immutable());
        }
        else {
            Direction miningDirection = AirtightHandheldDrillSettings.getMiningDirection(drill).resolve(player.getLookAngle());
            BlockState baseState = level.getBlockState(basePos);
            totalPos = miningTemplate.getTemplate().getTargetPositions(drill, basePos, level, baseState, miningDirection, (pos, state) -> mayMine(level, player, pos, gameMode) && !isProtected(level, pos, state, filter, filterMatches, shouldBreakContainers) && state.getDestroySpeed(level, pos) >= 0 && (!(state.getBlock() instanceof LiquidBlock) || liquidReplacement));
        }
        Set<BlockPos> protectedPos = new LinkedHashSet<>();
        Set<BlockPos> unbreakablePos = new LinkedHashSet<>();
        Set<BlockPos> liquidPos = new LinkedHashSet<>();
        Set<BlockPos> instantDestructionPos = new LinkedHashSet<>();
        Set<BlockPos> destructionPos = new LinkedHashSet<>();
        int billableBlocks = 0;
        for (BlockPos targetPos : totalPos) {
            if (!level.isLoaded(targetPos)) {
                continue;
            }

            BlockState blockState = level.getBlockState(targetPos);
            if (blockState.isAir()) {
                continue;
            }

            boolean isProtectedTarget = !mayMine(level, player, targetPos, gameMode) || isProtected(level, targetPos, blockState, filter, filterMatches, shouldBreakContainers);
            if (isProtectedTarget) {
                protectedPos.add(targetPos);
            }

            float blockHardness = blockState.getDestroySpeed(level, targetPos);
            boolean isLiquid = blockState.getBlock() instanceof LiquidBlock;
            boolean isUnbreakable = blockHardness == -1;
            boolean isInstantDestruction = blockHardness == 0;
            if (isUnbreakable) {
                unbreakablePos.add(targetPos);
            }
            if (isLiquid) {
                liquidPos.add(targetPos);
            }
            if (isInstantDestruction) {
                instantDestructionPos.add(targetPos);
            }

            if (isProtectedTarget || isUnbreakable || isLiquid && !liquidReplacement) {
                continue;
            }

            destructionPos.add(targetPos);
            if (isInstantDestruction) {
                continue;
            }

            billableBlocks++;
        }
        AirtightHandheldDrillMiningContext context = new AirtightHandheldDrillMiningContext(basePos, immutableView(totalPos), immutableView(protectedPos), immutableView(unbreakablePos), immutableView(liquidPos), immutableView(instantDestructionPos), immutableView(destructionPos), billableBlocks);
        if (primaryOnly || !chainMining || !context.isValidBaseTarget()) {
            return context;
        }

        return AirtightHandheldDrillFuel.limitToAffordableTargets(player, context);
    }

    private static @Nullable GameType getGameMode(Level level, Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            return serverPlayer.gameMode.getGameModeForPlayer();
        }

        if (!level.isClientSide()) {
            return null;
        }

        return ClientContextBridge.getGameMode(player);
    }

    private static @UnmodifiableView Set<BlockPos> immutableView(Set<BlockPos> positions) {
        return Collections.unmodifiableSet(positions);
    }

    AirtightHandheldDrillMiningContext withBillableBlockLimit(int blockLimit) {
        Set<BlockPos> limitedPositions = new LinkedHashSet<>();
        Set<BlockPos> limitedLiquids = new LinkedHashSet<>();
        Set<BlockPos> limitedInstantDestruction = new LinkedHashSet<>();
        int limitedBillableBlocks = 0;
        for (BlockPos pos : destructionPos) {
            boolean instant = instantDestructionPos.contains(pos);
            if (!instant && limitedBillableBlocks >= blockLimit && !limitedPositions.isEmpty()) {
                break;
            }

            limitedPositions.add(pos);
            if (liquidPos.contains(pos)) {
                limitedLiquids.add(pos);
            }
            if (instant) {
                limitedInstantDestruction.add(pos);
                continue;
            }

            limitedBillableBlocks++;
        }
        Set<BlockPos> selectedPositions = immutableView(limitedPositions);
        return new AirtightHandheldDrillMiningContext(basePos, selectedPositions, Set.of(), Set.of(), immutableView(limitedLiquids), immutableView(limitedInstantDestruction), selectedPositions, limitedBillableBlocks);
    }

    boolean isValidBaseTarget() {
        return destructionPos.contains(basePos);
    }

    boolean isEmpty() {
        return destructionPos.isEmpty();
    }
}
