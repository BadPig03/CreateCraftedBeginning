package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import com.simibubi.create.api.packager.InventoryIdentifier;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasInventorySource(ResourceKey<Level> dimension, InventoryIdentifier inventory) implements InventoryIdentifier {
    @Override
    public boolean contains(BlockFace face) {
        return inventory.contains(face);
    }

    public boolean isIn(@Nullable Level level) {
        return level != null && dimension.equals(level.dimension());
    }
}
