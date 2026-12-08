package net.ty.createcraftedbeginning.content.opticalpower.laseremitter;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.LaserBeamTracker;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerConsumerBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerNetworkManager;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class LaserEmitterBlockEntity extends SmartBlockEntity implements OpticalPowerConsumerBlockEntity, IHaveGoggleInformation {
    private final LaserEmitterController controller;
    private final LaserBeamTracker beam;
    private LaserEmitterAdvancements advancements;
    private LaserEmitterRangeBehaviour range;

    public LaserEmitterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        controller = new LaserEmitterController(this);
        beam = new LaserBeamTracker(this, this::getBeamRange, controller::getAllocatedFluxLm, hit -> advancements.published(hit));
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        advancements = new LaserEmitterAdvancements(this);
        behaviours.add(advancements);
        range = new LaserEmitterRangeBehaviour(this);
        behaviours.add(range);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level == null || level.isClientSide) {
            return;
        }

        OpticalPowerNetworkManager.registerConsumer(level, worldPosition);
    }

    @Override
    public void onChunkUnloaded() {
        beam.detach();
        super.onChunkUnloaded();
    }

    @Override
    public void invalidate() {
        beam.detach();
        super.invalidate();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide) {
            return;
        }

        OpticalPowerNetworkManager.requestConsumerRebuildIfUnassigned(level, worldPosition);
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (!clientPacket) {
            return;
        }

        LaserEmitterSerialization.writeClientFlux(compoundTag, controller.getAllocatedFluxLm());
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        if (clientPacket && !LaserEmitterSerialization.tryReadClient(compoundTag, controller)) {
            return;
        }

        super.read(compoundTag, provider, clientPacket);
    }

    @Override
    public void applyNetworkAllocation(double fluxLm, BooleanSupplier allocationValidity) {
        controller.applyAllocation(fluxLm, allocationValidity);
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        beam.supply(serverLevel, fluxLm > 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        LaserEmitterDisplay.appendGoggleTooltip(tooltip, controller.getAllocatedFluxLm());
        return true;
    }

    @OnlyIn(Dist.CLIENT)
    public void setPonderFlux(double fluxLm) {
        PonderLaser.setFlux(this, fluxLm);
    }

    public @Nullable StraightLaserHit queryStraightBeam() {
        return beam.query();
    }

    public @Nullable StraightLaserBeam getActiveStraightBeam() {
        return beam.current();
    }

    @Internal
    public StraightLaserHit previewPath(ServerLevel world) {
        return beam.preview(world);
    }

    @Internal
    public int getBeamRange() {
        return range.getValue();
    }

    void beamRangeChanged() {
        beam.enqueue();
    }
}
