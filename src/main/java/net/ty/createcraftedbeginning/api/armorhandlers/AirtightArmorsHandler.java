package net.ty.createcraftedbeginning.api.armorhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AirtightArmorsHandler {
    int MAX_ELYTRA_ROCKET_DURATION = 255;

    /** Tests whether the helmet's Negative Effect Protection Upgrade can block this effect instance. The test must not change the effect. */
    boolean canCureEffect(MobEffectInstance effectInstance);

    /**
     * Scales the base gas cost for the head, chest, legs or feet slot. The multiplier must be finite and
     * non-negative; zero reduces the gas cost to zero.
     */
    float getConsumptionMultiplier(EquipmentSlot slot);

    /** Vanilla flight duration (1–{@value #MAX_ELYTRA_ROCKET_DURATION}); zero disables powered boosts without disabling gliding. */
    default int getElytraRocketDuration() {
        return 1;
    }
}
