package net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.content.airtights.steampiston.SteamPowerCycle;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BoilerSteamOutletProduction {
    private static final double FULL_LOAD_RATE = (double) SteamPowerCycle.GAS_UNITS / SteamPowerCycle.TICKS;
    static final long OUTPUT_VOLUME = GasUnits.LITERS_PER_PIPE;
    static final long MAXIMUM_OUTPUT_PRESSURE_PA = GasPressure.pascals(5);
    static final long MAXIMUM_OUTPUT_CAPACITY = GasPressure.amount(OUTPUT_VOLUME, MAXIMUM_OUTPUT_PRESSURE_PA);

    private static final String COMPOUND_KEY_PRODUCTION_RATE = "ProductionRate";
    private static final String COMPOUND_KEY_PRODUCTION_REMAINDER = "ProductionRemainder";
    private static final String COMPOUND_KEY_SNAPSHOT_TICK = "SnapshotProductionTick";

    private final BoilerSteamOutletBlockEntity outlet;

    private double remainderNinths;
    private double currentProductionRate;
    private long accountingTick = Long.MIN_VALUE;

    BoilerSteamOutletProduction(BoilerSteamOutletBlockEntity outlet) {
        this.outlet = outlet;
    }

    boolean accountedThisTick() {
        Level level = outlet.getLevel();
        return level != null && accountingTick == level.getGameTime();
    }

    boolean ensureCurrentTick() {
        Level level = outlet.getLevel();
        if (level == null || level.isClientSide) {
            return false;
        }

        long gameTime = level.getGameTime();
        if (accountingTick == gameTime) {
            return false;
        }

        accountingTick = gameTime;
        if (!BoilerSteamOutletBlock.isActive(outlet.getBlockState())) {
            boolean productionRateChanged = currentProductionRate != 0;
            currentProductionRate = 0;
            return productionRateChanged;
        }

        double cycleProduction = SteamPowerCycle.GAS_UNITS * getBoilerShare(level);
        double productionRate = cycleProduction / SteamPowerCycle.TICKS;
        boolean productionRateChanged = currentProductionRate != productionRate;
        currentProductionRate = productionRate;
        if (productionRate <= 0) {
            return productionRateChanged;
        }

        double accumulatedNinths = remainderNinths + cycleProduction;
        long steamProducedThisTick = Mth.lfloor(accumulatedNinths / SteamPowerCycle.TICKS);
        double nextRemainder = accumulatedNinths - steamProducedThisTick * SteamPowerCycle.TICKS;
        if (remainderNinths != nextRemainder) {
            remainderNinths = nextRemainder;
            outlet.setChanged();
        }
        outlet.addProducedSteam(steamProducedThisTick);
        return productionRateChanged;
    }

    double getProductionRatio() {
        return Mth.clamp(currentProductionRate / FULL_LOAD_RATE, 0.0, 1.0);
    }

    void write(CompoundTag compoundTag, boolean clientPacket) {
        if (clientPacket) {
            compoundTag.putDouble(COMPOUND_KEY_PRODUCTION_RATE, currentProductionRate);
            return;
        }

        compoundTag.putDouble(COMPOUND_KEY_PRODUCTION_REMAINDER, remainderNinths / SteamPowerCycle.TICKS);
        Level level = outlet.getLevel();
        if (level == null || !level.captureBlockSnapshots) {
            return;
        }

        compoundTag.putLong(COMPOUND_KEY_SNAPSHOT_TICK, accountingTick);
        compoundTag.putDouble(COMPOUND_KEY_PRODUCTION_RATE, currentProductionRate);
    }

    void read(CompoundTag compoundTag, boolean clientPacket) {
        accountingTick = Long.MIN_VALUE;
        if (clientPacket) {
            currentProductionRate = Math.max(0, compoundTag.getDouble(COMPOUND_KEY_PRODUCTION_RATE));
            return;
        }

        currentProductionRate = 0;
        double savedProductionRemainder = compoundTag.getDouble(COMPOUND_KEY_PRODUCTION_REMAINDER);
        remainderNinths = GasConsumptionMath.isFinite(savedProductionRemainder) && savedProductionRemainder >= 0 && savedProductionRemainder < 1 ? savedProductionRemainder * SteamPowerCycle.TICKS : 0;
        Level level = outlet.getLevel();
        if (level == null || !level.restoringBlockSnapshots || !compoundTag.contains(COMPOUND_KEY_SNAPSHOT_TICK, Tag.TAG_LONG)) {
            return;
        }

        accountingTick = compoundTag.getLong(COMPOUND_KEY_SNAPSHOT_TICK);
        currentProductionRate = compoundTag.getDouble(COMPOUND_KEY_PRODUCTION_RATE);
    }

    void stop() {
        currentProductionRate = 0;
    }

    private double getBoilerShare(Level level) {
        Direction face = BoilerSteamOutletBlock.getFacing(outlet.getBlockState());
        BlockPos tankPos = outlet.getBlockPos().relative(face.getOpposite());
        if (level instanceof ServerLevel server && BoilerSteamOutletUpdates.isProductionDeferred(server, tankPos, face)) {
            return 0;
        }

        FluidTankBlockEntity controllerTank = BoilerSteamOutletIntegration.findControllerTank(level, tankPos);
        if (controllerTank == null || !BoilerSteamOutletIntegration.ensureVerified(controllerTank) || !controllerTank.boiler.isActive()) {
            return 0;
        }

        double boilerEfficiency = controllerTank.boiler.getEngineEfficiency(controllerTank.getTotalTankSize());
        if (!GasConsumptionMath.isFinite(boilerEfficiency)) {
            return 0;
        }

        return Mth.clamp(boilerEfficiency, 0.0, 1.0);
    }
}
