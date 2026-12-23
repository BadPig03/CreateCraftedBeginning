package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import com.simibubi.create.content.logistics.filter.FilterItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.templates.AirtightHandheldDrillMiningTemplates;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.templates.BaseTemplate;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilterItem;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightHandheldDrillSettings {
    private AirtightHandheldDrillSettings() {
    }

    public static int @NotNull [] getMiningSizeParams(ItemStack drill) {
        BlockPos miningSize = drill.getOrDefault(CCBDataComponents.DRILL_MINING_SIZE, new BlockPos(1, 1, 1));
        return new int[]{miningSize.getX(), miningSize.getY(), miningSize.getZ()};
    }

    public static int @NotNull [] getRelativePositionParams(ItemStack drill) {
        BlockPos relativePosition = drill.getOrDefault(CCBDataComponents.DRILL_MINING_RELATIVE_POSITION, new BlockPos(0, 0, 0));
        return new int[]{relativePosition.getX(), relativePosition.getY(), relativePosition.getZ()};
    }

    public static DrillMiningDirection getMiningDirection(ItemStack drill) {
        return drill.getOrDefault(CCBDataComponents.DRILL_MINING_DIRECTION, DrillMiningDirection.NORTH);
    }

    public static ItemStack getFilterSample(ItemStack drill) {
        ItemContainerContents inventory = drill.get(CCBDataComponents.AIRTIGHT_UPGRADABLE_INVENTORY);
        if (inventory == null || inventory.getSlots() <= AirtightHandheldDrillMenu.FILTER_SLOT_INDEX) {
            return ItemStack.EMPTY;
        }

        return inventory.getStackInSlot(AirtightHandheldDrillMenu.FILTER_SLOT_INDEX).copy();
    }

    static AirtightHandheldDrillMiningTemplates getMiningTemplate(ItemStack drill) {
        return drill.getOrDefault(CCBDataComponents.DRILL_MINING_TEMPLATE, AirtightHandheldDrillMiningTemplates.SINGLE_BLOCK);
    }

    static boolean isRelativePositionValid(AirtightHandheldDrillMiningTemplates template, int[] miningSize, int[] relativePosition) {
        BaseTemplate miningTemplate = template.getTemplate();
        return !miningTemplate.usesSpatialParameters() || miningTemplate.getOffset(miningSize, Direction.SOUTH, relativePosition).contains(BlockPos.ZERO);
    }

    static boolean isValidFilter(ItemStack filterStack) {
        Item filterItem = filterStack.getItem();
        return !(filterItem instanceof GasFilterItem) && (filterItem instanceof FilterItem || filterItem instanceof BlockItem || FluidUtil.getFluidContained(filterStack).isPresent());
    }
}
