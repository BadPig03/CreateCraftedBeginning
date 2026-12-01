package net.ty.createcraftedbeginning.content.airtights.gasobserver;

import com.simibubi.create.content.redstone.DirectedDirectionalBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilters;
import net.ty.createcraftedbeginning.gas.behaviour.GasManipulationBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasObserverBehaviour extends GasManipulationBehaviour {
    private ItemStack compiledStack = ItemStack.EMPTY;
    private Predicate<GasStack> compiledFilter = GasFilters.compile(ItemStack.EMPTY);

    public GasObserverBehaviour(SmartBlockEntity observer) {
        super(observer, (world, pos, state) -> new BlockFace(pos, DirectedDirectionalBlock.getTargetDirection(state)));
        bypassSidedness();
    }

    public boolean hasMatchingGas(FilteringBehaviour filtering) {
        Level level = getWorld();
        if (level == null || level.isClientSide) {
            return false;
        }

        BlockPos targetPos = getTarget().getConnectedPos();
        if (!level.isLoaded(targetPos)) {
            return false;
        }

        BlockEntity targetEntity = level.getBlockEntity(targetPos);
        GasTransportBehaviour transport = get(targetEntity, GasTransportBehaviour.TYPE);
        if (transport == null) {
            targetCapability = filter.test(targetEntity) ? level.getCapability(capability(), targetPos, null, targetEntity, null) : null;
            return !simulate().extractAny().isEmpty();
        }

        ItemStack current = filtering.getFilter();
        if (!ItemStack.isSameItemSameComponents(compiledStack, current)) {
            compiledStack = GasFilters.normalizeStack(current);
            compiledFilter = GasFilters.compile(compiledStack);
        }

        if (transport.watchIncoming(level.getGameTime(), compiledFilter)) {
            return true;
        }

        return level instanceof ServerLevel server && SegmentGasNetworkRuntime.hasStraightPipeInflow(server, targetPos, compiledFilter);
    }
}
