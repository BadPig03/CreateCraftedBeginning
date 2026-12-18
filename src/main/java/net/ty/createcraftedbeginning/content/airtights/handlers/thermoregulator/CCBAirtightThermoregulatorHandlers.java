package net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator;

import com.simibubi.create.AllBlocks;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.thermoregulatorhandlers.AirtightThermoregulatorHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator.contents.BlazeBurnerThermoregulatorHandler;
import net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator.contents.BreezeCoolerThermoregulatorHandler;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBAirtightThermoregulatorHandlers {
    public static void register() {
        AirtightThermoregulatorHandlers.register(AllBlocks.BLAZE_BURNER.get(), new BlazeBurnerThermoregulatorHandler());
        AirtightThermoregulatorHandlers.register(CCBBlocks.MAGMA_CUBE_BURNER.get(), new BlazeBurnerThermoregulatorHandler());
        AirtightThermoregulatorHandlers.register(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get(), new BlazeBurnerThermoregulatorHandler());
        AirtightThermoregulatorHandlers.register(CCBBlocks.BREEZE_COOLER_BLOCK.get(), new BreezeCoolerThermoregulatorHandler());
    }
}
