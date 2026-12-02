package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry.NozzlePort;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralBlock.TeslaTurbineStructuralPosition;
import net.ty.createcraftedbeginning.content.airtights.teslaturbinenozzle.TeslaTurbineNozzleBlock;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
class TeslaTurbineStructureManager {
    private static final int MAX_NOZZLES_PER_DIRECTION = 8;
    private static final String COMPOUND_KEY_CLOCKWISE_NOZZLES = "ClockwiseNozzles";
    private static final String COMPOUND_KEY_COUNTER_CLOCKWISE_NOZZLES = "CounterClockwiseNozzles";
    private static final String COMPOUND_KEY_VALID = "Valid";

    private final TeslaTurbineCore core;
    private final TeslaTurbineBlockEntity turbine;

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

    private static int countNozzles(List<NozzlePort> ports, BlockPos turbinePos, Axis axis, Level level) {
        int nozzleCount = 0;
        for (NozzlePort port : ports) {
            BlockPos nozzlePos = port.getWorldPosition(turbinePos, axis);
            if (!level.isLoaded(nozzlePos)) {
                continue;
            }

            BlockState nozzleState = level.getBlockState(nozzlePos);
            if (!(nozzleState.getBlock() instanceof TeslaTurbineNozzleBlock)) {
                continue;
            }

            Direction inwardDirection = nozzleState.getValue(TeslaTurbineNozzleBlock.FACING).getOpposite();
            BlockPos structuralPos = nozzlePos.relative(inwardDirection);
            if (!level.isLoaded(structuralPos)) {
                continue;
            }

            BlockState structuralState = level.getBlockState(structuralPos);
            if (!(structuralState.getBlock() instanceof TeslaTurbineStructuralBlock)) {
                continue;
            }

            BlockPos masterPos = TeslaTurbineStructuralBlock.getMaster(structuralPos, structuralState);
            if (!masterPos.equals(turbinePos)) {
                continue;
            }

            nozzleCount++;
        }
        return nozzleCount;
    }

    void tick() {
        if (!evaluate()) {
            return;
        }

        core.markForClientSync();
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
            attachedClockwiseNozzles = countNozzles(TeslaTurbineGeometry.getNozzlePorts(true), turbinePos, turbineAxis, level);
            attachedCounterClockwiseNozzles = countNozzles(TeslaTurbineGeometry.getNozzlePorts(false), turbinePos, turbineAxis, level);
        }
        else {
            attachedClockwiseNozzles = 0;
            attachedCounterClockwiseNozzles = 0;
        }
        return attachedClockwiseNozzles != previousClockwiseNozzles || attachedCounterClockwiseNozzles != previousCounterClockwiseNozzles || structureValid != previousStructureValid;
    }

    private void clearDerivedState() {
        attachedClockwiseNozzles = 0;
        attachedCounterClockwiseNozzles = 0;
        structureValid = false;
    }
}
