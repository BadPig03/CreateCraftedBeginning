package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralBlock.TeslaTurbineStructuralPosition;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
class TeslaTurbineStructureManager {
    private static final String COMPOUND_KEY_CLOCKWISE_CREDIT = "ClockwiseSteamCredit";
    private static final String COMPOUND_KEY_COUNTER_CLOCKWISE_CREDIT = "CounterClockwiseSteamCredit";
    private static final int MAX_NOZZLES_PER_DIRECTION = 8;
    private static final String COMPOUND_KEY_CLOCKWISE_NOZZLES = "ClockwiseNozzles";
    private static final String COMPOUND_KEY_COUNTER_CLOCKWISE_NOZZLES = "CounterClockwiseNozzles";
    private static final String COMPOUND_KEY_VALID = "Valid";

    private final TeslaTurbineCore core;
    private final TeslaTurbineBlockEntity turbine;

    private final TeslaTurbineNozzleBank clockwiseBank = new TeslaTurbineNozzleBank(true);
    private final TeslaTurbineNozzleBank counterClockwiseBank = new TeslaTurbineNozzleBank(false);
    private boolean structureValid;
    private int attachedClockwiseNozzles;
    private int attachedCounterClockwiseNozzles;
    private int previousClockwiseNozzles = -1;
    private int previousCounterClockwiseNozzles = -1;

    TeslaTurbineStructureManager(TeslaTurbineCore core, TeslaTurbineBlockEntity turbine) {
        this.core = core;
        this.turbine = turbine;
    }

    private static boolean isStructureValid(BlockPos turbinePos, Axis axis, Level level) {
        for (int u = -1; u <= 1; u++) {
            for (int v = -1; v <= 1; v++) {
                if (u == 0 && v == 0) {
                    continue;
                }

                BlockPos structuralPos = TeslaTurbineGeometry.calculateStructurePos(turbinePos, axis, u, v);
                if (!level.isLoaded(structuralPos)) {
                    return false;
                }

                BlockState structuralState = level.getBlockState(structuralPos);
                if (structuralState.getBlock() instanceof TeslaTurbineStructuralBlock && structuralState.getValue(TeslaTurbineStructuralBlock.AXIS) == axis && structuralState.getValue(TeslaTurbineStructuralBlock.STRUCTURAL_POSITION) == TeslaTurbineStructuralPosition.fromOffset(u, v) && TeslaTurbineStructuralBlock.getMaster(structuralPos, structuralState).equals(turbinePos)) {
                    continue;
                }

                return false;
            }
        }

        return true;
    }

    void tick() {
        if (!evaluate()) {
            return;
        }

        core.markForClientSync();
    }

    void spray(Level level) {
        long now = level.getGameTime();
        int rotorLevel = core.getLevelCalculator().getRotorLevel();
        if (!isActive() || rotorLevel == 0) {
            clockwiseBank.getSteam().stop(now);
            counterClockwiseBank.getSteam().stop(now);
            return;
        }

        long outsidePressurePa = AtmosphereStateResolver.resolvePressurePa(level, turbine.getBlockPos());
        TeslaTurbineFlowMeter meter = core.getFlowMeter();
        clockwiseBank.spray(turbine, meter, rotorLevel, outsidePressurePa, now);
        counterClockwiseBank.spray(turbine, meter, rotorLevel, outsidePressurePa, now);
    }

    void settleSteam() {
        TeslaTurbineFlowMeter meter = core.getFlowMeter();
        if (!meter.isSteam()) {
            return;
        }

        TeslaTurbineSteamDrive clockwise = clockwiseBank.getSteam();
        TeslaTurbineSteamDrive counter = counterClockwiseBank.getSteam();
        int net = clockwise.getPaidLevel() - counter.getPaidLevel();
        meter.setSteamDirection(net > 0);
        TeslaTurbineLevelCalculator calculator = core.getLevelCalculator();
        calculator.updateSupplyLevel(Math.abs(net));
        calculator.updateTypeLevel(Math.max(clockwise.getPressureLevel(), counter.getPressureLevel()));
        if (clockwise.getPaidLevel() == 0 && counter.getPaidLevel() == 0) {
            return;
        }

        core.markForSave();
    }

    void writeSteam(CompoundTag tag) {
        tag.putLong(COMPOUND_KEY_CLOCKWISE_CREDIT, clockwiseBank.getSteam().getCredit());
        tag.putLong(COMPOUND_KEY_COUNTER_CLOCKWISE_CREDIT, counterClockwiseBank.getSteam().getCredit());
    }

    void readSteam(CompoundTag tag) {
        clockwiseBank.getSteam().loadCredit(tag.getLong(COMPOUND_KEY_CLOCKWISE_CREDIT));
        counterClockwiseBank.getSteam().loadCredit(tag.getLong(COMPOUND_KEY_COUNTER_CLOCKWISE_CREDIT));
    }

    void triggerExplosion() {
        BlockState turbineState = turbine.getBlockState();
        Level level = turbine.getLevel();
        int rotorCount = turbineState.getValue(TeslaTurbineBlock.ROTOR);
        if (rotorCount == 0 || level == null || level.isClientSide || turbine.getSpeed() == 0) {
            return;
        }

        BlockPos turbinePos = turbine.getBlockPos();
        Axis turbineAxis = turbineState.getValue(TeslaTurbineBlock.AXIS);
        double centerX = turbinePos.getX() + 0.5;
        double centerY = turbinePos.getY() + 0.5;
        double centerZ = turbinePos.getZ() + 0.5;
        float explosionStrength = rotorCount * Math.max(0, CCBConfig.server().machines.teslaTurbine.explosionStrengthMultiplier.getF());
        ExplosionInteraction explosionInteraction = CCBConfig.server().machines.teslaTurbine.explosionDamagesSurroundingBlocks.get() ? ExplosionInteraction.BLOCK : ExplosionInteraction.NONE;
        switch (turbineAxis) {
            case X -> {
                level.explode(null, centerX + 0.5, centerY, centerZ, explosionStrength, true, explosionInteraction);
                level.explode(null, centerX - 0.5, centerY, centerZ, explosionStrength, true, explosionInteraction);
            }
            case Z -> {
                level.explode(null, centerX, centerY, centerZ + 0.5, explosionStrength, true, explosionInteraction);
                level.explode(null, centerX, centerY, centerZ - 0.5, explosionStrength, true, explosionInteraction);
            }
            default -> {
                level.explode(null, centerX, centerY + 0.5, centerZ, explosionStrength, true, explosionInteraction);
                level.explode(null, centerX, centerY - 0.5, centerZ, explosionStrength, true, explosionInteraction);
            }
        }
        if (level.getBlockEntity(turbinePos) == turbine) {
            BlockState remainingState = level.getBlockState(turbinePos);
            level.setBlockAndUpdate(turbinePos, remainingState.setValue(TeslaTurbineBlock.ROTOR, 0));
        }
        turbine.getAdvancementBehaviour().awardPlayer(CCBAdvancements.TESLA_TURBINE_EASY_AS_PIE);
    }

    boolean isActive() {
        return (attachedClockwiseNozzles > 0 || attachedCounterClockwiseNozzles > 0) && structureValid;
    }

    boolean hasMissingNozzles() {
        return structureValid && attachedClockwiseNozzles == 0 && attachedCounterClockwiseNozzles == 0;
    }

    void invalidateForServerLoad() {
        clearDerivedState();
        previousClockwiseNozzles = -1;
        previousCounterClockwiseNozzles = -1;
    }

    int getAttachedNozzle() {
        return attachedClockwiseNozzles + attachedCounterClockwiseNozzles;
    }

    CompoundTag writeClient() {
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.putInt(COMPOUND_KEY_CLOCKWISE_NOZZLES, attachedClockwiseNozzles);
        compoundTag.putInt(COMPOUND_KEY_COUNTER_CLOCKWISE_NOZZLES, attachedCounterClockwiseNozzles);
        compoundTag.putBoolean(COMPOUND_KEY_VALID, structureValid);
        return compoundTag;
    }

    void readClient(CompoundTag compoundTag) {
        attachedClockwiseNozzles = Mth.clamp(compoundTag.getInt(COMPOUND_KEY_CLOCKWISE_NOZZLES), 0, MAX_NOZZLES_PER_DIRECTION);
        attachedCounterClockwiseNozzles = Mth.clamp(compoundTag.getInt(COMPOUND_KEY_COUNTER_CLOCKWISE_NOZZLES), 0, MAX_NOZZLES_PER_DIRECTION);
        structureValid = compoundTag.getBoolean(COMPOUND_KEY_VALID);
        previousClockwiseNozzles = attachedClockwiseNozzles;
        previousCounterClockwiseNozzles = attachedCounterClockwiseNozzles;
    }

    private boolean evaluate() {
        Level level = turbine.getLevel();
        if (level == null || level.isClientSide) {
            return false;
        }

        BlockState turbineState = turbine.getBlockState();
        BlockPos turbinePos = turbine.getBlockPos();
        Axis turbineAxis = turbineState.getValue(TeslaTurbineBlock.AXIS);
        previousClockwiseNozzles = attachedClockwiseNozzles;
        previousCounterClockwiseNozzles = attachedCounterClockwiseNozzles;
        boolean previousStructureValid = structureValid;
        structureValid = isStructureValid(turbinePos, turbineAxis, level);
        if (structureValid) {
            attachedClockwiseNozzles = clockwiseBank.scan(level, turbine, turbineAxis);
            attachedCounterClockwiseNozzles = counterClockwiseBank.scan(level, turbine, turbineAxis);
        }
        else {
            clearDerivedState();
        }
        return attachedClockwiseNozzles != previousClockwiseNozzles || attachedCounterClockwiseNozzles != previousCounterClockwiseNozzles || structureValid != previousStructureValid;
    }

    private void clearDerivedState() {
        clockwiseBank.clear();
        counterClockwiseBank.clear();
        attachedClockwiseNozzles = 0;
        attachedCounterClockwiseNozzles = 0;
        structureValid = false;
    }
}
