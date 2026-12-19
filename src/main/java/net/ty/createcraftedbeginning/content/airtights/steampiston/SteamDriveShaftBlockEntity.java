package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SteamDriveShaftBlockEntity extends PoweredShaftBlockEntity {
    private static final String COMPOUND_KEY_ADDITIONAL_DRIVERS = "AdditionalDrivers";
    private int additionalDrivers;

    public SteamDriveShaftBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        movementDirection = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }

        BlockState state = getBlockState();
        Axis axis = state.getValue(ShaftBlock.AXIS);
        boolean keepShaft = false;
        List<TankSteamEngineBlockEntity> drivers = new ArrayList<>(4);
        int additional = 0;
        for (Direction side : Iterate.directions) {
            if (side.getAxis() == axis) {
                continue;
            }

            BlockPos pos = worldPosition.relative(side, 2);
            if (!level.isLoaded(pos)) {
                keepShaft = true;
                continue;
            }

            if (!(level.getBlockEntity(pos) instanceof TankSteamEngineBlockEntity engine) || !SteamEngineBlock.getShaftPos(engine.getBlockState(), pos).equals(worldPosition)) {
                continue;
            }

            keepShaft = true;
            if (movementDirection == 0) {
                movementDirection = engine.shaftDirection(axis);
            }
            engine.alignToShaft(axis, movementDirection);
            int sideBit = 1 << side.get3DDataValue();
            boolean wasDriving = (additionalDrivers & sideBit) != 0 || super.isPoweredBy(pos);
            if (!engine.consumeSteam(wasDriving)) {
                continue;
            }

            if (!drivers.isEmpty()) {
                additional |= sideBit;
            }
            drivers.add(engine);
        }

        if (!drivers.isEmpty()) {
            updateDrivers(drivers.getFirst().getBlockPos(), additional);
            if (getGeneratedSpeed() == 0 || getSpeed() == 0) {
                return;
            }

            for (TankSteamEngineBlockEntity engine : drivers) {
                engine.awardThermalCycle();
            }
            return;
        }

        if (enginePos != null) {
            additionalDrivers = 0;
            remove(worldPosition.subtract(enginePos));
        }

        if (keepShaft) {
            return;
        }

        level.setBlock(worldPosition, AllBlocks.SHAFT.get().withPropertiesOf(state), Block.UPDATE_ALL);
    }

    @Override
    public boolean canBePoweredBy(BlockPos pos) {
        return false;
    }

    @Override
    public boolean isPoweredBy(BlockPos pos) {
        if (super.isPoweredBy(pos)) {
            return true;
        }

        for (Direction side : Iterate.directions) {
            if ((additionalDrivers & 1 << side.get3DDataValue()) == 0 || !worldPosition.relative(side, 2).equals(pos)) {
                continue;
            }

            return true;
        }

        return false;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = super.calculateAddedStressCapacity() * (1 + Integer.bitCount(additionalDrivers));
        return lastCapacityProvided;
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        float speed = getTheoreticalSpeed();
        if (!hasSource() || speed == 0) {
            return;
        }

        movementDirection = (int) Math.signum(speed);
    }

    @Override
    protected void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        tag.putInt(COMPOUND_KEY_ADDITIONAL_DRIVERS, additionalDrivers);
    }

    @Override
    protected void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        additionalDrivers = tag.getInt(COMPOUND_KEY_ADDITIONAL_DRIVERS);
    }

    void requestDirection(Axis axis, int sign) {
        if (movementDirection == sign) {
            return;
        }

        SteamDriveShaftBlockEntity drive = findDrive(axis);
        if (drive == null || drive.movementDirection == sign) {
            return;
        }

        drive.movementDirection = sign;
        drive.updateGeneratedRotation();
    }

    private void updateDrivers(BlockPos first, int additional) {
        int previous = additionalDrivers;
        boolean reconnect = !hasNetwork() && getGeneratedSpeed() != 0;
        if (!reconnect && previous == additional && super.isPoweredBy(first)) {
            return;
        }

        additionalDrivers = additional;
        boolean running = enginePos != null;
        update(first, movementDirection, 1);
        if (!running) {
            return;
        }

        if (!reconnect && Integer.bitCount(previous) == Integer.bitCount(additional)) {
            notifyUpdate();
            return;
        }

        updateGeneratedRotation();
    }

    @Nullable
    private SteamDriveShaftBlockEntity findDrive(Axis axis) {
        if (source == null) {
            return this;
        }

        BlockPos offset = source.subtract(worldPosition);
        Direction towardSource = Direction.getNearest(offset.getX(), offset.getY(), offset.getZ());
        if (level == null || towardSource.getAxis() != axis) {
            return null;
        }

        KineticBlockEntity current = this;
        while (current.source != null) {
            BlockPos next = current.getBlockPos().relative(towardSource);
            if (!next.equals(current.source) || !level.isLoaded(next) || !(level.getBlockEntity(next) instanceof KineticBlockEntity shaft)) {
                return null;
            }

            BlockState state = shaft.getBlockState();
            if (!(shaft instanceof SteamDriveShaftBlockEntity || AllBlocks.SHAFT.has(state)) || state.getValue(ShaftBlock.AXIS) != axis) {
                return null;
            }

            current = shaft;
        }

        if (!(current instanceof SteamDriveShaftBlockEntity drive)) {
            return null;
        }

        return drive;
    }
}
