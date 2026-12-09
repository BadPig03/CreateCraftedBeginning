package net.ty.createcraftedbeginning.content.airtights.handlers.release.steam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.registry.CCBMobEffects;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SteamEffectHandler implements GasReleaseHandler {
    private final int durationTicks;
    private final int amplifier;

    public SteamEffectHandler() {
        this(40, 0);
    }

    SteamEffectHandler(int durationTicks, int amplifier) {
        this.durationTicks = durationTicks;
        this.amplifier = amplifier;
    }

    @Override
    public void apply(GasReleaseContext context) {
        for (LivingEntity entity : context.findEntities(LivingEntity.class)) {
            entity.addEffect(new MobEffectInstance(CCBMobEffects.STEAM_SCALD, durationTicks, amplifier));
        }
    }
}
