package net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.api.packager.InventoryIdentifier;
import com.simibubi.create.api.packager.InventoryIdentifier.MultiFace;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchObservable;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.logistics.GasInventoryIdentifierProvider;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshMount;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.behaviour.OverpressureBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.overpressure.PressureRuptureService;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.OverpressureReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips.Snapshot;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Set;

import static net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberOperationState.OperationType.FAN_PROCESSING;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasInjectionChamberBlockEntity extends SmartBlockEntity implements FilterMeshMount, IHaveGoggleInformation, IHaveHoveringInformation, ThresholdSwitchObservable, GasInventoryIdentifierProvider, GasStorageReadoutSource, OverpressureReadoutSource {
    static final int NOZZLE_TIME = 15;
    static final int NOZZLE_PART_TIME = 15;
    static final int NOZZLE_IDLE_TIME = 5;
    static final int PROCESSING_TIME = 60;
    static final int INJECTION_EXECUTION_TICK = PROCESSING_TIME - NOZZLE_TIME - NOZZLE_PART_TIME - NOZZLE_IDLE_TIME;

    private final GasInjectionChamberOperationState operation;
    private final FilterMeshSlot filter;
    private final GasInjectionChamberDisplay display;
    private final GasInjectionChamberController controller;
    private final GasInjectionChamberSerialization serialization;

    private OverpressureBehaviour overpressureBehaviour;
    private SmartGasTankBehaviour tankBehaviour;
    private GasHandler exposedGasHandler;
    private boolean targetCheckScheduled = true;
    private boolean clientFilterLocked;

    public GasInjectionChamberBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        GasInjectionChamberVisualState visualState = new GasInjectionChamberVisualState();
        operation = new GasInjectionChamberOperationState();
        filter = new FilterMeshSlot();
        display = new GasInjectionChamberDisplay(this, operation);
        GasInjectionChamberOperationPlanner operationPlanner = new GasInjectionChamberOperationPlanner(this, filter);
        GasInjectionChamberBeltProcessor beltProcessor = new GasInjectionChamberBeltProcessor(this, operation, filter, visualState, operationPlanner);
        GasInjectionChamberBasinProcessor basinProcessor = new GasInjectionChamberBasinProcessor(this, operation);
        GasInjectionChamberBlockProcessor blockProcessor = new GasInjectionChamberBlockProcessor(this, operation);
        controller = new GasInjectionChamberController(this, operation, beltProcessor, basinProcessor, blockProcessor, visualState);
        serialization = new GasInjectionChamberSerialization(this, operation, filter, visualState, display);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.GAS_INJECTION_CHAMBER.get(), (blockEntity, direction) -> direction == Direction.UP ? blockEntity.exposedGasHandler : null);
    }

    @Override
    public @Nullable Snapshot getOverpressureReadout() {
        OverpressureBehaviour overpressure = BlockEntityBehaviour.get(this, OverpressureBehaviour.TYPE);
        if (overpressure == null) {
            return null;
        }

        SmartGasTankBehaviour tank = BlockEntityBehaviour.get(this, SmartGasTankBehaviour.TYPE);
        if (tank == null) {
            return null;
        }

        return OverpressureTooltips.snapshot(overpressure, tank.getCapability());
    }

    @Override
    public GasStorageReadout getGasStorageReadout() {
        return GasStorageReadout.PRESSURE_ONLY;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        tankBehaviour = SmartGasTankBehaviour.single(this, CCBConfig.server().machines.gasInjectionChamber.gasVolume.get() * GasUnits.LITERS_PER_KILOLITER, GasPressureLimits.HARD_PRESSURE_PA).whenTankUpdates(this::scheduleTargetCheck);
        behaviours.add(tankBehaviour);

        exposedGasHandler = tankBehaviour.getCapability();

        overpressureBehaviour = new OverpressureBehaviour(this, this::getCurrentGasPressurePa);
        behaviours.add(overpressureBehaviour);

        BeltProcessingBehaviour beltProcessing = new BeltProcessingBehaviour(this).whenItemEnters(this::onItemEntered).whileItemHeld(this::onItemHeld);
        behaviours.add(beltProcessing);
    }

    @Override
    public void tick() {
        super.tick();
        if (ruptureIfOverstressed()) {
            return;
        }

        controller.tick();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        scheduleTargetCheck();
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        serialization.write(compoundTag, provider, clientPacket);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        serialization.read(compoundTag, provider, clientPacket);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        invalidateCapabilities();
    }

    @Override
    public void destroy() {
        super.destroy();
        if (level == null || level.isClientSide || !filter.hasInstalledFilter()) {
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, worldPosition, () -> Block.popResource(level, worldPosition, filter.remove()));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return display.addToGoggleTooltip(tooltip);
    }

    @Override
    public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return display.addToTooltip(tooltip);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().expandTowards(0, -2, 0);
    }

    @Override
    public int getMaxValue() {
        return display.getMaxValue();
    }

    @Override
    public int getMinValue() {
        return 0;
    }

    @Override
    public int getCurrentValue() {
        return display.getCurrentValue();
    }

    @Override
    public MutableComponent format(int value) {
        return display.format(value);
    }

    @Override
    public @Nullable InventoryIdentifier getGasInventoryIdentifier(Direction direction) {
        if (direction != Direction.UP) {
            return null;
        }

        return new MultiFace(worldPosition, Set.of(Direction.UP));
    }

    @Override
    public void onFilterInstalledBy(Player player) {
        CCBAdvancements.PROCESSING_BY_PARTICLE_2_0.awardTo(player);
    }

    @Override
    public boolean hasInstalledFilter() {
        return filter.hasInstalledFilter();
    }

    @Override
    public boolean isFilterLocked() {
        if (level == null || !level.isClientSide) {
            return operation.type == FAN_PROCESSING;
        }

        return clientFilterLocked;
    }

    @Override
    public boolean installFilter(ItemStack stack) {
        if (!filter.install(stack)) {
            return false;
        }

        setChanged();
        notifyUpdate();
        return true;
    }

    @Override
    public ItemStack removeInstalledFilter() {
        if (!filter.hasInstalledFilter() || isFilterLocked()) {
            return ItemStack.EMPTY;
        }

        ItemStack removedFilter = filter.remove();
        setChanged();
        notifyUpdate();
        return removedFilter;
    }

    @Internal
    public SmartGasTankBehaviour getGasTankBehaviour() {
        return tankBehaviour;
    }

    float getRenderedProcessingTicks(float partialTicks) {
        return display.getRenderedProcessingTicks(partialTicks);
    }

    ItemStack getInstalledFilter() {
        return filter.getInstalledFilter();
    }

    void scheduleTargetCheck() {
        if (level != null && level.isClientSide) {
            return;
        }

        targetCheckScheduled = true;
    }

    boolean consumeTargetCheckScheduled() {
        if (!targetCheckScheduled) {
            return false;
        }

        targetCheckScheduled = false;
        return true;
    }

    GasPressureCompartment getGasTank() {
        return tankBehaviour.getPrimaryHandler();
    }

    GasStack getGasInTank() {
        return getGasTank().getGasStack();
    }

    OverpressureBehaviour getOverpressureBehaviour() {
        return overpressureBehaviour;
    }

    void setClientFilterLocked(boolean locked) {
        clientFilterLocked = locked;
    }

    void clearOperationState() {
        operation.clearTransientOperation();
        clientFilterLocked = false;
    }

    private boolean ruptureIfOverstressed() {
        if (level == null || level.isClientSide || overpressureBehaviour.getFailureReadyChannel() < 0) {
            return false;
        }

        PressureRuptureService.rupture(level, worldPosition, getGasTank());
        return true;
    }

    private long getCurrentGasPressurePa() {
        if (tankBehaviour == null) {
            return GasPressure.VACUUM_PA;
        }

        return tankBehaviour.getPrimaryHandler().getPressurePa();
    }

    private ProcessingResult onItemEntered(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        return controller.onItemEntered(transported, handler);
    }

    private ProcessingResult onItemHeld(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler) {
        return controller.onItemHeld(transported, handler);
    }
}
