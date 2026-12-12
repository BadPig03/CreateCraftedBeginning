package net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberOperationState.OperationType;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.foundation.NbtValues;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasInjectionChamberSerialization {
    private static final String COMPOUND_KEY_FILTER_LOCKED = "FilterLocked";

    private final GasInjectionChamberBlockEntity chamber;
    private final GasInjectionChamberOperationState operation;
    private final FilterMeshSlot filter;
    private final GasInjectionChamberVisualState visual;
    private final GasInjectionChamberDisplay display;

    GasInjectionChamberSerialization(GasInjectionChamberBlockEntity chamber, GasInjectionChamberOperationState operation, FilterMeshSlot filter, GasInjectionChamberVisualState visual, GasInjectionChamberDisplay display) {
        this.chamber = chamber;
        this.operation = operation;
        this.filter = filter;
        this.visual = visual;
        this.display = display;
    }

    void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        filter.writeInstalledFilter(compoundTag, provider);
        if (clientPacket || chamber.isVirtual()) {
            compoundTag.putFloat(GasInjectionChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS, operation.getProcessingTicks());
            compoundTag.putFloat(GasInjectionChamberOperationState.COMPOUND_KEY_PRESSURE_SPEED_MULTIPLIER, operation.getPressureSpeedMultiplier());
            compoundTag.putInt(GasInjectionChamberOperationState.COMPOUND_KEY_PROCESSING_CYCLE, operation.getProcessingCycle());
            compoundTag.putBoolean(COMPOUND_KEY_FILTER_LOCKED, operation.type == OperationType.FAN_PROCESSING);
        }
        visual.writeCloud(compoundTag, clientPacket);
    }

    void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        boolean virtual = chamber.isVirtual();
        if ((clientPacket || virtual) && compoundTag.contains(GasInjectionChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS)) {
            float processingTicks = NbtValues.getFloatOrDefault(compoundTag, GasInjectionChamberOperationState.COMPOUND_KEY_PROCESSING_TICKS, operation.getProcessingTicks());
            float pressureSpeedMultiplier = NbtValues.getFloatOrDefault(compoundTag, GasInjectionChamberOperationState.COMPOUND_KEY_PRESSURE_SPEED_MULTIPLIER, 1.0F);
            int processingCycle = NbtValues.getIntOrDefault(compoundTag, GasInjectionChamberOperationState.COMPOUND_KEY_PROCESSING_CYCLE, operation.getProcessingCycle());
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
