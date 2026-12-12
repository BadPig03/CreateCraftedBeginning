package net.ty.createcraftedbeginning.content.airtights.handlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Blocks;
import net.ty.createcraftedbeginning.api.blockgasinjectionhandlers.BlockGasInjectionHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.arm.CCBAirtightArmHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.armor.CCBAirtightArmorsHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.cannon.CCBAirtightCannonHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.drill.CCBAirtightDrillHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.engine.CCBAirtightEngineHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.release.CCBGasReleaseHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator.CCBAirtightThermoregulatorHandlers;
import net.ty.createcraftedbeginning.content.airtights.handlers.turbine.CCBAirtightTurbineHandlers;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBBuiltInAirtightHandlers {
    private CCBBuiltInAirtightHandlers() {
    }

    public static void register() {
        CCBAirtightArmHandlers.register();
        CCBAirtightArmorsHandlers.register();
        CCBAirtightCannonHandlers.register();
        CCBAirtightDrillHandlers.register();
        CCBAirtightEngineHandlers.register();
        CCBAirtightThermoregulatorHandlers.register();
        CCBAirtightTurbineHandlers.register();
        CCBGasReleaseHandlers.register();
        BlockGasInjectionHandlers.register(Blocks.AMETHYST_BLOCK, GasRecipeRequirement.of(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), 5000), Blocks.BUDDING_AMETHYST);
    }
}
