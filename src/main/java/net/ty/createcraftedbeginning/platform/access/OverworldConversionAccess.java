package net.ty.createcraftedbeginning.platform.access;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface OverworldConversionAccess {
    @SuppressWarnings("EmptyMethod")
    int ccb$getTimeInOverworld();

    @SuppressWarnings("EmptyMethod")
    void ccb$setTimeInOverworld(int timeInOverworld);
}
