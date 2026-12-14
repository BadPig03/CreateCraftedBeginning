package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record SporeAirEffectHandler(Predicate<LivingEntity> targetFilter) implements GasReleaseHandler {
    private static final int INFECTION_DURATION_TICKS = 260;

    @Override
    public void apply(GasReleaseContext context) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class, targetFilter)) {
            entity.addEffect(new MobEffectInstance(CCBMobEffects.FUNGAL_INFECTION, INFECTION_DURATION_TICKS));
        }
    }
}
