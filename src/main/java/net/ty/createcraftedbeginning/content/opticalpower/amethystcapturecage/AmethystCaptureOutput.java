package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.serialization.Codec;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCaptureOutput {
    public static final Codec<AmethystCaptureOutput> CODEC = ItemStack.CODEC.listOf(1, Integer.MAX_VALUE).xmap(AmethystCaptureOutput::new, output -> output.stacks);
    private final List<ItemStack> stacks;

    private AmethystCaptureOutput(List<ItemStack> owned) {
        stacks = List.copyOf(owned);
    }

    static @Nullable AmethystCaptureOutput fromStacks(List<ItemStack> stacks) {
        if (stacks.isEmpty()) {
            return null;
        }

        return new AmethystCaptureOutput(stacks.stream().map(ItemStack::copy).toList());
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof AmethystCaptureOutput output) || stacks.size() != output.stacks.size()) {
            return false;
        }

        for (int i = 0; i < stacks.size(); i++) {
            if (ItemStack.matches(stacks.get(i), output.stacks.get(i))) {
                continue;
            }

            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 0;
        for (ItemStack stack : stacks) {
            hash = 31 * hash + ItemStack.hashItemAndComponents(stack);
        }
        return hash;
    }

    ItemStack copyFirst() {
        return stacks.getFirst().copy();
    }

    @Nullable AmethystCaptureOutput afterTaking(ItemStack remaining) {
        if (remaining.isEmpty() && stacks.size() == 1) {
            return null;
        }

        List<ItemStack> next = new ArrayList<>(stacks);
        if (remaining.isEmpty()) {
            next.removeFirst();
        }
        else {
            next.set(0, remaining.copy());
        }
        return new AmethystCaptureOutput(next);
    }
}
