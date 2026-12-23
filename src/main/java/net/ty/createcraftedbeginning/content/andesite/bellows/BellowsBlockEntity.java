package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshMount;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshTooltip;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BellowsBlockEntity extends KineticBlockEntity implements FilterMeshMount {
    private final FilterMeshSlot filter = new FilterMeshSlot();
    private BellowsProcessing processing;

    public BellowsBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        processing = new BellowsProcessing(this);
        behaviours.add(processing);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean addedStats = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return FilterMeshTooltip.addToGoggles(tooltip, getInstalledFilter(), true) || addedStats;
    }

    @Override
    public boolean hasInstalledFilter() {
        return filter.hasInstalledFilter();
    }

    @Override
    public boolean isFilterLocked() {
        return processing.isWorking();
    }

    @Override
    public boolean installFilter(ItemStack stack) {
        if (!filter.install(stack)) {
            return false;
        }

        notifyUpdate();
        return true;
    }

    @Override
    public ItemStack exchangeInstalledFilter(ItemStack replacement) {
        if (!hasInstalledFilter() || isFilterLocked()) {
            return ItemStack.EMPTY;
        }

        ItemStack previous = filter.exchange(replacement);
        if (previous.isEmpty()) {
            return ItemStack.EMPTY;
        }

        processing.resetJob();
        return previous;
    }

    @Override
    public void destroy() {
        super.destroy();
        Level world = level;
        if (world == null || world.isClientSide || !hasInstalledFilter()) {
            return;
        }

        WrenchRemoval.afterBlockRemoval(world, worldPosition, () -> Block.popResource(world, worldPosition, filter.remove()));
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        filter.writeInstalledFilter(tag, registries);
    }

    @Override
    protected void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        filter.readInstalledFilter(tag, registries);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0, -1, 0);
    }

    public void setProcessingPreview(boolean working) {
        if (!isVirtual()) {
            return;
        }

        processing.setPreview(working);
    }

    float getRenderedCycle(float partialTick) {
        return processing.getRenderedCycle(partialTick);
    }

    ItemStack getInstalledFilter() {
        return filter.getInstalledFilter();
    }

    @Nullable
    FanProcessingType findProcessingType() {
        return filter.getFanProcessingTypeId().flatMap(FilterMeshItem::findFanProcessingType).orElse(null);
    }
}
