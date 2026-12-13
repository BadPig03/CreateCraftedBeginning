package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberOperationState.OperationType;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.foundation.NbtValues;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberSerialization {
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
            compoundTag.putFloat(GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS, operation.getProcessingTicks());
            compoundTag.putFloat(GasExchangeChamberOperationState.COMPOUND_KEY_PRESSURE_SPEED_MULTIPLIER, operation.getPressureSpeedMultiplier());
            compoundTag.putInt(GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_CYCLE, operation.getProcessingCycle());
            compoundTag.putBoolean(COMPOUND_KEY_FILTER_LOCKED, operation.type == OperationType.FAN_PROCESSING);
        }
        visual.writeCloud(compoundTag, clientPacket);
    }

    void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        boolean virtual = chamber.isVirtual();
        if ((clientPacket || virtual) && compoundTag.contains(GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS)) {
            float processingTicks = NbtValues.getFloatOrDefault(compoundTag, GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS, operation.getProcessingTicks());
            float pressureSpeedMultiplier = NbtValues.getFloatOrDefault(compoundTag, GasExchangeChamberOperationState.COMPOUND_KEY_PRESSURE_SPEED_MULTIPLIER, 1.0F);
            int processingCycle = NbtValues.getIntOrDefault(compoundTag, GasExchangeChamberOperationState.COMPOUND_KEY_PROCESSING_CYCLE, operation.getProcessingCycle());
            operation.loadProcessingState(processingTicks, pressureSpeedMultiplier, processingCycle, clientPacket && !virtual);
        }

        filter.readInstalledFilter(compoundTag, provider);
        if (clientPacket) {
            chamber.setClientFilterLocked(compoundTag.getBoolean(COMPOUND_KEY_FILTER_LOCKED));
        }
        else if (!virtual) {
            operation.clearTransientOperation();
            chamber.scheduleTargetCheck();
        }
        visual.readCloud(compoundTag, clientPacket).ifPresent(display::spawnCloud);
    }
}
