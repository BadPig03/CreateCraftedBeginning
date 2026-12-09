package net.ty.createcraftedbeginning.content.airtights.handlers.release.ethereal;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class HighPressureEnergizedEtherealAirEffectHandler extends EtherealAirEffectHandler {
    public HighPressureEnergizedEtherealAirEffectHandler() {
        super(MobEffects.LEVITATION, 1);
    }
}
