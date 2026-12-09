package net.ty.createcraftedbeginning.content.airtights.handlers.release.ethereal;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class EtherealAirEffectHandler implements GasReleaseHandler {
    private static final int EFFECT_DURATION_TICKS = 40;

    private final Holder<MobEffect> effect;
    private final int amplifier;

    public EtherealAirEffectHandler() {
        this(MobEffects.SLOW_FALLING, 0);
    }

    EtherealAirEffectHandler(Holder<MobEffect> effect, int amplifier) {
        this.effect = effect;
        this.amplifier = amplifier;
    }

    @Override
    public void apply(GasReleaseContext context) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class)) {
            entity.addEffect(new MobEffectInstance(effect, EFFECT_DURATION_TICKS, amplifier));
        }
    }
}
