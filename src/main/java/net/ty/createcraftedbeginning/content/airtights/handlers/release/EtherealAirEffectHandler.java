package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record EtherealAirEffectHandler(Holder<MobEffect> effect, int amplifier) implements GasReleaseHandler {
    private static final int EFFECT_DURATION_TICKS = 40;

    @Override
    public void apply(GasReleaseContext context) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class)) {
            entity.addEffect(new MobEffectInstance(effect, EFFECT_DURATION_TICKS, amplifier));
        }
    }
}
