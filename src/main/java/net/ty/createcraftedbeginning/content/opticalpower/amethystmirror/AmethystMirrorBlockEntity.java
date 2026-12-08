package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.compat.sable.AmethystMirrorCollisionWorld;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlockEntity;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystMirrorBlockEntity extends SmartBlockEntity implements TransformableBlockEntity, IHaveGoggleInformation {
    private Quaternionf rotation;
    private @Nullable Quaternionf previewRotation;
    private final Quaternionf geometryRotation;
    private AmethystMirrorShape outlineShape;
    private @Nullable AmethystMirrorGeometry plannedGeometry;
    private final Quaternionf collisionRotation;
    private AmethystMirrorCollisionShape collisionShape;

    public AmethystMirrorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        rotation = state.getValue(AmethystMirrorBlock.FACING).getRotation();
        geometryRotation = new Quaternionf(rotation);
        AmethystMirrorGeometry geometry = AmethystMirrorGeometry.create(rotation);
        outlineShape = new AmethystMirrorShape(geometry);
        collisionRotation = new Quaternionf(rotation);
        collisionShape = new AmethystMirrorCollisionShape(geometry);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        AmethystMirrorCollisionWorld.update(this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        AmethystMirrorCollisionWorld.update(this);
    }

    @Override
    public void notifyUpdate() {
        super.notifyUpdate();
        rotationChanged();
        AmethystMirrorCollisionWorld.update(this);
    }

    @Override
    public void transform(BlockEntity be, StructureTransform transform) {
        if (level == null) {
            return;
        }

        rotation = AmethystMirrorSerialization.transformRotation(getBlockState().getValue(AmethystMirrorBlock.FACING), rotation, transform);
        notifyUpdate();
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(0.25);
    }

    @Override
    public void writeSafe(CompoundTag compoundTag, Provider provider) {
        super.writeSafe(compoundTag, provider);
        AmethystMirrorSerialization.writeRotation(getBlockState().getValue(AmethystMirrorBlock.FACING), rotation, compoundTag);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        AmethystMirrorDisplay.appendGoggleTooltip(tooltip, getRotation());
        return true;
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        AmethystMirrorSerialization.writeRotation(getBlockState().getValue(AmethystMirrorBlock.FACING), rotation, compoundTag);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        Quaternionf stored = AmethystMirrorSerialization.readStoredRotation(getBlockState().getValue(AmethystMirrorBlock.FACING), compoundTag);
        if (!stored.equals(rotation)) {
            rotation = stored;
            rotationChanged();
        }
        AmethystMirrorCollisionWorld.update(this);
    }

    @Internal
    public AmethystMirrorGeometry opticalGeometry() {
        if (plannedGeometry != null) {
            return plannedGeometry;
        }

        return AmethystMirrorGeometry.create(rotation);
    }

    @Internal
    public AmethystMirrorCollisionShape getPhysicalShape() {
        if (collisionRotation.equals(rotation)) {
            return collisionShape;
        }

        collisionRotation.set(rotation);
        collisionShape = new AmethystMirrorCollisionShape(AmethystMirrorGeometry.create(rotation));
        return collisionShape;
    }

    Quaternionf getRotation() {
        if (previewRotation != null) {
            return new Quaternionf(previewRotation);
        }

        return new Quaternionf(rotation);
    }

    void rotateLocal(boolean horizontalAxis, double degrees) {
        if (horizontalAxis) {
            rotation.rotateX((float) Math.toRadians(degrees));
        }
        else {
            rotation.rotateY((float) Math.toRadians(degrees));
        }
        rotation.normalize();
        notifyUpdate();
    }

    void setPlacementRotation(Quaternionf pose) {
        rotation = new Quaternionf(pose);
        notifyUpdate();
    }

    StraightLaserHit traceAim(Quaternionf candidate, LaserEmitterBlockEntity source, ServerLevel world) {
        AmethystMirrorGeometry previous = plannedGeometry;
        plannedGeometry = AmethystMirrorGeometry.create(candidate);
        try {
            return source.previewPath(world);
        }
        finally {
            plannedGeometry = previous;
        }
    }

    AmethystMirrorShape getOutlineShape() {
        Quaternionf current = rotation;
        if (previewRotation != null) {
            current = previewRotation;
        }
        if (geometryRotation.equals(current)) {
            return outlineShape;
        }

        geometryRotation.set(current);
        outlineShape = new AmethystMirrorShape(AmethystMirrorGeometry.create(current));
        return outlineShape;
    }

    Quaternionf getStoredRotation() {
        return new Quaternionf(rotation);
    }

    void setPreviewRotation(@Nullable Quaternionf preview) {
        previewRotation = preview;
        VisualizationHelper.queueUpdate(this);
    }

    private void rotationChanged() {
        if (level instanceof ServerLevel server) {
            LaserOpticBlock.opticsChanged(server, worldPosition);
        }
        else if (level != null && previewRotation == null) {
            VisualizationHelper.queueUpdate(this);
        }
    }
}
