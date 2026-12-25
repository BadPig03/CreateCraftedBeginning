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
        AirtightArmorsHandlers.register(CCBGases.STEAM.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new SimpleArmorsHandler(0.2f));
        AirtightArmorsHandlers.register(CCBGases.CREATIVE_AIR.get().getResourceLocation(), GameplayPressureProfiles.NORMAL, new CreativeAirArmorsHandler());
    }
}
