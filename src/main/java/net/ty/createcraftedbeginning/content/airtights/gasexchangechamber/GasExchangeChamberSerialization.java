package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberWait.PressureWarning;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.foundation.NbtValues;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberSerialization {
    private static final String COMPOUND_KEY_PRESSURE_WARNING = "PressureWarning";
    private static final String COMPOUND_KEY_EXTENSION = "NozzleExtension";
    private static final String COMPOUND_KEY_FILTER_LOCKED = "FilterLocked";

    private final GasExchangeChamberBlockEntity chamber;
    private final GasExchangeChamberOperationState operation;
    private final FilterMeshSlot filter;
    private final GasExchangeChamberVisualState visual;
    private final GasExchangeChamberDisplay display;

    GasExchangeChamberSerialization(GasExchangeChamberBlockEntity chamber, GasExchangeChamberOperationState operation, FilterMeshSlot filter, GasExchangeChamberVisualState visual, GasExchangeChamberDisplay display) {
        this.chamber = chamber;
        this.operation = operation;
        this.filter = filter;
        this.visual = visual;
        this.display = display;
    }

    void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        filter.writeInstalledFilter(compoundTag, provider);
        if (clientPacket || chamber.isVirtual()) {
            compoundTag.putInt(GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS, operation.getProcessingTicks());
            compoundTag.putInt(GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_CYCLE, operation.getProcessingCycle());
            compoundTag.putInt(COMPOUND_KEY_EXTENSION, operation.getExtension());
            compoundTag.putBoolean(COMPOUND_KEY_FILTER_LOCKED, operation.isRunning());
        }
        if (clientPacket) {
            compoundTag.putString(COMPOUND_KEY_PRESSURE_WARNING, display.getPressureWarning().name());
        }
        visual.writeCloud(compoundTag, clientPacket);
    }

    void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        boolean virtual = chamber.isVirtual();
        if ((clientPacket || virtual) && compoundTag.contains(GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS)) {
            int processingTicks = NbtValues.getIntOrDefault(compoundTag, GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS, operation.getProcessingTicks());
            int processingCycle = NbtValues.getIntOrDefault(compoundTag, GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_CYCLE, operation.getProcessingCycle());
            operation.loadProcessingState(processingTicks, processingCycle, compoundTag.getInt(COMPOUND_KEY_EXTENSION), clientPacket && !virtual);
        }

        filter.readInstalledFilter(compoundTag, provider);
        if (clientPacket) {
            display.setPressureWarning(switch (compoundTag.getString(COMPOUND_KEY_PRESSURE_WARNING)) {
                case "INJECTION_LOW" -> PressureWarning.INJECTION_LOW;
                case "INJECTION_HIGH" -> PressureWarning.INJECTION_HIGH;
                case "EXTRACTION_HIGH" -> PressureWarning.EXTRACTION_HIGH;
                default -> PressureWarning.NONE;
            });
            chamber.setClientFilterLocked(compoundTag.getBoolean(COMPOUND_KEY_FILTER_LOCKED));
        }
        else if (!virtual) {
            operation.clearTransientOperation();
            chamber.scheduleTargetCheck();
        }
        visual.readCloud(compoundTag, clientPacket, display);
    }
}
