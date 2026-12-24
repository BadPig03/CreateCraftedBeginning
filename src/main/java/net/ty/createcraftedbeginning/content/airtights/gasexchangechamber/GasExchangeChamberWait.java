package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.pressure.PressureRequirement;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberWait {
    private boolean waiting;
    private PressureWarning warning = PressureWarning.NONE;

    void clear() {
        waiting = false;
        warning = PressureWarning.NONE;
    }

    boolean isWaiting() {
        return waiting;
    }

    PressureWarning getWarning() {
        return warning;
    }

    void blockExtraction() {
        waiting = true;
        warning = PressureWarning.EXTRACTION_HIGH;
    }

    void blockInjection(GasRecipeRequirement requirement, long pressurePa) {
        PressureRequirement pressure = requirement.pressure();
        if (pressure.allowsPressure(pressurePa)) {
            waiting = true;
            warning = PressureWarning.NONE;
            return;
        }

        if (waiting) {
            return;
        }

        waiting = true;
        if (pressurePa < pressure.minimumPressurePaOrVacuum()) {
            warning = PressureWarning.INJECTION_LOW;
            return;
        }

        warning = PressureWarning.INJECTION_HIGH;
    }

    enum PressureWarning {
        NONE,
        INJECTION_LOW,
        INJECTION_HIGH,
        EXTRACTION_HIGH
    }
}
