package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.SharedConstants;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record UltrawarmAirEffectHandler(int immunitySeconds) implements GasReleaseHandler {
    @Override
    public void apply(GasReleaseContext context) {
        Level level = context.level();
        List<LivingEntity> entities = context.findEntities(LivingEntity.class);
        for (LivingEntity entity : entities) {
            if (entity instanceof AbstractPiglin || entity instanceof Hoglin) {
                MobEffectInstance effect = entity.getEffect(CCBMobEffects.ZOMBIFICATION_IMMUNITY);
                if (effect != null && effect.getDuration() > 1) {
                    continue;
                }

                entity.addEffect(new MobEffectInstance(CCBMobEffects.ZOMBIFICATION_IMMUNITY, SharedConstants.TICKS_PER_SECOND * immunitySeconds, 0, true, true), null);
                continue;
            }

            if (!(entity instanceof SnowGolem golem)) {
                continue;
            }

            golem.hurt(level.damageSources().onFire(), golem.getHealth());
        }
    }
}
