package net.ty.createcraftedbeginning.content.airtights.handlers.thermoregulator.contents;

import com.simibubi.create.AllTags.AllBlockTags;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.thermoregulatorhandlers.AirtightThermoregulatorHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CreateHeatSourceHandler implements AirtightThermoregulatorHandler {
    private static final int SUPERHEATED_BOILER_LEVEL = 2;
    private static final AirtightThermoregulatorHandler BLAZE_BURNER = new BlazeBurnerThermoregulatorHandler();
    private static final AirtightThermoregulatorHandler PASSIVE = new PassiveBoilerHeatersThermoregulatorHandler();

    @Override
    public float getHeat(Level level, BlockPos pos, BlockState state) {
        BoilerHeater heater = BoilerHeater.REGISTRY.get(state);
        boolean passiveTag = state.is(AllBlockTags.PASSIVE_BOILER_HEATERS.tag);
        if (heater == null || (heater == BoilerHeater.PASSIVE && passiveTag)) {
            if (passiveTag && !state.hasProperty(BlazeBurnerBlock.HEAT_LEVEL)) {
                return PASSIVE.getHeat(level, pos, state);
            }

            return BLAZE_BURNER.getHeat(level, pos, state);
        }

        float heat = heater.getHeat(level, pos, state);
        if (heat == BoilerHeater.PASSIVE_HEAT) {
            return PASSIVE.getHeat(level, pos, state);
        }

        if (!Float.isFinite(heat) || heat < 1) {
            return NONE;
        }

        if (heat >= SUPERHEATED_BOILER_LEVEL) {
            return SUPERHEATED;
        }

        return HEATED;
    }
}
