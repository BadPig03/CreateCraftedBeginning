package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightHandheldDrillHarvest {
    private static final ThreadLocal<AirtightHandheldDrillHarvest> ACTIVE = new ThreadLocal<>();

    private final ItemStack drill;
    private final ServerLevel level;
    private final ServerPlayer player;
    private final BlockPos pos;
    private final Block originalBlock;
    private final BiPredicate<BlockState, Boolean> removal;
    private @Nullable BlockEntity blockEntity;
    private BlockState state;
    private ItemStack usedTool = ItemStack.EMPTY;
    private boolean canHarvest;
    private @Nullable List<BlockDropsEvent> pendingDrops;
    private boolean collectedDrops;
    private boolean removed;

    AirtightHandheldDrillHarvest(ItemStack drill, ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, BiPredicate<BlockState, Boolean> removal) {
        this.drill = drill;
        this.level = level;
        this.player = player;
        this.pos = pos;
        this.state = state;
        originalBlock = state.getBlock();
        this.removal = removal;
    }

    static void observeDrops(BlockDropsEvent event, boolean collected) {
        AirtightHandheldDrillHarvest harvest = ACTIVE.get();
        if (harvest == null || event.getLevel() != harvest.level || event.getBreaker() != harvest.player || !event.getPos().equals(harvest.pos)) {
            return;
        }

        if (collected) {
            harvest.collectedDrops |= event.getDroppedExperience() > 0 || event.getDrops().stream().anyMatch(entity -> !entity.getItem().isEmpty());
            return;
        }

        if (harvest.pendingDrops == null) {
            harvest.pendingDrops = new ArrayList<>();
        }
        harvest.pendingDrops.add(event);
    }

    boolean execute() {
        if (!AirtightHandheldDrillMining.canMineNow(drill, level, player, pos, state)) {
            return false;
        }

        AirtightHandheldDrillHarvest previous = ACTIVE.get();
        ACTIVE.set(this);
        try {
            blockEntity = level.getBlockEntity(pos);
            BlockState before = state;
            state = originalBlock.playerWillDestroy(level, pos, before, player);
            if (!canFinishPreparation(before)) {
                return producedDrops();
            }

            usedTool = drill.copy();
            canHarvest = state.canHarvestBlock(level, pos, player);
            drill.mineBlock(level, state, pos, player);
            if (!canFinishPreparation(before)) {
                return producedDrops();
            }

            removed = removal.test(state, canHarvest);
            return removed || producedDrops();
        }
        finally {
            if (previous == null) {
                ACTIVE.remove();
            }
            else {
                ACTIVE.set(previous);
            }
        }
    }

    boolean wasRemoved() {
        return removed;
    }

    void finish() {
        if (canHarvest) {
            originalBlock.playerDestroy(level, player, pos, state, blockEntity, usedTool);
        }
        if (!drill.isEmpty() || usedTool.isEmpty()) {
            return;
        }

        EventHooks.onPlayerDestroyItem(player, usedTool, InteractionHand.MAIN_HAND);
    }

    private boolean producedDrops() {
        if (collectedDrops) {
            return true;
        }

        if (pendingDrops == null) {
            return false;
        }

        for (BlockDropsEvent event : pendingDrops) {
            if (event.isCanceled()) {
                continue;
            }

            if (event.getDroppedExperience() > 0 && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS) && !level.restoringBlockSnapshots) {
                return true;
            }

            for (ItemEntity entity : event.getDrops()) {
                if (entity.isAddedToLevel()) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canFinishPreparation(BlockState before) {
        if (!level.isLoaded(pos)) {
            return false;
        }

        BlockState live = level.getBlockState(pos);
        return live.getBlock() == originalBlock && (live == before || live == state) && AirtightHandheldDrillMining.canMineNow(drill, level, player, pos, live);
    }
}
