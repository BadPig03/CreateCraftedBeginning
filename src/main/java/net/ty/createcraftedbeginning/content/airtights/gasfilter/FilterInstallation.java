package net.ty.createcraftedbeginning.content.airtights.gasfilter;

import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterInstallation {
    private FilterInstallation() {
    }

    public static ItemRequirement requirement(ItemStack filter) {
        if (!(filter.getItem() instanceof FilterItem)) {
            return ItemRequirement.NONE;
        }

        return new ItemRequirement(ItemUseType.CONSUME, filter.copyWithCount(1));
    }

    public static void drop(Level level, BlockPos pos, ItemStack filter) {
        if (level.isClientSide || !(filter.getItem() instanceof FilterItem)) {
            return;
        }

        Block.popResource(level, pos, filter.copyWithCount(1));
    }
}
