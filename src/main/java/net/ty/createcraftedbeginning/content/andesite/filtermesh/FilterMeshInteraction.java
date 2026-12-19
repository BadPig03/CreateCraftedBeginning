package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshInteraction {
    private FilterMeshInteraction() {
    }

    public static ItemInteractionResult use(@Nullable FilterMeshMount mount, ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (mount == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (FilterMeshItem.isFilter(stack)) {
            if (level.isClientSide) {
                if (mount.hasInstalledFilter()) {
                    return ItemInteractionResult.CONSUME_PARTIAL;
                }

                return ItemInteractionResult.SUCCESS;
            }

            if (!mount.installFilter(stack)) {
                return ItemInteractionResult.CONSUME_PARTIAL;
            }

            stack.consume(1, player);
            CCBAdvancements.PROCESSING_BY_PARTICLE_2_0.awardTo(player);
            level.playSound(null, pos, state.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 0.75f, 1.1f);
            return ItemInteractionResult.SUCCESS;
        }

        if (!stack.isEmpty() || !mount.hasInstalledFilter() || hand == InteractionHand.OFF_HAND && !player.getMainHandItem().isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (level.isClientSide) {
            if (mount.isFilterLocked()) {
                return ItemInteractionResult.FAIL;
            }

            return ItemInteractionResult.SUCCESS;
        }

        ItemStack removed = mount.removeInstalledFilter();
        if (removed.isEmpty()) {
            return ItemInteractionResult.FAIL;
        }

        player.setItemInHand(hand, removed);
        level.playSound(null, pos, state.getSoundType(level, pos, player).getBreakSound(), SoundSource.BLOCKS, 0.75f, 1.1f);
        return ItemInteractionResult.SUCCESS;
    }
}
