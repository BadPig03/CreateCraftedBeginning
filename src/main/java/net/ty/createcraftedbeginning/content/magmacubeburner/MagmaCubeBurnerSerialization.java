package net.ty.createcraftedbeginning.content.magmacubeburner;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class MagmaCubeBurnerSerialization {
    private static final String COMPOUND_KEY_GOGGLES = "Goggles";
    private static final String COMPOUND_KEY_FLUID = "Fuel";

    private MagmaCubeBurnerSerialization() {
    }

    public static boolean readContraptionGoggles(CompoundTag tag) {
        return NbtValues.getBooleanOrDefault(tag, COMPOUND_KEY_GOGGLES, false);
    }

    static void write(CompoundTag tag, Provider provider, MagmaCubeBurnerTimes times, boolean goggles, MagmaCubeBurnerTank tank) {
        times.write(tag);
        tag.putBoolean(COMPOUND_KEY_GOGGLES, goggles);
        tag.put(COMPOUND_KEY_FLUID, tank.getFluid().saveOptional(provider));
    }

    static boolean read(CompoundTag tag, Provider provider, MagmaCubeBurnerTimes times, MagmaCubeBurnerTank tank) {
        times.read(tag);
        boolean goggles = tag.getBoolean(COMPOUND_KEY_GOGGLES);
        tank.setFluid(FluidStack.parseOptional(provider, tag.getCompound(COMPOUND_KEY_FLUID)));
        return goggles;
    }
}
