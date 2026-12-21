package net.ty.createcraftedbeginning.api.armorhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Predicate;

/**
 * Overrides selected parts of a registered armor handler. Supply at least one override.
 * Omitted slots and optional fields left {@code null} still call the previous handler.
 *
 * @param consumption replacement cost multipliers for head, chest, legs or feet; use an empty map to keep all slot costs
 * @param elytraRocketDuration replacement rocket duration (0–{@value AirtightArmorsHandler#MAX_ELYTRA_ROCKET_DURATION}); zero disables powered boosts
 * @param canCureEffect replacement effect test, not an additional condition on the previous test
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightArmorsHandlerPatch(Map<EquipmentSlot, Float> consumption, @Nullable Integer elytraRocketDuration, @Nullable Predicate<MobEffectInstance> canCureEffect) {
    public AirtightArmorsHandlerPatch {
        consumption = Map.copyOf(consumption);
        if (consumption.isEmpty() && elytraRocketDuration == null && canCureEffect == null) {
            throw new IllegalArgumentException("An airtight armor handler patch must change at least one field.");
        }

        for (Entry<EquipmentSlot, Float> entry : consumption.entrySet()) {
            EquipmentSlot slot = entry.getKey();
            if (slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST && slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET) {
                throw new IllegalArgumentException("Airtight armor consumption cannot be configured for slot '" + slot + "'.");
            }
            if (!GasConsumptionMath.isNonNegativeFinite(entry.getValue())) {
                throw new IllegalArgumentException("Airtight armor consumption for slot '" + slot + "' must be finite and non-negative, got " + entry.getValue() + '.');
            }
        }
        if (elytraRocketDuration != null && (elytraRocketDuration < 0 || elytraRocketDuration > AirtightArmorsHandler.MAX_ELYTRA_ROCKET_DURATION)) {
            throw new IllegalArgumentException("Airtight armor rocket flight duration must be between 0 and " + AirtightArmorsHandler.MAX_ELYTRA_ROCKET_DURATION + ", got " + elytraRocketDuration + '.');
        }
    }

    AirtightArmorsHandler applyTo(AirtightArmorsHandler original) {
        return new AirtightArmorsHandler() {
            @Override
            public boolean canCureEffect(MobEffectInstance effectInstance) {
                if (canCureEffect == null) {
                    return original.canCureEffect(effectInstance);
                }

                return canCureEffect.test(effectInstance);
            }

            @Override
            public float getConsumptionMultiplier(EquipmentSlot slot) {
                Float multiplier = consumption.get(slot);
                if (multiplier == null) {
                    return original.getConsumptionMultiplier(slot);
                }

                return multiplier;
            }

            @Override
            public int getElytraRocketDuration() {
                if (elytraRocketDuration == null) {
                    return original.getElytraRocketDuration();
                }

                return elytraRocketDuration;
            }
        };
    }
}
