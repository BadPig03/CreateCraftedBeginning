package net.ty.createcraftedbeginning.api.weatherflares;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Reports the outcome in the weather system controlled by the handler.
 *
 * @param applied whether the handler applied the effect; if false, both storm flags must be false
 * @param clearedStorm whether rain or thunder was present before the effect and both are absent afterwards
 * @param anchoredStorm whether a thunderstorm is locked in place after the effect
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record WeatherFlareResult(boolean applied, boolean clearedStorm, boolean anchoredStorm) {
    public static final WeatherFlareResult REJECTED = new WeatherFlareResult(false, false, false);
    public static final WeatherFlareResult APPLIED = new WeatherFlareResult(true, false, false);

    public WeatherFlareResult {
        if (!applied && (clearedStorm || anchoredStorm)) {
            throw new IllegalArgumentException("Rejected weather flare results cannot grant weather outcomes.");
        }
    }
}
