package net.ty.createcraftedbeginning.registry;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorageType;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBBuiltInRegistries {
    private static final Registry<MountedGasStorageType<?>> MOUNTED = new RegistryBuilder<>(CCBRegistries.MOUNTED_GAS_STORAGE_TYPE).sync(true).create();

    private CCBBuiltInRegistries() {
    }

    public static Registry<MountedGasStorageType<?>> mountedGasStorageType() {
        return MOUNTED;
    }
}
