package net.ty.createcraftedbeginning.content.crates;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PortableCrateStorage {
    private PortableCrateStorage() {
    }

    public static CrateContents read(ItemStack stack) {
        return stack.getOrDefault(CCBDataComponents.CRATE_CONTENTS, CrateContents.EMPTY);
    }

    public static void write(ItemStack stack, CrateContents contents) {
        if (!contents.hasData()) {
            stack.remove(CCBDataComponents.CRATE_CONTENTS);
            return;
        }

        stack.set(CCBDataComponents.CRATE_CONTENTS, contents);
    }

    static ItemStack pack(Block block, ItemStack content, int count, ItemStack filter) {
        ItemStack stack = new ItemStack(block);
        ItemStack portable = content.canFitInsideContainerItems() ? content : ItemStack.EMPTY;
        write(stack, new CrateContents(portable, count, filter));
        return stack;
    }
}
