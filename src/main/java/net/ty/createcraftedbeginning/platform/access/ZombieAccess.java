package net.ty.createcraftedbeginning.platform.access;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface ZombieAccess {
    @SuppressWarnings("EmptyMethod")
    boolean ccb$convertsInWater();

    @SuppressWarnings("EmptyMethod")
    void ccb$startUnderWaterConversion(int conversionTime);
}
