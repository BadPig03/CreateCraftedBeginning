package net.ty.createcraftedbeginning.content.airtights.creativeairtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankSerializationSupport;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CreativeAirtightTankSerialization {
    private static final String COMPOUND_KEY_FIXED_PRESSURE = "FixedPressure";
    private static final String COMPOUND_KEY_SCHEMATIC_PLACEMENT = "SchematicPlacement";

    private final CreativeAirtightTankBlockEntity owner;
    private final CreativeAirtightTankStorageController storage;

    CreativeAirtightTankSerialization(CreativeAirtightTankBlockEntity owner, CreativeAirtightTankStorageController storage) {
        this.owner = owner;
        this.storage = storage;
    }

    void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        AirtightTankSerializationSupport.writeMultiblock(owner, compoundTag, clientPacket);
        compoundTag.putLong(COMPOUND_KEY_FIXED_PRESSURE, owner.getFixedPressurePa());
        if (!owner.isController()) {
            return;
        }

        compoundTag.put(AirtightTankSerializationSupport.COMPOUND_KEY_TANK_CONTENT, owner.getTankInventory().write(provider, new CompoundTag()));
    }

    void writeSafe(CompoundTag compoundTag) {
        compoundTag.putBoolean(COMPOUND_KEY_SCHEMATIC_PLACEMENT, true);
        compoundTag.putLong(COMPOUND_KEY_FIXED_PRESSURE, owner.getFixedPressurePa());
    }

    boolean applySchematicSettings(CompoundTag compoundTag, boolean clientPacket) {
        if (clientPacket) {
            return false;
        }

        boolean marked = compoundTag.getBoolean(COMPOUND_KEY_SCHEMATIC_PLACEMENT);
        if (!marked && (!compoundTag.contains(COMPOUND_KEY_FIXED_PRESSURE) || AirtightTankSerializationSupport.hasSavedStructure(compoundTag) || compoundTag.contains(AirtightTankSerializationSupport.COMPOUND_KEY_TANK_CONTENT))) {
            return false;
        }

        CreativeAirtightTankBlockEntity controller = owner.getControllerBE();
        if (controller != null && compoundTag.contains(COMPOUND_KEY_FIXED_PRESSURE)) {
            controller.setLocalFixedPressurePa(compoundTag.getLong(COMPOUND_KEY_FIXED_PRESSURE));
        }
        return true;
    }

    void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        boolean clientStructureChanged = AirtightTankSerializationSupport.readMultiblock(owner, compoundTag, clientPacket);
        if (owner.isController()) {
            storage.resetReservoirLimits();
            if (compoundTag.contains(AirtightTankSerializationSupport.COMPOUND_KEY_TANK_CONTENT)) {
                owner.getTankInventory().read(provider, compoundTag.getCompound(AirtightTankSerializationSupport.COMPOUND_KEY_TANK_CONTENT));
            }
        }

        if (compoundTag.contains(COMPOUND_KEY_FIXED_PRESSURE)) {
            owner.loadLocalFixedPressurePa(compoundTag.getLong(COMPOUND_KEY_FIXED_PRESSURE));
        }
        owner.syncPressureBehaviour();
        if (!clientStructureChanged) {
            return;
        }

        owner.updateClientStructureState();
    }
}
