package net.ty.createcraftedbeginning.gas.storage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface GasStorageOwner {
    static @Nullable BlockEntity find(@Nullable BlockEntity entity) {
        if (entity == null || entity.isRemoved()) {
            return null;
        }

        if (entity instanceof GasStorageOwner source) {
            return source.getGasStorageOwner();
        }

        return entity;
    }

    @Nullable BlockEntity getGasStorageOwner();
}
