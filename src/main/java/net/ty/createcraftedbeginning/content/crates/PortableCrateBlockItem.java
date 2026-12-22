package net.ty.createcraftedbeginning.content.crates;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class PortableCrateBlockItem extends BlockItem {
    public PortableCrateBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public final boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public final int getMaxStackSize(ItemStack stack) {
        if (stack.has(CCBDataComponents.CRATE_CONTENTS)) {
            return 1;
        }

        return super.getMaxStackSize(stack);
    }
}
