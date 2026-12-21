package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import com.simibubi.create.api.packager.InventoryIdentifier;
import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.ty.createcraftedbeginning.api.gas.logistics.GasInventoryIdentifiers;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasInventorySource(ResourceKey<Level> dimension, InventoryIdentifier inventory) implements InventoryIdentifier {
    private static final ItemStackHandler EMPTY_GAS_INVENTORY_HANDLER = new ItemStackHandler(0);

    public static @Nullable GasInventorySource at(Level level, BlockFace face) {
        if (!level.isLoaded(face.getPos())) {
            return null;
        }

        InventoryIdentifier identifier = GasInventoryIdentifiers.get(level, face);
        if (identifier == null) {
            return null;
        }

        return new GasInventorySource(level.dimension(), identifier);
    }

    public static @Nullable IdentifiedInventory identify(@Nullable InventoryIdentifier identifier) {
        if (identifier == null) {
            return null;
        }

        return new IdentifiedInventory(identifier, EMPTY_GAS_INVENTORY_HANDLER);
    }

    @Override
    public boolean contains(BlockFace face) {
        return inventory.contains(face);
    }

    public boolean isIn(@Nullable Level level) {
        return level != null && dimension == level.dimension();
    }
}
