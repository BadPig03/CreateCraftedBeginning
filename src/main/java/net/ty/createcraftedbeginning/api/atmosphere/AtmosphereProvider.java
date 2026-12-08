package net.ty.createcraftedbeginning.api.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gas.Gas;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.OptionalLong;

/**
 * Supplies atmospheric composition, pressure, or both. Each query is independent: override only the
 * properties this provider supplies. Use the position passed to each query; on moving structures,
 * composition and pressure may be sampled at different positions.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AtmosphereProvider {
    /**
     * Returns the gas at this position, or {@code null} to defer to the next provider.
     * Returning {@code Gas.EMPTY_GAS_HOLDER.value()} explicitly reports no gas and ends the composition lookup.
     */
    default @Nullable Gas resolveComposition(Level level, BlockPos pos) {
        return null;
    }

    /**
     * Returns a non-negative pressure in pascals, or {@link OptionalLong#empty()} to defer to the next provider.
     * Zero is a valid pressure and ends the pressure lookup.
     */
    default OptionalLong resolvePressurePa(Level level, BlockPos pos) {
        return OptionalLong.empty();
    }
}
