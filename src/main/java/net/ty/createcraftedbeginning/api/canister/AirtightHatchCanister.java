package net.ty.createcraftedbeginning.api.canister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;

/** A canister whose hatch volume and maximum pressure are taken from tank zero. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AirtightHatchCanister extends GasCanisterContainer {
    HatchCanisterType getAirtightHatchType();

    GasStack getAirtightHatchContents();

    /**
     * Replaces the entire contents; an empty stack clears the canister. Return true only if, after {@link #save()},
     * a fresh capability on the same item stack will report the requested gas, components and amount.
     */
    boolean setAirtightHatchContents(GasStack contents);

    enum HatchCanisterType {
        NORMAL,
        CREATIVE
    }
}
