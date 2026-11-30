package net.ty.createcraftedbeginning.gas.network.segment.routing;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record PumpDriveQuote(GasRouteDevice device, float speedRpm, long driveLimitGuPerTick, long budgetSampleGu, long pressureRisePa, long outletCeilingPa, BudgetRecheck budgetRecheck) implements PressureStageQuote {
    static @Nullable PumpDriveQuote capture(GasRouteDevice device, long now, BudgetRecheck budgetRecheck) {
        BlockEntity entity = device.entity();
        if (entity instanceof AirtightPumpBlockEntity pump) {
            long driveLimitGuPerTick = pump.getPumpFlowRateLimit();
            if (driveLimitGuPerTick <= 0) {
                return null;
            }

            float speedRpm = pump.getSpeed();
            long pressureRisePa = pump.getPumpMaxPressureBoostPa();
            long deliveredGu = pump.getDeliveredThisTick(now);
            long budgetSampleGu = budgetRecheck == BudgetRecheck.RAW_DELIVERY ? deliveredGu : remainingAfterDelivery(driveLimitGuPerTick, deliveredGu);
            return new PumpDriveQuote(device, speedRpm, driveLimitGuPerTick, budgetSampleGu, pressureRisePa, GasPressureLimits.HARD_PRESSURE_PA, budgetRecheck);
        }

        if (!(entity instanceof AirtightRegulatorPumpBlockEntity pump)) {
            throw new IllegalArgumentException("Drive device at " + device.pos() + " must be a mechanical or regulator pump; got " + entity.getClass().getName() + '.');
        }

        long driveLimitGuPerTick = pump.getFlowRateLimit();
        long outletSetPressurePa = pump.getOutletSetPressurePa();
        if (driveLimitGuPerTick <= 0 || outletSetPressurePa == 0) {
            return null;
        }

        return new PumpDriveQuote(device, pump.getSpeed(), driveLimitGuPerTick, pump.remainingFlow(now), pump.getMaxPressureRisePa(), outletSetPressurePa, BudgetRecheck.REMAINING_DRIVE);
    }

    private static long remainingAfterDelivery(long driveLimitGuPerTick, long deliveredGu) {
        return Math.max(0, driveLimitGuPerTick - deliveredGu);
    }

    @Override
    public boolean isStationaryPump() {
        return speedRpm == 0;
    }

    @Override
    public long remainingDriveGu() {
        if (budgetRecheck == BudgetRecheck.RAW_DELIVERY) {
            return remainingAfterDelivery(driveLimitGuPerTick, budgetSampleGu);
        }

        return budgetSampleGu;
    }

    @Override
    public boolean isStale(long now, Direction flow) {
        if (device.pumpOutputFace() != flow) {
            return true;
        }

        if (budgetRecheck == BudgetRecheck.RAW_DELIVERY && device.entity() instanceof AirtightPumpBlockEntity pump) {
            return pump.getSpeed() != speedRpm || pump.getPumpFlowRateLimit() != driveLimitGuPerTick || pump.getPumpMaxPressureBoostPa() != pressureRisePa || pump.getDeliveredThisTick(now) != budgetSampleGu;
        }

        return !equals(capture(device, now, budgetRecheck));
    }

    @Override
    public void recordDelivery(long now, long deliveredGu) {
        BlockEntity entity = device.entity();
        switch (entity) {
            case AirtightPumpBlockEntity pump -> pump.recordDelivery(now, deliveredGu);
            case AirtightRegulatorPumpBlockEntity pump -> pump.recordFlow(now, deliveredGu);
            default -> throw new IllegalStateException("Failed to record pump delivery at " + device.pos() + ": expected a mechanical or regulator pump, got " + entity.getClass().getName() + '.');
        }
    }

    enum BudgetRecheck {
        RAW_DELIVERY,
        REMAINING_DRIVE
    }
}
