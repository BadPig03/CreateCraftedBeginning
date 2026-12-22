package net.ty.createcraftedbeginning.content.crates;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record CrateContents(ItemStack content, int count, ItemStack filterItem) {
    static final CrateContents EMPTY = new CrateContents(ItemStack.EMPTY, 0, ItemStack.EMPTY);
    public static final Codec<CrateContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(ItemStack.OPTIONAL_CODEC.fieldOf("content").forGetter(CrateContents::content), ExtraCodecs.NON_NEGATIVE_INT.fieldOf("count").forGetter(CrateContents::count), ItemStack.OPTIONAL_CODEC.fieldOf("filterItem").forGetter(CrateContents::filterItem)).apply(instance, CrateContents::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, CrateContents> STREAM_CODEC = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, CrateContents::content, ByteBufCodecs.VAR_INT, CrateContents::count, ItemStack.OPTIONAL_STREAM_CODEC, CrateContents::filterItem, CrateContents::new);

    public CrateContents {
        if (content.isEmpty() || count <= 0) {
            content = ItemStack.EMPTY;
            count = 0;
        }
        else {
            content = content.copyWithCount(1);
        }
        filterItem = filterItem.isEmpty() ? ItemStack.EMPTY : filterItem.copyWithCount(1);
    }

    @Override
    public ItemStack content() {
        if (content.isEmpty()) {
            return ItemStack.EMPTY;
        }

        return content.copy();
    }

    @Override
    public ItemStack filterItem() {
        if (filterItem.isEmpty()) {
            return ItemStack.EMPTY;
        }

        return filterItem.copy();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof CrateContents(ItemStack otherContent, int otherCount, ItemStack otherFilter) && ItemStack.matches(content, otherContent) && count == otherCount && ItemStack.matches(filterItem, otherFilter);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ItemStack.hashItemAndComponents(content), count, ItemStack.hashItemAndComponents(filterItem));
    }

    public CrateContents afterInsertion(ItemStack inserted, int amount) {
        return new CrateContents(inserted, count + amount, filterItem);
    }

    public CrateContents afterExtraction(int amount) {
        return new CrateContents(content, count - amount, filterItem);
    }

    boolean hasData() {
        return count > 0 || !filterItem.isEmpty();
    }
}
