package net.ty.createcraftedbeginning.api.blockgasinjectionhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface BlockGasInjectionHandler {
    /** Computes a single replacement without changing the world. Returning null or the input state prevents injection. */
    @Nullable BlockState apply(BlockState state);
}
