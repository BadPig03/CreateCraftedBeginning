package net.ty.createcraftedbeginning.api.armhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Supplies extend-arm stats at registration time. Changing the handler's values later does not change the registered stats.
 * Gas consumption is a multiplier on the base cost per powered action. Block and entity interaction ranges are bonuses
 * in blocks; knockback is added to the attack knockback attribute. All four values must be finite and non-negative.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AirtightArmHandler {
    float getGasConsumptionMultiplier();

    float getIncreasedBlockInteractionRange();

    float getIncreasedEntityInteractionRange();

    float getIncreasedKnockback();
}
