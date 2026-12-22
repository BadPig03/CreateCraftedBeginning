package net.ty.createcraftedbeginning.content.crates;

import com.simibubi.create.content.logistics.filter.FilterItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.IntSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class PortableCrateBlock<T extends FilteredCrateBlockEntity> extends CrateBlock<T> {
    private final IntSupplier capacity;

    protected PortableCrateBlock(Properties properties, IntSupplier capacity) {
        super(properties);
        this.capacity = capacity;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        T crate = getBlockEntity(level, pos);
        if (crate == null) {
            return;
        }

        CrateContents contents = PortableCrateStorage.read(stack);
        crate.setStoredItems(contents.content(), contents.count());
        crate.setFilterItem(contents.filterItem());
    }

    @Override
    protected void onCrateRemoved(Level level, BlockPos pos, T crate) {
        boolean replacedDuringBreak = WrenchRemoval.capturingAt(level, pos) != null && !level.getBlockState(pos).isAir();
        if (!replacedDuringBreak && crate.getStoredItem().canFitInsideContainerItems()) {
            return;
        }

        super.onCrateRemoved(level, pos, crate);
        ItemStack filter = crate.getFilterItem();
        if (!replacedDuringBreak || !(filter.getItem() instanceof FilterItem)) {
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, pos, () -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), filter));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        T crate = getBlockEntity(level, pos);
        if (crate == null || !player.isShiftKeyDown()) {
            return new ItemStack(this);
        }

        return pack(crate);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player.isCreative() && !level.isClientSide) {
            T crate = getBlockEntity(level, pos);
            if (crate != null && crate.hasStoredData()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, pack(crate));
            }
        }

        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state, entity -> entity instanceof FilteredCrateBlockEntity crate && crate.hasStoredData());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltips, TooltipFlag flag) {
        CrateTooltip.append(stack, capacity.getAsInt(), tooltips);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, Builder params) {
        BlockEntity entity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        Class<T> type = getBlockEntityClass();
        if (!type.isInstance(entity)) {
            return super.getDrops(state, params);
        }

        return List.of(pack(type.cast(entity)));
    }

    private ItemStack pack(T crate) {
        return PortableCrateStorage.pack(this, crate.getStoredItem(), crate.getStoredCount(), crate.getFilterItem());
    }
}
