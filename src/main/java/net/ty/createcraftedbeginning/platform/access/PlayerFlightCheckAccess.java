package net.ty.createcraftedbeginning.platform.access;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface PlayerFlightCheckAccess {
    @SuppressWarnings("EmptyMethod")
    void ccb$setAboveGroundTickCount(int ticks);
}
