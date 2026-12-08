package net.ty.createcraftedbeginning.api.armorhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AirtightArmorsHandler {
    /** Tests whether the helmet's effect protection can counter this effect instance. The test must not change the effect. */
    boolean canCureEffect(MobEffectInstance effectInstance);

    /**
     * Scales the base gas cost for the head, chest, legs or feet slot. The multiplier must be finite and
     * non-negative; zero reduces the gas cost to zero.
     */
    float getConsumptionMultiplier(EquipmentSlot slot);

    /**
     * Scales elytra boost strength, not its gas cost. The multiplier must be finite and non-negative;
     * zero prevents this gas from powering a boost.
     */
    float getMultiplierForBoostingElytra();
}
