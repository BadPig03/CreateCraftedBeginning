package net.ty.createcraftedbeginning.content.airtights.handlers.release.natural;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.platform.EntityConversionBridge;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class NaturalAirEffectHandler implements GasReleaseHandler {
    static final int ZOMBIFICATION_TICKS = 300;

    @Override
    public void apply(GasReleaseContext context) {
        applyEffects(context, ZOMBIFICATION_TICKS / 4);
    }

    protected void applyEffects(GasReleaseContext context, int conversionTicks) {
        applyEffects(context, conversionTicks, false);
    }

    void applyEffects(GasReleaseContext context, int conversionTicks, boolean reachThreshold) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class)) {
            if (!(entity instanceof AbstractPiglin || entity instanceof Hoglin) || entity.hasEffect(CCBMobEffects.ZOMBIFICATION_IMMUNITY)) {
                continue;
            }

            MobEffectInstance effect = entity.getEffect(CCBMobEffects.ZOMBIFICATION);
            if (effect == null || effect.getDuration() <= 1) {
                entity.addEffect(new MobEffectInstance(CCBMobEffects.ZOMBIFICATION, 20, 0, true, true), null);
            }
            else if (!reachThreshold) {
                continue;
            }

            if (reachThreshold) {
                EntityConversionBridge.ensureOverworldConversionProgress(entity, conversionTicks);
                continue;
            }

            EntityConversionBridge.advanceOverworldConversion(entity, conversionTicks);
        }
    }
}
