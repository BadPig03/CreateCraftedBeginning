package net.ty.createcraftedbeginning.gas.storage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public interface NetworkStorageSlots extends GasStorageHandler {
    @Nullable Slot networkSlot(int index);

    interface RoutedCompartment extends GasPressureCompartment {
        boolean isFirstMatchingSlot(GasStack gas);
    }

    record Slot(BlockEntity owner, GasPressureCompartment access) {
    }
}
