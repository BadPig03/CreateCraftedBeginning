package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockItem;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBlockItem;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasFactoryGaugeBlock extends FactoryPanelBlock {
    public GasFactoryGaugeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        CCBAdvancementBehaviour.setPlacedBy(level, pos, entity);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        PanelSlot targetedSlot = getTargetedSlot(pos, state, context.getClickLocation());
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }

        return onBlockEntityUse(level, pos, blockEntity -> {
            FactoryPanelBehaviour panelBehaviour = blockEntity.panels.get(targetedSlot);
            if (panelBehaviour == null || !panelBehaviour.isActive()) {
                return InteractionResult.SUCCESS;
            }

            BreakEvent breakEvent = new BreakEvent(level, pos, level.getBlockState(pos), player);
            NeoForge.EVENT_BUS.post(breakEvent);
            if (breakEvent.isCanceled() || level.getBlockState(pos) != state || level.getBlockEntity(pos) != blockEntity || blockEntity.panels.get(targetedSlot) != panelBehaviour || !panelBehaviour.isActive()) {
                return InteractionResult.SUCCESS;
            }

            Runnable returnPanel = () -> {
                if (!player.isCreative()) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK.asItem()));
                }
                IWrenchable.playRemoveSound(level, pos);
            };
            if (blockEntity.activePanels() == 1) {
                if (!WrenchRemoval.remove(context, server, returnPanel)) {
                    return InteractionResult.FAIL;
                }

                return InteractionResult.SUCCESS;
            }

            WrenchRemoval.afterUse(context, () -> {
                if (level.getBlockEntity(pos) != blockEntity || blockEntity.panels.get(targetedSlot) != panelBehaviour || blockEntity.activePanels() < 2 || !blockEntity.removePanel(targetedSlot)) {
                    return;
                }

                returnPanel.run();
            });
            return InteractionResult.SUCCESS;
        });
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide() || !stack.is(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK.asItem())) {
            return ItemInteractionResult.SUCCESS;
        }

        if (!FactoryPanelBlockItem.isTuned(stack)) {
            AllSoundEvents.DENY.playOnServer(level, pos);
            player.displayClientMessage(CCBLang.translate("gui.gas_factory_gauge.tune_before_placing").style(ChatFormatting.RED).component(), true);
            return ItemInteractionResult.FAIL;
        }

        PanelSlot targetedSlot = getTargetedSlot(pos, state, hitResult.getLocation());
        withBlockEntityDo(level, pos, blockEntity -> {
            ItemStack panelStack = FactoryPanelBlockItem.fixCtrlCopiedStack(stack);
            if (!blockEntity.addPanel(targetedSlot, LogisticallyLinkedBlockItem.networkFromStack(panelStack))) {
                return;
            }

            player.displayClientMessage(CCBLang.translateDirect("gui.gas_factory_gauge.logistically_linked.connected"), true);
            level.playSound(null, pos, state.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS);
            if (player.isCreative()) {
                return;
            }

            stack.shrink(1);
            if (stack.isEmpty()) {
                player.setItemInHand(hand, ItemStack.EMPTY);
            }
        });
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        return !tryDestroyGasSubPanelFirst(state, level, pos, player) && super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (!context.getItemInHand().is(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK.asItem())) {
            return false;
        }

        BlockPos pos = context.getClickedPos();
        FactoryPanelBlockEntity blockEntity = getBlockEntity(context.getLevel(), pos);
        PanelSlot targetedSlot = getTargetedSlot(pos, state, context.getClickLocation());
        return blockEntity != null && !blockEntity.panels.get(targetedSlot).isActive();
    }

    @Override
    public BlockEntityType<? extends FactoryPanelBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.GAS_FACTORY_GAUGE.get();
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return simpleCodec(GasFactoryGaugeBlock::new);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK);
    }

    private boolean tryDestroyGasSubPanelFirst(BlockState state, Level level, BlockPos pos, Player player) {
        double interactionRange = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) + 1;
        Vec3 hitLocation = player.pick(interactionRange, 1, false).getLocation();
        PanelSlot destroyedSlot = getTargetedSlot(pos, state, hitLocation);
        InteractionResult interactionResult = onBlockEntityUse(level, pos, blockEntity -> {
            if (blockEntity.activePanels() < 2 || !blockEntity.removePanel(destroyedSlot)) {
                return InteractionResult.FAIL;
            }

            if (!player.isCreative()) {
                popResource(level, pos, new ItemStack(CCBBlocks.GAS_FACTORY_GAUGE_BLOCK));
            }
            return InteractionResult.SUCCESS;
        });
        return interactionResult == InteractionResult.SUCCESS;
    }
}
