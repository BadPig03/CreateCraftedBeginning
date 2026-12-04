package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry.NozzlePort;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralBlock.TeslaTurbineStructuralPosition;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TeslaTurbineNozzleConnection {
    private final TeslaTurbineNozzleBlockEntity nozzle;
    private @Nullable TeslaTurbineBlockEntity turbine;
    private @Nullable TeslaTurbineNozzleGasHandler gasCapability;
    private @Nullable NozzlePort gasCapabilityPort;
    private @Nullable Direction gasCapabilityFacing;
    private @Nullable DependencyWatch dependencyWatch;

    TeslaTurbineNozzleConnection(TeslaTurbineNozzleBlockEntity nozzle) {
        this.nozzle = nozzle;
    }

    @Nullable GasHandler getGasCapability(@Nullable Direction accessDirection) {
        Level level = nozzle.getLevel();
        BlockPos nozzlePos = nozzle.getBlockPos();
        if (level == null || nozzle.isRemoved() || !level.isLoaded(nozzlePos) || level.getBlockEntity(nozzlePos) != nozzle) {
            invalidate();
            return null;
        }

        BlockState nozzleState = nozzle.getBlockState();
        Direction facing = nozzleState.getValue(TeslaTurbineNozzleBlock.FACING);
        if (accessDirection != facing) {
            return null;
        }

        if (level instanceof ServerLevel server && (dependencyWatch == null || dependencyWatch.dirty)) {
            DependencyWatch watch = new DependencyWatch();
            dependencyWatch = watch;
            collectDependencies(pos -> {
                if (pos.equals(nozzlePos)) {
                    return;
                }

                server.registerCapabilityListener(pos, watch);
            });
        }

        NozzlePort port = TeslaTurbineNozzleBlock.findPort(level, facing.getOpposite(), nozzlePos);
        if (port == null) {
            clearHandler();
            return null;
        }

        BlockPos structurePos = nozzlePos.relative(facing.getOpposite());
        BlockState structureState = level.getBlockState(structurePos);
        BlockPos masterPos = TeslaTurbineStructuralBlock.getMaster(structurePos, structureState);
        if (!level.isLoaded(masterPos) || !(level.getBlockEntity(masterPos) instanceof TeslaTurbineBlockEntity master) || master.isRemoved() || master.getBlockState().getValue(TeslaTurbineBlock.AXIS) != structureState.getValue(TeslaTurbineStructuralBlock.AXIS)) {
            clearHandler();
            return null;
        }

        if (gasCapability == null || turbine != master || gasCapabilityPort != port || gasCapabilityFacing != facing) {
            turbine = master;
            gasCapabilityPort = port;
            gasCapabilityFacing = facing;
            gasCapability = new TeslaTurbineNozzleGasHandler(nozzle, this);
        }
        return gasCapability;
    }

    void collectDependencies(Consumer<BlockPos> watch) {
        Direction facing = nozzle.getBlockState().getValue(TeslaTurbineNozzleBlock.FACING);
        BlockPos structurePos = nozzle.getBlockPos().relative(facing.getOpposite());
        watch.accept(structurePos);
        Level level = nozzle.getLevel();
        if (level == null || !level.isLoaded(structurePos)) {
            return;
        }

        BlockState state = level.getBlockState(structurePos);
        if (!(state.getBlock() instanceof TeslaTurbineStructuralBlock)) {
            return;
        }

        watch.accept(TeslaTurbineStructuralBlock.getMaster(structurePos, state));
        Axis axis = state.getValue(TeslaTurbineStructuralBlock.AXIS);
        TeslaTurbineStructuralPosition position = state.getValue(TeslaTurbineStructuralBlock.STRUCTURAL_POSITION);
        for (Direction face : TeslaTurbineStructuralPosition.getPossiblePosition(position, axis)) {
            watch.accept(structurePos.relative(face));
        }
    }

    boolean isCurrent(TeslaTurbineNozzleGasHandler handler) {
        return gasCapability == handler && getGasCapability(gasCapabilityFacing) == handler;
    }

    boolean isMountedOn(TeslaTurbineBlockEntity master, boolean clockwise) {
        Direction facing = nozzle.getBlockState().getValue(TeslaTurbineNozzleBlock.FACING);
        return getGasCapability(facing) != null && turbine == master && gasCapabilityPort != null && gasCapabilityPort.clockwise() == clockwise;
    }

    void invalidate() {
        dependencyWatch = null;
        clearHandler();
    }

    void scheduleValidation() {
        Level level = nozzle.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        if (!(nozzle.getBlockState().getBlock() instanceof TeslaTurbineNozzleBlock nozzleBlock)) {
            return;
        }

        BlockPos nozzlePos = nozzle.getBlockPos();
        if (level.getBlockTicks().hasScheduledTick(nozzlePos, nozzleBlock)) {
            return;
        }

        level.scheduleTick(nozzlePos, nozzleBlock, 1);
    }

    private void clearHandler() {
        turbine = null;
        gasCapability = null;
        gasCapabilityPort = null;
        gasCapabilityFacing = null;
    }

    private final class DependencyWatch implements ICapabilityInvalidationListener {
        private boolean dirty;

        @Override
        public boolean onInvalidate() {
            if (dependencyWatch != this || nozzle.isRemoved()) {
                return false;
            }
            if (dirty) {
                return true;
            }

            dirty = true;
            clearHandler();
            nozzle.invalidateCapabilities();
            return true;
        }
    }
}
