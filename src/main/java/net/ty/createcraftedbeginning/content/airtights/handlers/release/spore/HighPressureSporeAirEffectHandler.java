package net.ty.createcraftedbeginning.content.airtights.handlers.release.spore;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class HighPressureSporeAirEffectHandler extends SporeAirEffectHandler {
    public HighPressureSporeAirEffectHandler() {
        super(LivingEntity::isAlive);
    }
}
