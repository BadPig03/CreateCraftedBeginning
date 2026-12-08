package net.ty.createcraftedbeginning.api.weatherflares;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * A weather effect requested by a fired flare.
 *
 * @param level server level where the flare takes effect
 * @param pos effect position, not the cannon's muzzle
 * @param effect effect requested by the flare item
 * @param flareStack fired ammunition, stored as a single-item snapshot with its data components
 * @param durationRatio multiplier of the default weather duration
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record WeatherFlareContext(ServerLevel level, Vec3 pos, WeatherFlareEffect effect, ItemStack flareStack, double durationRatio) {
    public WeatherFlareContext {
        flareStack = flareStack.copyWithCount(1);
    }

    /** Returns a fresh copy; changing it affects neither the snapshot nor the original ammunition. */
    @Override
    public ItemStack flareStack() {
        return flareStack.copy();
    }

    /** Returns the duration in ticks: {@value WeatherFlare#DEFAULT_DURATION} times the duration ratio, rounded up. */
    public int durationTicks() {
        return Mth.ceil(WeatherFlare.DEFAULT_DURATION * durationRatio);
    }
}
