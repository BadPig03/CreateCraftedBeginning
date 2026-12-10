package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.serialization.MapCodec;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureStack {
    private static final String COMPOUND_KEY_ITEM = "Item";
    private static final MapCodec<ItemStack> STACK = ItemStack.CODEC.fieldOf(COMPOUND_KEY_ITEM);

    private AmethystCaptureStack() {
    }

    static ItemStack read(CustomData data, Provider registries) {
        return data.read(registries.createSerializationContext(NbtOps.INSTANCE), STACK).result().orElse(ItemStack.EMPTY);
    }

    static CustomData replace(CustomData data, Provider registries, ItemStack result) {
        return data.update(tag -> tag.put(COMPOUND_KEY_ITEM, result.save(registries)));
    }
}
