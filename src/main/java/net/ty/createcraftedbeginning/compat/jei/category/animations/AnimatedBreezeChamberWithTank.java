package net.ty.createcraftedbeginning.compat.jei.category.animations;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AnimatedBreezeChamberWithTank extends AnimatedBreezeChamberAssembly {
    public AnimatedBreezeChamberWithTank(boolean illState) {
        super(CCBBlocks.AIRTIGHT_TANK_BLOCK.getDefaultState(), illState);
    }
}
