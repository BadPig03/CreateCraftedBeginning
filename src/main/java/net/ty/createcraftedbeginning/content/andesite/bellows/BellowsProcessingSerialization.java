package net.ty.createcraftedbeginning.content.andesite.bellows;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BellowsProcessingSerialization {
    private static final String COMPOUND_KEY_INPUT = "BellowsInput";
    private static final String COMPOUND_KEY_TICKS = "BellowsTicks";
    private static final String COMPOUND_KEY_WORKING = "BellowsWorking";
    private static final String COMPOUND_KEY_ANIMATION_STEP = "BellowsAnimationStep";

    private BellowsProcessingSerialization() {
    }

    static void writeSavedJob(CompoundTag compoundTag, Provider provider, ItemStack input, int progress, BellowsStroke stroke) {
        if (input.isEmpty()) {
            return;
        }

        compoundTag.put(COMPOUND_KEY_INPUT, input.save(provider));
        compoundTag.putInt(COMPOUND_KEY_TICKS, progress);
        stroke.write(compoundTag);
    }

    static int readProgress(CompoundTag compoundTag) {
        return compoundTag.getInt(COMPOUND_KEY_TICKS);
    }

    static ItemStack readSavedInput(CompoundTag compoundTag, Provider provider) {
        return ItemStack.parseOptional(provider, compoundTag.getCompound(COMPOUND_KEY_INPUT));
    }

    static void writeClientUpdate(CompoundTag compoundTag, boolean working, int progress, int animationStep, BellowsStroke stroke) {
        compoundTag.putBoolean(COMPOUND_KEY_WORKING, working);
        compoundTag.putInt(COMPOUND_KEY_TICKS, progress);
        compoundTag.putInt(COMPOUND_KEY_ANIMATION_STEP, animationStep);
        stroke.write(compoundTag);
    }

    static ClientUpdate readClientUpdate(CompoundTag compoundTag) {
        return new ClientUpdate(readProgress(compoundTag), compoundTag.getBoolean(COMPOUND_KEY_WORKING), compoundTag.getInt(COMPOUND_KEY_ANIMATION_STEP));
    }

    record ClientUpdate(int progress, boolean working, int animationStep) {
    }
}
