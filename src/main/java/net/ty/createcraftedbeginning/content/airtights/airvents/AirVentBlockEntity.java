package net.ty.createcraftedbeginning.content.airtights.airvents;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentBlock.VentState;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirVentBlockEntity extends SyncedBlockEntity implements TransformableBlockEntity {
    private final AirVentLouverState louvers = new AirVentLouverState();

    public AirVentBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Internal
    public static void transformLouverNbt(CompoundTag tag, UnaryOperator<BlockPos> transform) {
        AirVentLouverState.transformNbt(tag, transform);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || level.isClientSide) {
            return;
        }

        BlockState state = getBlockState();
        BlockState connectedState = AirVentBlock.withConnections(state, level, worldPosition);
        if (connectedState == state) {
            return;
        }

        level.setBlock(worldPosition, connectedState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    @Override
    protected void loadAdditional(CompoundTag compoundTag, Provider provider) {
        super.loadAdditional(compoundTag, provider);
        louvers.load(compoundTag);
    }

    @Override
    protected void saveAdditional(CompoundTag compoundTag, Provider provider) {
        super.saveAdditional(compoundTag, provider);
        louvers.save(compoundTag);
    }

    @Override
    public void readClient(CompoundTag tag, Provider registries) {
        int visibleBefore = getVisibleLouverMask();
        super.readClient(tag, registries);
        if (level == null || !level.isClientSide || visibleBefore == getVisibleLouverMask()) {
            return;
        }

        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        int openedBefore = louvers.getOpenedLouverMask();
        if (!louvers.transform(direction -> transform.rotateFacing(transform.mirrorFacing(direction)))) {
            return;
        }

        louversChanged(openedBefore);
    }

    public void setLouverState(Direction direction, VentState state) {
        int openedBefore = louvers.getOpenedLouverMask();
        if (!louvers.setLouverState(direction, state)) {
            return;
        }

        louversChanged(openedBefore);
    }

    VentState getLouverState(Direction direction) {
        return louvers.getLouverState(direction);
    }

    boolean hasLouver(Direction direction) {
        return louvers.hasLouver(direction);
    }

    boolean isLouverOpen(Direction direction) {
        return louvers.isLouverOpen(direction);
    }

    int getVisibleLouverMask() {
        return louvers.getVisibleLouverMask(AirVentBlock.getConnectionMask(getBlockState()));
    }

    int getOpenedLouverMask() {
        return louvers.getOpenedLouverMask();
    }

    private void louversChanged(int openedBefore) {
        notifyUpdate();
        if (level == null || level.isClientSide) {
            return;
        }

        int changed = openedBefore ^ louvers.getOpenedLouverMask();
        if (changed == 0) {
            return;
        }

        BlockState state = getBlockState();
        changed &= ~AirVentBlock.getConnectionMask(state);
        for (Direction direction : Iterate.directions) {
            if ((changed & 1 << direction.get3DDataValue()) == 0) {
                continue;
            }

            BlockPos neighbor = worldPosition.relative(direction);
            if (!level.isLoaded(neighbor)) {
                continue;
            }

            level.neighborShapeChanged(direction.getOpposite(), state, neighbor, worldPosition, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
        }
    }
}
