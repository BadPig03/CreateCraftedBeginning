package net.ty.createcraftedbeginning.api.weatherflares;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class WeatherFlareQueries {
    /** Accepts a nonempty stack whose item implements {@link WeatherFlare}; an item tag alone does not qualify it. */
    public static boolean isValidFlare(ItemStack flare) {
        return !flare.isEmpty() && flare.getItem() instanceof WeatherFlare;
    }
}
