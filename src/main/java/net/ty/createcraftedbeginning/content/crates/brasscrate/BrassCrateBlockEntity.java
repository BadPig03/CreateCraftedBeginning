package net.ty.createcraftedbeginning.content.crates.brasscrate;

import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.crates.FilteredCrateBlockEntity;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BrassCrateBlockEntity extends FilteredCrateBlockEntity {
    private CCBAdvancementBehaviour advancementBehaviour;

    public BrassCrateBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, () -> CCBConfig.server().storage.brassCrate.itemCapacity.get());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        advancementBehaviour = new CCBAdvancementBehaviour(this, CCBAdvancements.A_HOUSE_OF_GOLD_IN_THE_CRATE);
        behaviours.add(advancementBehaviour);
    }

    @Override
    public void destroy() {
        Level world = getLevel();
        BlockPos pos = getBlockPos();
        if (world == null || WrenchRemoval.capturingAt(world, pos) == null) {
            super.destroy();
            return;
        }

        for (BlockEntityBehaviour behaviour : getAllBehaviours()) {
            if (behaviour.getClass() != FilteringBehaviour.class) {
                WrenchRemoval.afterBlockRemoval(world, pos, behaviour::destroy);
                continue;
            }

            ItemStack sample = ((FilteringBehaviour) behaviour).getFilter();
            if (!(sample.getItem() instanceof FilterItem)) {
                continue;
            }

            ItemStack refund = sample.copy();
            WrenchRemoval.afterBlockRemoval(world, pos, () -> world.addFreshEntity(new ItemEntity(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, refund)));
        }
    }

    @Override
    protected void onInventoryChanged() {
        if (advancementBehaviour != null && getStoredItem().is(Items.GOLD_INGOT) && getStoredCount() >= getMaxValue()) {
            advancementBehaviour.awardPlayer(CCBAdvancements.A_HOUSE_OF_GOLD_IN_THE_CRATE);
        }
        super.onInventoryChanged();
    }
}
