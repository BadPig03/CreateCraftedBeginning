package net.ty.createcraftedbeginning.content.crates.sturdycrate;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;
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
public class SturdyCrateMountedStorage extends FilteredCrateMountedItemStorage<SturdyCrateBlockEntity> {
    public static final MapCodec<SturdyCrateMountedStorage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(ItemStack.OPTIONAL_CODEC.fieldOf("content").forGetter(SturdyCrateMountedStorage::getStoredItem), ExtraCodecs.NON_NEGATIVE_INT.fieldOf("count").forGetter(SturdyCrateMountedStorage::getStoredCount), ItemStack.OPTIONAL_CODEC.fieldOf("filterItem").forGetter(SturdyCrateMountedStorage::getFilterItem)).apply(instance, SturdyCrateMountedStorage::new));

    private SturdyCrateMountedStorage(ItemStack content, int count, ItemStack filterItem) {
        this(CCBMountedStorage.STURDY_CRATE.get(), content, count, filterItem);
    }

    private SturdyCrateMountedStorage(MountedItemStorageType<?> type, ItemStack content, int count, ItemStack filterItem) {
        super(type, SturdyCrateBlockEntity.class, content, count, filterItem, () -> CCBConfig.server().storage.sturdyCrate.itemCapacity.get());
    }

    public static SturdyCrateMountedStorage fromBlockEntity(SturdyCrateBlockEntity crate) {
        SturdyCrateMountedStorage storage = new SturdyCrateMountedStorage(crate.getStoredItem(), crate.getStoredCount(), crate.getFilterItem());
        storage.setLevel(crate.getLevel());
        return storage;
    }

    @Override
    protected void collectDrops(ServerLevel level, BlockPos pos, BlockState state, Consumer<ItemStack> drop) {
        ItemStack crateItem = new ItemStack(state.getBlock());
        SturdyCratePortableStorage.saveToItem(new SturdyCrateContents(getStoredItem(), getStoredCount(), getFilterItem()), crateItem);
        drop.accept(crateItem);
    }

    @Override
    protected boolean canStoreItem(ItemStack stack) {
        return stack.canFitInsideContainerItems() && super.canStoreItem(stack);
    }
}
