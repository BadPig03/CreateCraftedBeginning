package net.ty.createcraftedbeginning.gas.visual;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.gas.storage.GasStorageOwner;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface GasStorageObservationSource extends GasStorageOwner {
    static Set<GasHandler> handlers(Level level, BlockPos pos, BlockEntity observed) {
        Set<GasHandler> handlers = new HashSet<>();
        GasStorageObservationSource source = observed instanceof GasStorageObservationSource observation ? observation : null;
        if (source == null || source.includeGasStorageCapabilities()) {
            for (Direction direction : Iterate.directions) {
                GasHandler handler = level.getCapability(GasCapabilities.BLOCK, pos, direction);
                if (handler == null) {
                    continue;
                }

                handlers.add(handler);
            }
        }

        if (source == null) {
            return handlers;
        }

        handlers.addAll(source.getAdditionalObservedGasHandlers());
        return handlers;
    }

    default boolean includeGasStorageCapabilities() {
        return true;
    }

    default List<GasHandler> getAdditionalObservedGasHandlers() {
        return List.of();
    }
}
