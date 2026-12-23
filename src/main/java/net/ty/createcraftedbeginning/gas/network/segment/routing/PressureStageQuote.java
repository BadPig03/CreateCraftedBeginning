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

        return new ValveLimit(device, valve, ceiling);
    }

    @SuppressWarnings("SameReturnValue")
    long pressureRisePa();

    long outletCeilingPa();

    long remainingDriveGu();

    @SuppressWarnings("SameReturnValue")
    long driveLimitGuPerTick();

    boolean isStationaryPump();

    boolean isStale(long now, Direction flow);

    void recordDelivery(long now, long amount);

    record ValveLimit(GasRouteDevice device, AirtightPressureReducingValveBlockEntity valve, long outletCeilingPa) implements PressureStageQuote {
        @Override
        public long pressureRisePa() {
            return 0;
        }

        @Override
        public long driveLimitGuPerTick() {
            return Long.MAX_VALUE;
        }

        @Override
        public long remainingDriveGu() {
            return Long.MAX_VALUE;
        }

        @Override
        public boolean isStationaryPump() {
            return false;
        }

        @Override
        public boolean isStale(long now, Direction flow) {
            return device.pressureStageOutput() != flow || outletCeilingPa != valve.getOutletSetPressurePa();
        }

        @Override
        public void recordDelivery(long now, long amount) {
        }
    }
}
