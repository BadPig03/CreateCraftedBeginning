package net.ty.createcraftedbeginning.gas.network.segment.routing;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlockEntity;
import net.ty.createcraftedbeginning.gas.network.segment.routing.PumpDriveQuote.BudgetRecheck;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
interface PressureStageQuote {
    static @Nullable PressureStageQuote capture(GasRouteDevice device, long now, BudgetRecheck budgetRecheck) {
        if (!(device.entity() instanceof AirtightPressureReducingValveBlockEntity valve)) {
            return PumpDriveQuote.capture(device, now, budgetRecheck);
        }

        long ceiling = valve.getOutletSetPressurePa();
        if (ceiling == 0) {
            return null;
        }

        return new ValveLimit(device, valve, ceiling, valve.remainingFlow(now));
    }

    @SuppressWarnings("SameReturnValue")
    long pressureRisePa();

    long outletCeilingPa();

    long remainingDriveGu();

    long driveLimitGuPerTick();

    boolean isStationaryPump();

    boolean isStale(long now, Direction flow);

    void recordDelivery(long now, long amount);

    record ValveLimit(GasRouteDevice device, AirtightPressureReducingValveBlockEntity valve, long outletCeilingPa, long remainingDriveGu) implements PressureStageQuote {
        @Override
        public long pressureRisePa() {
            return 0;
        }

        @Override
        public long driveLimitGuPerTick() {
            return valve.getFlowRateLimit();
        }

        @Override
        public boolean isStationaryPump() {
            return false;
        }

        @Override
        public boolean isStale(long now, Direction flow) {
            return device.pressureStageOutput() != flow || outletCeilingPa != valve.getOutletSetPressurePa() || remainingDriveGu != valve.remainingFlow(now);
        }

        @Override
        public void recordDelivery(long now, long amount) {
            valve.recordFlow(now, amount);
        }
    }
}
