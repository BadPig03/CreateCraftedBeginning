package net.ty.createcraftedbeginning.content.airtights.handlers.release.ethereal;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class EnergizedEtherealAirEffectHandler extends EtherealAirEffectHandler {
    public EnergizedEtherealAirEffectHandler() {
        super(MobEffects.LEVITATION, 0);
    }
}
