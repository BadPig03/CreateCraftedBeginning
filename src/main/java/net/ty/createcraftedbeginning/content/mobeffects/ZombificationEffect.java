package net.ty.createcraftedbeginning.content.mobeffects;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class ZombificationEffect extends MobEffect {
    private static final int FROZEN_TICKS_PER_APPLICATION = 7;

    public ZombificationEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean applyEffectTick(LivingEntity livingEntity, int amplifier) {
        if (livingEntity.hasEffect(CCBMobEffects.ZOMBIFICATION_IMMUNITY) || !(livingEntity instanceof AbstractPiglin) && !(livingEntity instanceof Hoglin)) {
            return true;
        }

        livingEntity.setTicksFrozen(livingEntity.getTicksFrozen() + FROZEN_TICKS_PER_APPLICATION);
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }
}
