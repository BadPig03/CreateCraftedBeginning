package net.ty.createcraftedbeginning.content.airtights.handlers.turbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.turbinehandlers.AirtightTurbineHandler;
import net.ty.createcraftedbeginning.api.turbinehandlers.AirtightTurbineHandlers;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBAirtightTurbineHandlers {
    public static void register() {
        AirtightTurbineHandlers.register(CCBGases.NATURAL_AIR.get().getResourceLocation(), 1, 4);
        AirtightTurbineHandlers.register(CCBGases.ENERGIZED_NATURAL_AIR.get().getResourceLocation(), 2, 8);

        AirtightTurbineHandlers.register(CCBGases.ULTRAWARM_AIR.get().getResourceLocation(), 1.5F, 6);
        AirtightTurbineHandlers.register(CCBGases.ENERGIZED_ULTRAWARM_AIR.get().getResourceLocation(), 3, 12);

        AirtightTurbineHandlers.register(CCBGases.ETHEREAL_AIR.get().getResourceLocation(), 2, 8);
        AirtightTurbineHandlers.register(CCBGases.ENERGIZED_ETHEREAL_AIR.get().getResourceLocation(), 4, 16);

        AirtightTurbineHandlers.register(CCBGases.MOIST_AIR.get().getResourceLocation(), 1, 4);

        AirtightTurbineHandlers.register(CCBGases.SPORE_AIR.get().getResourceLocation(), 1, 4);

        AirtightTurbineHandlers.register(CCBGases.SCULK_AIR.get().getResourceLocation(), 1, 4);

        AirtightTurbineHandlers.register(CCBGases.STEAM.get().getResourceLocation(), SteamCurve.INSTANCE);

        AirtightTurbineHandlers.register(CCBGases.CREATIVE_AIR.get().getResourceLocation(), 16, 16);
    }

    private enum SteamCurve implements AirtightTurbineHandler {
        INSTANCE;

        @Override
        public float getBaseLevel() {
            return 0;
        }

        @Override
        public float getMaxLevel() {
            return 4;
        }

        @Override
        public float getLevel(long sourcePressurePa) {
            if (sourcePressurePa <= BASE_PRESSURE_PA) {
                return 0;
            }

            return Math.min(getMaxLevel(), Math.floorDiv(sourcePressurePa, BASE_PRESSURE_PA));
        }
    }
}
