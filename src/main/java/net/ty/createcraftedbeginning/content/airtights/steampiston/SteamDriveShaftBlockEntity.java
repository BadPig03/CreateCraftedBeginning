package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SteamDriveShaftBlockEntity extends PoweredShaftBlockEntity {
    public SteamDriveShaftBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
            boolean wasDriving = isPoweredBy(pos);
            int drive = engine.powerTick(axis, wasDriving);
            if (drive == 0) {
                continue;
            }

            boolean silentHandoff = !wasDriving && engineEfficiency == 1 && movementDirection == drive;
            update(pos, drive, 1);
            if (getGeneratedSpeed() != 0 && getSpeed() != 0 && !isOverStressed()) {
                engine.awardThermalCycle();
            }
            if (silentHandoff) {
                notifyUpdate();
            }

            return;
        }

        if (enginePos != null) {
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
}
