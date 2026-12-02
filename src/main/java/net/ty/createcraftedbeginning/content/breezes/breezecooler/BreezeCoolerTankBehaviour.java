package net.ty.createcraftedbeginning.content.breezes.breezecooler;

import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BreezeCoolerTankBehaviour extends SmartFluidTankBehaviour {
    BreezeCoolerTankBehaviour(BreezeCoolerBlockEntity cooler, int capacity) {
        super(TYPE, cooler, 0, capacity, false);
        tanks = new TankSegment[]{new CoolantSegment(capacity)};
        capability = new InternalFluidHandler(new IFluidHandler[]{getPrimaryHandler()}, false);
    }

    private final class CoolantSegment extends TankSegment {
        private CoolantSegment(int capacity) {
            super(capacity);
            tank = new SmartFluidTank(capacity, fluid -> onFluidStackChanged()) {
                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    if (getFluidAmount() >= getCapacity()) {
                        return 0;
                    }

                    return super.fill(resource, action);
                }
            };
        }
    }
}
