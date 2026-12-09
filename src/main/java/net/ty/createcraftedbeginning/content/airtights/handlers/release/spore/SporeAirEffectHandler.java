package net.ty.createcraftedbeginning.content.airtights.handlers.release.spore;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SporeAirEffectHandler implements GasReleaseHandler {
    private static final int INFECTION_DURATION_TICKS = 260;

    private final Predicate<LivingEntity> targetFilter;

    public SporeAirEffectHandler() {
        this(entity -> entity.isAlive() && entity.getType() == EntityType.COW);
    }

    SporeAirEffectHandler(Predicate<LivingEntity> targetFilter) {
        this.targetFilter = targetFilter;
    }

    @Override
    public void apply(GasReleaseContext context) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class, targetFilter)) {
            entity.addEffect(new MobEffectInstance(CCBMobEffects.FUNGAL_INFECTION, INFECTION_DURATION_TICKS));
        }
    }
}
