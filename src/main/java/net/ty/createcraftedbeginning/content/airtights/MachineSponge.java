package net.ty.createcraftedbeginning.content.airtights;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MachineSponge {
    private MachineSponge() {
    }

    public static boolean clearFluids(IFluidHandler storage, FluidAction action) {
        boolean cleared = false;
        for (int tank = 0; tank < storage.getTanks(); tank++) {
            FluidStack stored = storage.getFluidInTank(tank);
            if (stored.isEmpty() || storage.drain(stored.copy(), action).isEmpty()) {
                continue;
            }

            cleared = true;
        }
        return cleared;
    }
}
