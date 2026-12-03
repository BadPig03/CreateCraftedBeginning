package net.ty.createcraftedbeginning.foundation.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WrenchRemoval {
    private static final ThreadLocal<WrenchRemoval> CURRENT = new ThreadLocal<>();

    private final UseOnContext context;
    private final List<Runnable> settlement = new ArrayList<>();
    private @Nullable BlockSnapshot snapshot;
    private @Nullable BlockState changedState;
    private @Nullable BlockEntity changedEntity;
    private @Nullable Runnable payout;

    private WrenchRemoval(UseOnContext context) {
        this.context = context;
    }

    public static InteractionResult useItem(UseOnContext context, Supplier<InteractionResult> use) {
        Level level = context.getLevel();
        boolean capturing = level.captureBlockSnapshots;
        boolean restoring = level.restoringBlockSnapshots;
        List<BlockSnapshot> outerSnapshots = List.copyOf(level.capturedBlockSnapshots);
        WrenchRemoval previous = CURRENT.get();
        WrenchRemoval removal = new WrenchRemoval(context);
        level.capturedBlockSnapshots.clear();
        CURRENT.set(removal);
        InteractionResult result;
        try {
            result = use.get();
        }
        catch (RuntimeException | Error failure) {
            try {
                removal.rollback(level);
            }
            catch (RuntimeException | Error recoveryFailure) {
                if (recoveryFailure != failure) {
                    failure.addSuppressed(recoveryFailure);
                }
            }
            throw failure;
        }
        finally {
            level.capturedBlockSnapshots.clear();
            level.capturedBlockSnapshots.addAll(outerSnapshots);
            level.captureBlockSnapshots = capturing;
            level.restoringBlockSnapshots = restoring;
            if (previous == null) {
                CURRENT.remove();
            }
            else {
                CURRENT.set(previous);
            }
        }

        if (!result.consumesAction()) {
            return result;
        }

        if (removal.payout != null) {
            removal.settlement.add(removal.payout);
        }
        settle(removal.settlement);
        return result;
    }

    public static void captureTarget(UseOnContext context, ServerLevel level, BlockPos pos) {
        WrenchRemoval removal = CURRENT.get();
        if (removal == null || removal.context != context || removal.snapshot != null) {
            return;
        }

        removal.snapshot = BlockSnapshot.create(level.dimension(), level, pos.immutable());
    }

    public static InteractionResult pickUp(UseOnContext context, BlockState state) {
        return pickUp(context, state, context.getClickedPos());
    }

    public static InteractionResult pickUp(UseOnContext context, BlockState state, BlockPos target) {
        return pickUp(context, state, target, ignored -> false);
    }

    public static InteractionResult pickUp(UseOnContext context, BlockState state, Predicate<BlockEntity> keepCreativeDrop) {
        return pickUp(context, state, context.getClickedPos(), keepCreativeDrop);
    }

    public static boolean remove(UseOnContext context, ServerLevel level, Runnable payout) {
        return remove(context, level, context.getClickedPos().immutable(), payout);
    }

    public static @Nullable WrenchRemoval capturingAt(Level level, BlockPos pos) {
        if (!level.captureBlockSnapshots && !level.restoringBlockSnapshots) {
            return null;
        }

        WrenchRemoval removal = CURRENT.get();
        if (removal == null || removal.snapshot == null || removal.context.getLevel() != level || !removal.snapshot.getPos().equals(pos)) {
            return null;
        }

        return removal;
    }

    public static void afterUse(UseOnContext context, Runnable action) {
        WrenchRemoval removal = CURRENT.get();
        if (removal == null || removal.context != context) {
            action.run();
            return;
        }

        removal.settlement.add(action);
    }

    public static void afterBlockRemoval(Level level, BlockPos pos, Runnable action) {
        WrenchRemoval removal = capturingAt(level, pos);
        if (removal == null) {
            action.run();
            return;
        }

        if (level.restoringBlockSnapshots) {
            return;
        }

        removal.settlement.add(action);
    }

    public static void afterBlockRemoval(Level level, BlockPos pos, List<Runnable> actions) {
        List<Runnable> steps = List.copyOf(actions);
        afterBlockRemoval(level, pos, () -> settle(steps));
    }

    private static InteractionResult pickUp(UseOnContext context, BlockState state, BlockPos target, Predicate<BlockEntity> keepCreativeDrop) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }

        BlockPos pos = target.immutable();
        BlockEntity original = level.getBlockEntity(pos);
        captureTarget(context, level, pos);
        BreakEvent event = new BreakEvent(level, pos, state, player);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled() || level.getBlockEntity(pos) != original || level.getBlockState(pos) != state) {
            return InteractionResult.SUCCESS;
        }

        List<ItemStack> drops = player.isCreative() && (original == null || !keepCreativeDrop.test(original)) ? List.of() : Block.getDrops(state, level, pos, original, player, context.getItemInHand());
        if (level.getBlockEntity(pos) != original || level.getBlockState(pos) != state) {
            return InteractionResult.SUCCESS;
        }

        boolean removed = remove(context, level, pos, () -> {
            drops.forEach(player.getInventory()::placeItemBackInInventory);
            state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
            IWrenchable.playRemoveSound(level, pos);
        });
        if (!removed) {
            return InteractionResult.FAIL;
        }

        return InteractionResult.SUCCESS;
    }

    private static boolean remove(UseOnContext context, ServerLevel level, BlockPos pos, Runnable payout) {
        WrenchRemoval removal = CURRENT.get();
        if (removal == null || removal.context != context) {
            if (!level.destroyBlock(pos, false)) {
                return false;
            }

            payout.run();
            return true;
        }

        captureTarget(context, level, pos);
        if (!level.destroyBlock(pos, false)) {
            return false;
        }

        removal.payout = payout;
        return true;
    }

    private static void settle(List<Runnable> actions) {
        Throwable first = null;
        for (Runnable action : actions) {
            try {
                action.run();
            }
            catch (RuntimeException | Error failure) {
                if (first == null) {
                    first = failure;
                    continue;
                }

                if (first == failure) {
                    continue;
                }

                first.addSuppressed(failure);
            }
        }
        if (first instanceof RuntimeException failure) {
            throw failure;
        }
        if (first instanceof Error failure) {
            throw failure;
        }
    }

    public void blockChanged(BlockState state, Runnable notification) {
        Level level = context.getLevel();
        if (level.restoringBlockSnapshots) {
            return;
        }

        changedState = state;
        changedEntity = state.hasBlockEntity() && snapshot != null ? level.getBlockEntity(snapshot.getPos()) : null;
        settlement.add(notification);
    }

    private void rollback(Level level) {
        BlockSnapshot original = snapshot;
        if (original == null) {
            return;
        }

        BlockPos pos = original.getPos();
        BlockState current = level.getBlockState(pos);
        boolean owned = changedState == current && level.getBlockEntity(pos) == changedEntity;
        if (!owned && !(level.captureBlockSnapshots && level.capturedBlockSnapshots.stream().anyMatch(change -> change.getPos().equals(pos)))) {
            snapshot = null;
            settle(settlement);
            return;
        }

        level.captureBlockSnapshots = false;
        level.restoringBlockSnapshots = true;
        if (current == original.getState()) {
            original.restoreBlockEntity(level, pos);
            return;
        }

        if (original.restore(Block.UPDATE_ALL)) {
            return;
        }

        throw new IllegalStateException("Could not restore wrench target at " + pos);
    }
}
