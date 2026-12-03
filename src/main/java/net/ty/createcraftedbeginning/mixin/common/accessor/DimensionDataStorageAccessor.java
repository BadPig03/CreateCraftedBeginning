package net.ty.createcraftedbeginning.mixin.common.accessor;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.File;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(DimensionDataStorage.class)
public interface DimensionDataStorageAccessor {
    @Invoker("getDataFile")
    File ccb$getDataFile(String name);
}
