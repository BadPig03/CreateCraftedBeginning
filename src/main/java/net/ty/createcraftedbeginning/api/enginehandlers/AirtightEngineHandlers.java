package net.ty.createcraftedbeginning.api.enginehandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightEngineHandlers {
    public static final double MAX_WORK_FACTOR = 32;
    private static final Map<Gas, AirtightEngineHandler> HANDLERS = new HashMap<>();

    private AirtightEngineHandlers() {
    }

    public static AirtightEngineHandler resolve(GasStack gasStack) throws IllegalArgumentException {
        return resolve(gasStack.getGasType());
    }

    /**
     * Selects fuel parameters by gas type alone, regardless of pressure, amount or stack components.
     * A gas with no fuel registration returns {@link DefaultEngineHandler#INSTANCE}: its work factor
     * and maximum level are both zero, so it cannot power the engine.
     *
     * @throws IllegalArgumentException if the gas is empty
     */
    public static AirtightEngineHandler resolve(Gas gasType) throws IllegalArgumentException {
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Airtight engine handler resolution requires a non-empty gas.");
        }

        AirtightEngineHandler handler = HANDLERS.get(gasType);
        if (handler == null) {
            return DefaultEngineHandler.INSTANCE;
        }

        return handler;
    }

    public static void register(ResourceLocation location, double workFactor) {
        register(location, workFactor, AirtightEngineHandler.MAX_LEVEL);
    }

    /**
     * Registers a gas as engine fuel. The work factor must be finite, greater than zero and at most
     * {@value #MAX_WORK_FACTOR}. The maximum level ranges from 1 to {@value AirtightEngineHandler#MAX_LEVEL},
     * inclusive; omitting it selects the upper limit. An unknown or empty gas, a duplicate registration
     * or an invalid value logs an error and leaves the registry unchanged.
     */
    public static void register(ResourceLocation location, double workFactor, int maxLevel) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            CCBAPI.LOGGER.error("Failed to register airtight engine handler: gas '{}' does not exist.", location);
            return;
        }

        if (HANDLERS.containsKey(gasType)) {
            CCBAPI.LOGGER.error("Failed to register airtight engine handler for gas '{}': a handler is already registered.", location);
            return;
        }

        if (!GasConsumptionMath.isFinite(workFactor) || workFactor <= 0 || workFactor > MAX_WORK_FACTOR) {
            CCBAPI.LOGGER.error("Failed to register airtight engine handler for gas '{}': work factor must be finite and in (0, {}], got {}.", location, MAX_WORK_FACTOR, workFactor);
            return;
        }

        if (maxLevel < 1 || maxLevel > AirtightEngineHandler.MAX_LEVEL) {
            CCBAPI.LOGGER.error("Failed to register airtight engine handler for gas '{}': maximum level must be in [1, {}], got {}.", location, AirtightEngineHandler.MAX_LEVEL, maxLevel);
            return;
        }

        HANDLERS.put(gasType, new FuelValue(workFactor, maxLevel));
    }

    private record FuelValue(double workFactor, int maxLevel) implements AirtightEngineHandler {
        @Override
        public double getWorkFactor() {
            return workFactor;
        }

        @Override
        public int getMaxLevel() {
            return maxLevel;
        }
    }
}
