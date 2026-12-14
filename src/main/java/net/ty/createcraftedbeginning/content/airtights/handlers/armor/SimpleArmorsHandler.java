package net.ty.createcraftedbeginning.content.airtights.handlers.armor;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandler;
import net.ty.createcraftedbeginning.api.armorhandlers.DefaultArmorsHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record SimpleArmorsHandler(float consumptionMultiplier) implements AirtightArmorsHandler {
    @Override
    public boolean canCureEffect(MobEffectInstance effectInstance) {
        return DefaultArmorsHandler.INSTANCE.canCureEffect(effectInstance);
    }

    @Override
    public float getConsumptionMultiplier(EquipmentSlot slot) {
        return consumptionMultiplier;
    }
}
