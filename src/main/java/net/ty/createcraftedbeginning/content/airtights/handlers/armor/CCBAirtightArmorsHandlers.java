package net.ty.createcraftedbeginning.content.airtights.handlers.armor;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandlers;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBAirtightArmorsHandlers {
    private CCBAirtightArmorsHandlers() {
    }

    public static void register() {
        AirtightArmorsHandlers.register(CCBGases.NATURAL_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(1));
        AirtightArmorsHandlers.register(CCBGases.ENERGIZED_NATURAL_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.75F));

        AirtightArmorsHandlers.register(CCBGases.ULTRAWARM_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.8F));
        AirtightArmorsHandlers.register(CCBGases.ENERGIZED_ULTRAWARM_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.8F * 0.75F));

        AirtightArmorsHandlers.register(CCBGases.ETHEREAL_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.6F));
        AirtightArmorsHandlers.register(CCBGases.ENERGIZED_ETHEREAL_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.6F * 0.75F));

        AirtightArmorsHandlers.register(CCBGases.MOIST_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(1));
        AirtightArmorsHandlers.register(CCBGases.SPORE_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(1));
        AirtightArmorsHandlers.register(CCBGases.SCULK_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(1));

        AirtightArmorsHandlers.register(CCBGases.STEAM.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.6F * 0.75F));

        AirtightArmorsHandlers.register(CCBGases.CREATIVE_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new CreativeAirArmorsHandler());
    }
}
