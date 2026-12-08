package net.ty.createcraftedbeginning.api.gasreleasehandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface GasReleaseHandler {
    /**
     * Returns the positive gas threshold in GU (default: {@value GasUnits#GU_PER_KGU} GU).
     * A one-shot release triggers the effect once if it reaches the threshold, regardless of excess gas.
     * A continuous outlet carries the remainder forward until the gas type, data components or pressure profile changes.
     */
    default long getEffectInterval(GasStack gas) {
        return GasUnits.GU_PER_KGU;
    }

    /**
     * Sets the cooldown in ticks for continuous effects. An outlet can trigger at most once per tick.
     * Values above one also use the outlet's persistent cooldown, shared across gas and pressure changes.
     * A value of one ignores that additional cooldown. A blocked attempt keeps only the gas remainder;
     * crossed thresholds do not queue effects. The cooldown must be positive.
     */
    default int getEffectCooldown(GasStack gas) {
        return 1;
    }

    /** Controls only the release outline. Hiding it does not suppress effects, push or sound. */
    default boolean shouldShowOutline() {
        return true;
    }

    /**
     * Applies the effect when due. The context contains only the current release: if 600 GU followed by
     * 400 GU triggers a 1000 GU threshold, {@link GasReleaseContext#gasAmount()} reports 400 GU.
     */
    default void apply(GasReleaseContext context) {
    }
}
