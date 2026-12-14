package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandlers;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBGasReleaseHandlers {
    private static final int ZOMBIFICATION_TICKS = 300;

    private CCBGasReleaseHandlers() {
    }

    public static void register() {
        GasReleaseHandlers.register(CCBGases.POTION_GAS.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new PotionGasEffectHandler());

        registerPair(CCBGases.NATURAL_AIR.get(), new NaturalAirEffectHandler(ZOMBIFICATION_TICKS / 4, false), new NaturalAirEffectHandler(ZOMBIFICATION_TICKS / 2, false));
        registerPair(CCBGases.ENERGIZED_NATURAL_AIR.get(), new NaturalAirEffectHandler(ZOMBIFICATION_TICKS / 2, false), new NaturalAirEffectHandler(ZOMBIFICATION_TICKS, true));

        registerPair(CCBGases.ULTRAWARM_AIR.get(), new UltrawarmAirEffectHandler(5), new UltrawarmAirEffectHandler(10));
        registerPair(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), new UltrawarmAirEffectHandler(10), new UltrawarmAirEffectHandler(20));

        registerPair(CCBGases.ETHEREAL_AIR.get(), new EtherealAirEffectHandler(MobEffects.SLOW_FALLING, 0), new EtherealAirEffectHandler(MobEffects.LEVITATION, 0));
        registerPair(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), new EtherealAirEffectHandler(MobEffects.LEVITATION, 0), new EtherealAirEffectHandler(MobEffects.LEVITATION, 1));

        registerPair(CCBGases.MOIST_AIR.get(), new MoistAirEffectHandler(1), new MoistAirEffectHandler(4));
        registerPair(CCBGases.SPORE_AIR.get(), new SporeAirEffectHandler(entity -> entity.isAlive() && entity.getType() == EntityType.COW), new SporeAirEffectHandler(LivingEntity::isAlive));
        registerPair(CCBGases.SCULK_AIR.get(), new SculkAirEffectHandler(GameEvent.RESONATE_5), new SculkAirEffectHandler(GameEvent.RESONATE_10));
        registerPair(CCBGases.STEAM.get(), new SteamEffectHandler(40, 0), new SteamEffectHandler(80, 1));

        GasReleaseHandlers.register(CCBGases.CREATIVE_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new GasReleaseHandler() {});
    }

    private static void registerPair(Gas gas, GasReleaseHandler normal, GasReleaseHandler highPressure) {
        ResourceLocation id = gas.getResourceLocation();
        GasReleaseHandlers.register(id, GameplayPressureProfiles.NORMAL, normal);
        GasReleaseHandlers.register(id, GameplayPressureProfiles.HIGH_PRESSURE, highPressure);
    }
}
