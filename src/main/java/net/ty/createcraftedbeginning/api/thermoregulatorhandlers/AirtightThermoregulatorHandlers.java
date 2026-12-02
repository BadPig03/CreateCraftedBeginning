package net.ty.createcraftedbeginning.api.thermoregulatorhandlers;

import com.simibubi.create.AllTags.AllBlockTags;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator.contents.BlazeBurnerThermoregulatorHandler;
import net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator.contents.PassiveBoilerHeatersThermoregulatorHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightThermoregulatorHandlers {
    private static final AirtightThermoregulatorHandler BLAZE_BURNER = new BlazeBurnerThermoregulatorHandler();
    private static final AirtightThermoregulatorHandler PASSIVE = new PassiveBoilerHeatersThermoregulatorHandler();
    private static final AirtightThermoregulatorHandler DEFAULT = new DefaultThermoregulatorHandler();
    private AirtightThermoregulatorHandlers() {
    }

    public static AirtightThermoregulatorHandler resolve(Block block) {
        AirtightThermoregulatorHandler thermoregulatorHandler = AirtightThermoregulatorHandler.REGISTRY.get(block);
        if (thermoregulatorHandler != null) {
            return thermoregulatorHandler;
        }

        // Keep explicit registrations and custom providers ahead of built-in fallbacks.
        // Independent addon heaters can share Create's heat property without extending
        // BlazeBurnerBlock. Check it before the passive tag so heat levels are retained.
        if (block.defaultBlockState().hasProperty(BlazeBurnerBlock.HEAT_LEVEL)) {
            return BLAZE_BURNER;
        }
        if (block.defaultBlockState().is(AllBlockTags.PASSIVE_BOILER_HEATERS.tag)) {
            return PASSIVE;
        }
        return DEFAULT;
    }

    public static void register(Block block, AirtightThermoregulatorHandler handler) {
        AirtightThermoregulatorHandler thermoregulatorHandler = AirtightThermoregulatorHandler.REGISTRY.get(block);
        if (thermoregulatorHandler != null) {
            CCBAPI.LOGGER.error("Failed to register thermoregulator handler for block '{}': a handler is already registered.", BuiltInRegistries.BLOCK.getKey(block));
            return;
        }

        AirtightThermoregulatorHandler.REGISTRY.register(block, handler);
    }
}
