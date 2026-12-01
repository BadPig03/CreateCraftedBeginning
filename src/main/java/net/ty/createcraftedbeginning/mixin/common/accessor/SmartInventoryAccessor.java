package net.ty.createcraftedbeginning.mixin.common.accessor;

import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.MethodsReturnNonnullByDefault;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = SmartInventory.class, remap = false)
public interface SmartInventoryAccessor {
    @Accessor("insertionAllowed")
    boolean ccb$isInsertionAllowed();
}
