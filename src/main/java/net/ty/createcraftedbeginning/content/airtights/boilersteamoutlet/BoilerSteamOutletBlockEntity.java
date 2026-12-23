package net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet;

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
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.visual.GasStorageObservationSource;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BoilerSteamOutletBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, GasStorageReadoutSource, GasStorageObservationSource {
    private static final int LAZY_TICK_RATE = 20;

    private final BoilerSteamOutletController controller;
    private final SteamOutletGasHandler exposedGasHandler;
    private final BoilerSteamOutletDisplay display;

    public BoilerSteamOutletBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        controller = new BoilerSteamOutletController(this);
        exposedGasHandler = new SteamOutletGasHandler(this);
        display = new BoilerSteamOutletDisplay(this);
        setLazyTickRate(LAZY_TICK_RATE);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.BOILER_STEAM_OUTLET.get(), (outlet, direction) -> {
            BlockState state = outlet.getBlockState();
            if (!BoilerSteamOutletBlock.isActive(state) || direction != BoilerSteamOutletBlock.getFacing(state)) {
                return null;
            }

            return outlet.exposedGasHandler;
        });
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        controller.tickServer();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        controller.lazyTickServer();
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        controller.write(compoundTag, clientPacket);
        exposedGasHandler.write(compoundTag);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        controller.read(compoundTag, clientPacket);
        exposedGasHandler.read(compoundTag);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        invalidateCapabilities();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        display.appendGoggleTooltip(tooltip, controller.getSteamGenerationRatio(), exposedGasHandler);
        return true;
    }

    @Override
    public BoilerSteamOutletBlockEntity getGasStorageOwner() {
        return this;
    }

    @Override
    public boolean includeGasStorageCapabilities() {
        return false;
    }

    @Override
    public List<GasHandler> getAdditionalObservedGasHandlers() {
        return List.of(exposedGasHandler);
    }

    @Override
    public GasStorageReadout getGasStorageReadout() {
        return GasStorageReadout.PRESSURE_ONLY;
    }

    void steamChanged() {
        setChanged();
        if (level instanceof ServerLevel server) {
            SegmentGasNetworkRuntime.portStorageChanged(server, worldPosition, exposedGasHandler);
        }
    }

    @Nullable GasTransferSnapshot captureExtraction() {
        return controller.captureExtraction();
    }

    void recordExtraction(GasStack drained, GasAction action) {
        controller.recordExtraction(drained, action);
    }

    void restoreExtraction(GasStack restored, GasAction action) {
        controller.restoreExtraction(restored, action);
    }

    void stopProduction() {
        controller.stopProduction();
    }

    void ensureCurrentTick() {
        controller.ensureCurrentTick();
    }

    void addProducedSteam(long amount) {
        exposedGasHandler.addProducedSteam(amount);
    }
}
