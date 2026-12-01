package net.ty.createcraftedbeginning.content.airtights.airtighthatch;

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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Supplier;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightHatchWrenchRemoval {
    private static final ThreadLocal<AirtightHatchWrenchRemoval> CURRENT = new ThreadLocal<>();

    private final UseOnContext context;
    private @Nullable BlockSnapshot snapshot;
    private @Nullable Payout payout;

    private AirtightHatchWrenchRemoval(UseOnContext context) {
        this.context = context;
    }

    public static InteractionResult useItem(UseOnContext context, Supplier<InteractionResult> use) {
        Level level = context.getLevel();
        boolean capturing = level.captureBlockSnapshots;
        boolean restoring = level.restoringBlockSnapshots;
        List<BlockSnapshot> outerSnapshots = List.copyOf(level.capturedBlockSnapshots);
        AirtightHatchWrenchRemoval previous = CURRENT.get();
        AirtightHatchWrenchRemoval removal = new AirtightHatchWrenchRemoval(context);
        level.capturedBlockSnapshots.clear();
        CURRENT.set(removal);
        InteractionResult result;
        try {
            result = use.get();
        }
        catch (RuntimeException | Error failure) {
            BlockSnapshot snapshot = removal.snapshot;
            if (snapshot != null && level.getBlockState(snapshot.getPos()) == snapshot.getState().getFluidState().createLegacyBlock()) {
                level.captureBlockSnapshots = false;
                level.restoringBlockSnapshots = true;
                try {
                    snapshot.restore(Block.UPDATE_ALL);
                }
                catch (RuntimeException | Error recoveryFailure) {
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

        if (result.consumesAction() && removal.payout != null) {
            removal.payout.deliver();
        }
        return result;
    }

    static boolean remove(UseOnContext context, ServerLevel level, Player player, BlockState state, List<ItemStack> drops) {
        BlockPos pos = context.getClickedPos().immutable();
        AirtightHatchWrenchRemoval removal = CURRENT.get();
        boolean scoped = removal != null && removal.context == context;
        if (scoped) {
            removal.snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        }
        if (!level.destroyBlock(pos, false)) {
            return false;
        }

        Payout payout = new Payout(level, pos, state, player, List.copyOf(drops));
        if (scoped) {
            removal.payout = payout;
        }
        else {
            payout.deliver();
        }
        return true;
    }

    private record Payout(ServerLevel level, BlockPos pos, BlockState state, Player player, List<ItemStack> drops) {
        private void deliver() {
            for (ItemStack stack : drops) {
                ItemHandlerHelper.giveItemToPlayer(player, stack);
            }
            state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
            IWrenchable.playRemoveSound(level, pos);
        }
    }
}
