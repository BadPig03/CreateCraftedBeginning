package net.ty.createcraftedbeginning.content.crates.brasscrate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;
import com.simibubi.create.content.logistics.filter.FilterItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.crates.FilteredCrateMountedItemStorage;
import net.ty.createcraftedbeginning.registry.CCBMountedStorage;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BrassCrateMountedStorage extends FilteredCrateMountedItemStorage<BrassCrateBlockEntity> {
    public static final MapCodec<BrassCrateMountedStorage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(ItemStack.OPTIONAL_CODEC.fieldOf("content").forGetter(BrassCrateMountedStorage::getStoredItem), ExtraCodecs.NON_NEGATIVE_INT.fieldOf("count").forGetter(BrassCrateMountedStorage::getStoredCount), ItemStack.OPTIONAL_CODEC.fieldOf("filterItem").forGetter(BrassCrateMountedStorage::getFilterItem)).apply(instance, BrassCrateMountedStorage::new));

    private BrassCrateMountedStorage(ItemStack content, int count, ItemStack filterItem) {
        this(CCBMountedStorage.BRASS_CRATE.get(), content, count, filterItem);
    }

    private BrassCrateMountedStorage(MountedItemStorageType<?> type, ItemStack content, int count, ItemStack filterItem) {
        super(type, BrassCrateBlockEntity.class, content, count, filterItem, () -> CCBConfig.server().storage.brassCrate.itemCapacity.get());
    }

    public static BrassCrateMountedStorage fromBlockEntity(BrassCrateBlockEntity crate) {
        BrassCrateMountedStorage storage = new BrassCrateMountedStorage(crate.getStoredItem(), crate.getStoredCount(), crate.getFilterItem());
        storage.setLevel(crate.getLevel());
        return storage;
    }

    @Override
    protected void collectDrops(ServerLevel level, BlockPos pos, BlockState state, Consumer<ItemStack> drop) {
        super.collectDrops(level, pos, state, drop);
        ItemStack filter = getFilterItem();
        if (!(filter.getItem() instanceof FilterItem)) {
            return;
        }

        drop.accept(filter);
    }
}
