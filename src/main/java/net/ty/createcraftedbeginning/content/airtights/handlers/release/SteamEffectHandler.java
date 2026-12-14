package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record SteamEffectHandler(int durationTicks, int amplifier) implements GasReleaseHandler {
    @Override
    public void apply(GasReleaseContext context) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class)) {
            entity.addEffect(new MobEffectInstance(CCBMobEffects.STEAM_SCALD, durationTicks, amplifier));
        }
    }
}
