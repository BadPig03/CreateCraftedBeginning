package net.ty.createcraftedbeginning.compat.sable;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface SubLevelRemovalAccess {
    void ccb$setPermanentRemoval(boolean permanent);
}
