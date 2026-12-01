package net.ty.createcraftedbeginning.gas.behaviour;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilters;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasManipulationBehaviour extends CapManipulationBehaviourBase<GasHandler, GasManipulationBehaviour> {
    private static final BehaviourType<GasManipulationBehaviour> OBSERVE = new BehaviourType<>();

    private ItemStack compiledFilterStack = ItemStack.EMPTY;
    private Predicate<GasStack> compiledFilter = GasFilters.compile(ItemStack.EMPTY);

    public GasManipulationBehaviour(SmartBlockEntity blockEntity, InterfaceProvider target) {
        super(blockEntity, target);
    }

    @Override
    protected BlockCapability<GasHandler, Direction> capability() {
        return GasCapabilities.BLOCK;
    }

    @Override
    public BehaviourType<?> getType() {
        return OBSERVE;
    }

    public GasStack extractAny() {
        GasAction action = simulateNext ? GasAction.SIMULATE : GasAction.EXECUTE;
        simulateNext = false;
        GasHandler gasHandler = getInventory();
        if (gasHandler == null) {
            return GasStack.EMPTY;
        }

        GasFilteringBehaviour gasFilter = blockEntity.getBehaviour(GasFilteringBehaviour.TYPE);
        Predicate<GasStack> filter = gasFilter == null ? findItemFilterPredicate() : gasFilter::test;

        for (int tankIndex = 0; tankIndex < gasHandler.getTanks(); tankIndex++) {
            GasStack gasInTank = gasHandler.getGasInTank(tankIndex);
            if (gasInTank.isEmpty() || filter != null && !filter.test(gasInTank)) {
                continue;
            }

            GasStack extractedGas = gasHandler.drain(gasInTank, action);
            if (extractedGas.isEmpty()) {
                continue;
            }

            return extractedGas;
        }

        return GasStack.EMPTY;
    }

    private @Nullable Predicate<GasStack> findItemFilterPredicate() {
        FilteringBehaviour itemFilter = blockEntity.getBehaviour(FilteringBehaviour.TYPE);
        if (itemFilter == null) {
            return null;
        }

        ItemStack filterStack = itemFilter.getFilter();
        if (filterStack.isEmpty()) {
            return null;
        }

        if (ItemStack.isSameItemSameComponents(compiledFilterStack, filterStack)) {
            return compiledFilter;
        }

        compiledFilterStack = GasFilters.normalizeStack(filterStack);
        compiledFilter = GasFilters.compile(compiledFilterStack);
        return compiledFilter;
    }
}
