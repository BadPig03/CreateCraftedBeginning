package net.ty.createcraftedbeginning.api.events;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Posted on {@link NeoForge#EVENT_BUS} when incoming gas differs from the gas at a pipe inlet
 * in type or data components. The attempted transfer moves no gas, whether or not the event is canceled.
 *
 * <p>Cancel the event to keep the block at the collision position. Otherwise the collision destroys
 * the block with drops enabled, then places the replacement selected by {@link #setState(BlockState)},
 * if any. A {@code null} replacement (the default) skips placement, not destruction.</p>
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasCollisionEvent extends Event implements ICancellableEvent {
    private final GasStack firstGasStack;
    private final GasStack secondGasStack;
    private final Level level;
    private final BlockPos pos;

    @Nullable
    private BlockState state;

    public GasCollisionEvent(Level level, BlockPos pos, GasStack firstGasStack, GasStack secondGasStack, @Nullable BlockState state) {
        this.level = level;
        this.pos = pos.immutable();
        this.firstGasStack = firstGasStack.copy();
        this.secondGasStack = secondGasStack.copy();
        this.state = state;
    }

    public static void handleCollision(Level level, BlockPos pos, GasStack firstGasStack, GasStack secondGasStack) {
        GasCollisionEvent event = new GasCollisionEvent(level, pos, firstGasStack, secondGasStack, null);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return;
        }

        level.destroyBlock(pos, true);
        if (event.state == null) {
            return;
        }

        level.setBlockAndUpdate(pos, event.state);
    }

    public Level getLevel() {
        return level;
    }

    public BlockPos getPos() {
        return pos;
    }

    /** Returns the proposed replacement, not the block state currently in the world. */
    @Nullable
    public BlockState getState() {
        return state;
    }

    public void setState(@Nullable BlockState state) {
        this.state = state;
    }

    /** Returns a copy of the gas already stored at the inlet. */
    @SuppressWarnings("unused")
    public GasStack getFirstGasStack() {
        return firstGasStack.copy();
    }

    /** Returns a copy of the gas offered by this transfer. */
    @SuppressWarnings("unused")
    public GasStack getSecondGasStack() {
        return secondGasStack.copy();
    }
}
