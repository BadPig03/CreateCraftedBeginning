package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.content.opticalpower.energy.OpticalEnergyStorage;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PhotothermalHeatState {
    private static final int UNHEATED = 0;
    public static final int HEATED = 1;
    public static final int SUPERHEATED = 2;
    static final double CAPACITY_LUMEN_SECONDS = 480;
    static final int MAX_HEAT_PROGRESS = 300;
    private static final int HEATING_THRESHOLD = 100;
    private static final double HEATED_INPUT_LM = 12;
    private static final double SUPERHEATED_INPUT_LM = 36;
    private static final int INPUT_CONFIRMATION_TICKS = 20;
    private static final int LEGACY_SUPERHEATED_EXIT_PROGRESS = 200;
    private static final int WARMING_PER_TICK = 5;
    private static final String COMPOUND_KEY_HEAT_PROGRESS = "HeatProgress";
    private static final String COMPOUND_KEY_THERMAL_LEVEL = "ThermalLevel";
    private static final String COMPOUND_KEY_OUTPUT_LEVEL = "OutputLevel";
    private static final double HEATED_COST_LUMEN_SECONDS = 0.6;
    private static final double SUPERHEATED_COST_LUMEN_SECONDS = 1.8;
    private static final double HEATED_RESERVE_LUMEN_SECONDS = 12;
    private static final double SUPERHEATED_RESERVE_LUMEN_SECONDS = 36;

    private final OpticalEnergyStorage storage = new OpticalEnergyStorage(CAPACITY_LUMEN_SECONDS);
    private int heatProgress;
    private int thermalLevel;
    private int outputLevel;
    private int heatedInputTicks;
    private int superheatedInputTicks;

    public static int targetProgressFor(double incidentFluxLm) {
        if (incidentFluxLm >= SUPERHEATED_INPUT_LM) {
            return MAX_HEAT_PROGRESS;
        }

        if (incidentFluxLm >= HEATED_INPUT_LM) {
            return HEATING_THRESHOLD;
        }

        return 0;
    }

    public void tick(int target, double incomingLumenSeconds, double availableFluxLm) {
        if (target < 0 || target > MAX_HEAT_PROGRESS || target % HEATING_THRESHOLD != 0) {
            throw new IllegalArgumentException("Thermal target must be 0, 100, 200 or 300; got " + target + '.');
        }

        storage.receive(incomingLumenSeconds);
        heatedInputTicks = availableFluxLm >= HEATED_INPUT_LM ? Math.min(INPUT_CONFIRMATION_TICKS, heatedInputTicks + 1) : 0;
        superheatedInputTicks = availableFluxLm >= SUPERHEATED_INPUT_LM ? Math.min(INPUT_CONFIRMATION_TICKS, superheatedInputTicks + 1) : 0;
        heatProgress = Math.min(target, heatProgress + WARMING_PER_TICK);
        if (heatProgress == MAX_HEAT_PROGRESS) {
            thermalLevel = SUPERHEATED;
        }
        else if (heatProgress >= HEATING_THRESHOLD) {
            thermalLevel = HEATED;
        }
        else {
            thermalLevel = UNHEATED;
        }

        if (thermalLevel == SUPERHEATED && storage.hasAtLeast(SUPERHEATED_COST_LUMEN_SECONDS) && (outputLevel == SUPERHEATED || superheatedInputTicks == INPUT_CONFIRMATION_TICKS && storage.hasAtLeast(SUPERHEATED_RESERVE_LUMEN_SECONDS))) {
            outputLevel = SUPERHEATED;
            storage.extract(SUPERHEATED_COST_LUMEN_SECONDS);
            return;
        }

        if (thermalLevel >= HEATED && storage.hasAtLeast(HEATED_COST_LUMEN_SECONDS) && (outputLevel >= HEATED || heatedInputTicks == INPUT_CONFIRMATION_TICKS && storage.hasAtLeast(HEATED_RESERVE_LUMEN_SECONDS))) {
            outputLevel = HEATED;
            storage.extract(HEATED_COST_LUMEN_SECONDS);
            return;
        }

        outputLevel = UNHEATED;
    }

    public int getHeatLevel() {
        return outputLevel;
    }

    public void write(CompoundTag compoundTag) {
        storage.write(compoundTag);
        compoundTag.putInt(COMPOUND_KEY_HEAT_PROGRESS, heatProgress);
        compoundTag.putInt(COMPOUND_KEY_THERMAL_LEVEL, thermalLevel);
        compoundTag.putInt(COMPOUND_KEY_OUTPUT_LEVEL, outputLevel);
    }

    int getThermalLevel() {
        return thermalLevel;
    }

    int getHeatProgress() {
        return heatProgress;
    }

    double getQuantityLumenSeconds() {
        return storage.getQuantityLumenSeconds();
    }

    void readSaved(CompoundTag compoundTag, BlockPos pos) {
        storage.readSaved(compoundTag, pos);
        restoreTemperature(compoundTag);
    }

    void restore(CompoundTag compoundTag, double quantityLumenSeconds) {
        storage.restoreQuantity(quantityLumenSeconds);
        restoreTemperature(compoundTag);
    }

    private void restoreTemperature(CompoundTag compoundTag) {
        heatedInputTicks = 0;
        superheatedInputTicks = 0;
        heatProgress = Math.clamp(compoundTag.getLong(COMPOUND_KEY_HEAT_PROGRESS), 0, MAX_HEAT_PROGRESS);
        thermalLevel = Math.clamp(compoundTag.getLong(COMPOUND_KEY_THERMAL_LEVEL), UNHEATED, SUPERHEATED);
        if (heatProgress == 0) {
            thermalLevel = UNHEATED;
        }
        else if (thermalLevel == SUPERHEATED && heatProgress <= LEGACY_SUPERHEATED_EXIT_PROGRESS) {
            thermalLevel = HEATED;
        }
        outputLevel = Math.clamp(compoundTag.getLong(COMPOUND_KEY_OUTPUT_LEVEL), UNHEATED, thermalLevel);
    }
}
