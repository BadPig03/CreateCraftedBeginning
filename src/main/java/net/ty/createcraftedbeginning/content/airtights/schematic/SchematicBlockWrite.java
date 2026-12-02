package net.ty.createcraftedbeginning.content.airtights.schematic;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class SchematicBlockWrite {
    private static final ThreadLocal<SchematicBlockWrite> ACTIVE = new ThreadLocal<>();

    private final Level level;
    private final BlockPos pos;
    private final BlockState planned;
    private final int flags;
    private final BlockSnapshot before;
    private final @Nullable BlockEntity previousEntity;
    private @Nullable BlockEntity placedEntity;
    private boolean attempted;
    private boolean stateChanged;
    private boolean ownsState;

    SchematicBlockWrite(Level level, BlockPos pos, BlockState planned, int flags) {
        this.level = level;
        this.pos = pos.immutable();
        this.planned = planned;
        this.flags = flags;
        before = BlockSnapshot.create(level.dimension(), level, pos, flags);
        previousEntity = level.getBlockEntity(pos);
        if (before.getState().is(planned.getBlock())) {
            placedEntity = previousEntity;
        }
    }

    public static void onStateWritten(Level level, BlockPos pos, BlockState previous, BlockState next) {
        SchematicBlockWrite write = ACTIVE.get();
        if (write == null || previous == next || write.level != level || !write.pos.equals(pos)) {
            return;
        }

        write.ownsState = !write.stateChanged && previous == write.before.getState() && next == write.planned;
        write.stateChanged = true;
    }

    public static void onEntityCreated(Level level, BlockEntity entity) {
        SchematicBlockWrite write = ACTIVE.get();
        if (write != null && write.ownsState && write.placedEntity == null && write.level == level && write.pos.equals(entity.getBlockPos()) && write.planned == entity.getBlockState()) {
            write.placedEntity = entity;
        }
    }

    boolean write() {
        if (!AirtightSchematicPlacement.isAccessible(level, pos) || level.getBlockState(pos) != before.getState() || level.getBlockEntity(pos) != previousEntity) {
            return false;
        }

        attempted = true;
        ownsState = before.getState() == planned;
        SchematicBlockWrite enclosing = ACTIVE.get();
        ACTIVE.set(this);
        try {
            boolean changed = level.setBlock(pos, planned, flags);
            return (changed || before.getState() == planned) && isCurrent();
        }
        finally {
            if (enclosing == null) {
                ACTIVE.remove();
            }
            else {
                ACTIVE.set(enclosing);
            }
        }
    }

    boolean isCurrent() {
        return ownsState && (!planned.hasBlockEntity() || placedEntity != null) && level.isLoaded(pos) && level.getBlockState(pos) == planned && level.getBlockEntity(pos) == placedEntity;
    }

    void restore() {
        if (!attempted) {
            return;
        }

        int restoreFlags = flags | Block.UPDATE_MOVE_BY_PISTON;
        if (previousEntity != null && !before.getState().is(planned.getBlock())) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) == previousEntity) {
                return;
            }
            if (isCurrent()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), restoreFlags);
            }

            throw new IllegalStateException("Cannot restore a block entity already removed by schematic replacement at " + pos + '.');
        }
        if (!isCurrent()) {
            return;
        }

        BlockState previous = before.getState();
        if (previous != planned) {
            level.setBlock(pos, previous, restoreFlags);
        }
        if (level.getBlockState(pos) != previous) {
            throw new IllegalStateException("Failed to restore the rejected schematic block at " + pos + '.');
        }
        if (before.getTag() == null || level.getBlockEntity(pos) != previousEntity || before.restoreBlockEntity(level, pos)) {
            return;
        }

        throw new IllegalStateException("Failed to restore the rejected schematic block entity at " + pos + '.');
    }
}
