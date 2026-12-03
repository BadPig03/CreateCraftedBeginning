package net.ty.createcraftedbeginning.mixin.common.accessor;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.BitSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(BitSetDiscreteVoxelShape.class)
public interface BitSetDiscreteVoxelShapeAccessor {
    @Accessor("storage")
    BitSet ccb$getStorage();
}
