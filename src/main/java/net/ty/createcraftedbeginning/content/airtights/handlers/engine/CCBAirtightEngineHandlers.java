package net.ty.createcraftedbeginning.content.airtights.handlers.engine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.enginehandlers.AirtightEngineHandler;
import net.ty.createcraftedbeginning.api.enginehandlers.AirtightEngineHandlers;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletIntegration;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBAirtightEngineHandlers {
    public static void register() {
        AirtightEngineHandlers.register(CCBGases.NATURAL_AIR.get().getResourceLocation(), 1.0, 4);
        AirtightEngineHandlers.register(CCBGases.ULTRAWARM_AIR.get().getResourceLocation(), 1.5, 6);
        AirtightEngineHandlers.register(CCBGases.ETHEREAL_AIR.get().getResourceLocation(), 2.0, 8);
        AirtightEngineHandlers.register(CCBGases.MOIST_AIR.get().getResourceLocation(), 1.0, 4);
        AirtightEngineHandlers.register(CCBGases.SPORE_AIR.get().getResourceLocation(), 1.0, 4);
        AirtightEngineHandlers.register(CCBGases.SCULK_AIR.get().getResourceLocation(), 1.0, 4);

        double steamWorkFactor = (double) AirtightEngineHandler.WORK_PER_LEVEL_PER_TICK / BoilerSteamOutletIntegration.FULL_LOAD_STEAM_PER_TICK;
        AirtightEngineHandlers.register(CCBGases.STEAM.get().getResourceLocation(), steamWorkFactor, 8);
        AirtightEngineHandlers.register(CCBGases.CREATIVE_AIR.get().getResourceLocation(), 32.0, 8);
    }
}
