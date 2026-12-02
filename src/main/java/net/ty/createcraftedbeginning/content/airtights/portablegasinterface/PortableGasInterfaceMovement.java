package net.ty.createcraftedbeginning.content.airtights.portablegasinterface;

import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceMovement;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ActorVisual;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class PortableGasInterfaceMovement extends PortableStorageInterfaceMovement {
    private static final String COMPOUND_KEY_WORKING_POSITION = "WorkingPosition";
    private static final double ACTIVE_OFFSET_BLOCKS = 1.85;
    private static final double MAX_CARRIAGE_SPEED = 0.25;
    private static final int HEARTBEAT_TICKS = 2;
    private static final float EXTENSION_PER_TICK = 0.25F;

    static boolean isActorLit(LerpedFloat animation) {
        return animation.getChaseTarget() > 0 && animation.settled();
    }

    private static @Nullable PortableGasInterfaceBlockEntity getStationaryInterfaceAt(Level level, BlockPos interfacePos, BlockState movingState, Direction facing) {
        if (level instanceof ServerLevel server && !GasNetworkChunks.isLoaded(server, interfacePos)) {
            return null;
        }

        if (!(level.getBlockEntity(interfacePos) instanceof PortableGasInterfaceBlockEntity stationary)) {
            return null;
        }

        BlockState stationaryState = stationary.getBlockState();
        if (stationaryState.getBlock() != movingState.getBlock() || stationaryState.getValue(PortableGasInterfaceBlock.FACING) != facing.getOpposite()) {
            return null;
        }

        if (stationary.isPowered()) {
            return null;
        }

        return stationary;
    }

    private static Optional<Direction> getValidFacing(MovementContext context) {
        Vec3 localFacing = Vec3.atLowerCornerOf(context.state.getValue(PortableGasInterfaceBlock.FACING).getNormal());
        Vec3 rotatedFacing = context.rotation.apply(localFacing);
        Direction worldFacing = Direction.getNearest(rotatedFacing.x, rotatedFacing.y, rotatedFacing.z);
        if (rotatedFacing.distanceTo(Vec3.atLowerCornerOf(worldFacing.getNormal())) > 0.5F) {
            return Optional.empty();
        }

        return Optional.of(worldFacing);
    }

    private static boolean shouldStall(MovementContext context, Vec3 targetPosition, boolean isOnCarriage) {
        if (context.stall || isOnCarriage) {
            return false;
        }

        Vec3 nextPosition = context.position.add(context.motion);
        return context.position.closerThan(targetPosition, targetPosition.distanceTo(nextPosition));
    }

    private static boolean updateDock(MovementContext context, PortableGasInterfaceBlockEntity dock, Direction facing) {
        if (context.world.isClientSide) {
            if (!dock.isDockedBy(context.contraption, context.localPos)) {
                return false;
            }

            getAnimation(context).chase(dock.getDistance() * 0.5F, EXTENSION_PER_TICK, Chaser.LINEAR);
            return true;
        }

        Vec3 center = Vec3.atCenterOf(dock.getBlockPos());
        if (!dock.isDockedBy(context.contraption, context.localPos)) {
            Vec3 offset = VecHelper.project(center.subtract(context.position), Vec3.atLowerCornerOf(facing.getNormal()));
            if (!dock.tryDock(context.contraption, context.localPos, (float) (offset.length() + ACTIVE_OFFSET_BLOCKS - 1))) {
                return false;
            }
        }

        dock.keepAlive = HEARTBEAT_TICKS;
        if (!dock.isTransferring()) {
            context.stall = false;
            return true;
        }

        if (shouldStall(context, center, context.contraption instanceof CarriageContraption)) {
            context.stall = true;
        }
        return true;
    }

    @Override
    public Vec3 getActiveAreaOffset(MovementContext context) {
        return Vec3.atLowerCornerOf(context.state.getValue(PortableGasInterfaceBlock.FACING).getNormal()).scale(ACTIVE_OFFSET_BLOCKS);
    }

    @Nullable
    @Override
    public ActorVisual createVisual(VisualizationContext visualizationContext, VirtualRenderWorld virtualLevel, MovementContext movementContext) {
        return new PortableGasInterfaceActorVisual(visualizationContext, virtualLevel, movementContext);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void renderInContraption(MovementContext context, VirtualRenderWorld virtualLevel, ContraptionMatrices matrices, MultiBufferSource bufferSource) {
        if (VisualizationManager.supportsVisualization(context.world)) {
            return;
        }

        PortableGasInterfaceRenderer.renderInContraption(context, virtualLevel, matrices, bufferSource);
    }

    @Override
    public void visitNewPosition(MovementContext context, BlockPos pos) {
        findInterface(context, pos);
    }

    @Override
    public void tick(MovementContext context) {
        if (context.world.isClientSide) {
            getAnimation(context).tickChaser();
        }

        findInterface(context, BlockPos.containing(context.position));
    }

    @Override
    protected boolean findInterface(MovementContext context, BlockPos pos) {
        if (context.contraption instanceof CarriageContraption carriage && (!carriage.notInPortal() || context.motion.lengthSqr() > MAX_CARRIAGE_SPEED * MAX_CARRIAGE_SPEED)) {
            reset(context);
            return false;
        }

        Optional<Direction> validFacing = getValidFacing(context);
        if (validFacing.isEmpty()) {
            reset(context);
            return false;
        }

        Direction facing = validFacing.get();
        BlockPos far = pos.relative(facing);
        if (context.data.contains(COMPOUND_KEY_WORKING_POSITION)) {
            BlockPos previous = NBTHelper.readBlockPos(context.data, COMPOUND_KEY_WORKING_POSITION);
            if (previous.equals(pos) || previous.equals(far)) {
                PortableGasInterfaceBlockEntity dock = getStationaryInterfaceAt(context.world, previous, context.state, facing);
                if (dock != null && updateDock(context, dock, facing)) {
                    return true;
                }
            }

            reset(context);
        }

        for (int offset = 0; offset < 2; offset++) {
            BlockPos candidate = pos.relative(facing, offset);
            PortableGasInterfaceBlockEntity dock = getStationaryInterfaceAt(context.world, candidate, context.state, facing);
            if (dock == null || !updateDock(context, dock, facing)) {
                continue;
            }

            context.data.put(COMPOUND_KEY_WORKING_POSITION, NbtUtils.writeBlockPos(candidate));
            return true;
        }

        reset(context);
        return false;
    }

    @Override
    public void stopMoving(MovementContext context) {
        reset(context);
    }

    @Override
    public void reset(MovementContext context) {
        if (context.world instanceof ServerLevel server && context.data.contains(COMPOUND_KEY_WORKING_POSITION)) {
            BlockPos pos = NBTHelper.readBlockPos(context.data, COMPOUND_KEY_WORKING_POSITION);
            if (GasNetworkChunks.isLoaded(server, pos) && server.getBlockEntity(pos) instanceof PortableGasInterfaceBlockEntity dock && dock.isDockedBy(context.contraption, context.localPos)) {
                dock.releaseDock();
            }
        }

        context.data.remove(COMPOUND_KEY_WORKING_POSITION);
        context.stall = false;
        if (!context.world.isClientSide) {
            return;
        }

        getAnimation(context).chase(0, EXTENSION_PER_TICK, Chaser.LINEAR);
    }
}
