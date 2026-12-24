package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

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
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform.Sided;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberWait.PressureWarning;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshMount;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshSlot;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.behaviour.OverpressureBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.overpressure.PressureRuptureService;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.OverpressureReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips.Snapshot;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Set;

import static java.lang.Math.clamp;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberMode.EXTRACTION;
import static net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberMode.INJECTION;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasExchangeChamberBlockEntity extends SmartBlockEntity implements FilterMeshMount, IHaveGoggleInformation, IHaveHoveringInformation, ThresholdSwitchObservable, GasInventoryIdentifierProvider, GasStorageReadoutSource, OverpressureReadoutSource {
    static final int WORK_DISTANCE = 2;

    private final GasExchangeChamberOperationState operation;
    private final FilterMeshSlot filter;
    private final GasExchangeChamberDisplay display;
    private final GasExchangeChamberController controller;
    private final GasExchangeChamberSerialization serialization;

    private ScrollOptionBehaviour<GasExchangeChamberMode> mode;
    private OverpressureBehaviour overpressureBehaviour;
    private SmartGasTankBehaviour tankBehaviour;
    private GasHandler exposedGasHandler;
    private boolean targetCheckScheduled = true;
    private boolean clientFilterLocked;

    public GasExchangeChamberBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        GasExchangeChamberVisualState visualState = new GasExchangeChamberVisualState();
        operation = new GasExchangeChamberOperationState();
        filter = new FilterMeshSlot();
        display = new GasExchangeChamberDisplay(this);
        GasExchangeChamberOperationPlanner operationPlanner = new GasExchangeChamberOperationPlanner(this, filter);
        GasExchangeChamberBeltProcessor beltProcessor = new GasExchangeChamberBeltProcessor(this, operation, filter, visualState, operationPlanner);
        GasExchangeChamberBasinProcessor basinProcessor = new GasExchangeChamberBasinProcessor(this, operation);
        GasExchangeChamberBlockProcessor blockProcessor = new GasExchangeChamberBlockProcessor(this, operation);
        controller = new GasExchangeChamberController(this, operation, beltProcessor, basinProcessor, blockProcessor, visualState);
        serialization = new GasExchangeChamberSerialization(this, operation, filter, visualState, display);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.GAS_EXCHANGE_CHAMBER.get(), (blockEntity, direction) -> direction == Direction.UP ? blockEntity.exposedGasHandler : null);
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
        tankBehaviour = SmartGasTankBehaviour.single(this, CCBConfig.server().machines.gasExchangeChamber.gasVolume.get() * GasUnits.LITERS_PER_KILOLITER, GasPressureLimits.HARD_PRESSURE_PA).whenTankUpdates(this::scheduleTargetCheck);
        behaviours.add(tankBehaviour);

        exposedGasHandler = tankBehaviour.getCapability();

        overpressureBehaviour = new OverpressureBehaviour(this, this::getCurrentGasPressurePa);
        behaviours.add(overpressureBehaviour);

        mode = new ScrollOptionBehaviour<>(GasExchangeChamberMode.class, CCBLang.translateDirect("gui.gas_exchange_chamber.mode"), this, new GasExchangeChamberModeSlot()) {
            @Override
            public void setValue(int value) {
                if (!isActive()) {
                    return;
                }

                super.setValue(value);
            }
        };
        mode.onlyActiveWhen(() -> !hasInstalledFilter());
        mode.withCallback(value -> {
            if (operation.isRunning() || operation.isReturning()) {
                return;
            }

            if (operation.getExtension() > 0) {
                operation.retract();
                return;
            }

            updateGasPort();
            scheduleTargetCheck();
        });
        behaviours.add(mode);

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
        if (level == null || level.isClientSide || isVirtual()) {
            return;
        }

        PressureWarning warning = controller.pollPressureWarning();
        if (display.getPressureWarning() == warning) {
            return;
        }

        display.setPressureWarning(warning);
        sendData();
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
        mode.value = clamp(mode.getValue(), INJECTION.ordinal(), EXTRACTION.ordinal());
        serialization.read(compoundTag, provider, clientPacket);
        if (operation.isRunning()) {
            return;
        }

        updateGasPort();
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

        Block.popResource(level, worldPosition, filter.remove());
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
        return super.createRenderBoundingBox().expandTowards(0, -WORK_DISTANCE, 0);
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
    public boolean hasInstalledFilter() {
        return filter.hasInstalledFilter();
    }

    @Override
    public boolean isFilterLocked() {
        if (level == null || !level.isClientSide) {
            return operation.isRunning();
        }

        return clientFilterLocked;
    }

    @Override
    public boolean installFilter(ItemStack stack) {
        if (isFilterLocked() || !filter.install(stack)) {
            return false;
        }

        updateGasPort();
        scheduleTargetCheck();
        notifyUpdate();
        return true;
    }

    @Override
    public ItemStack exchangeInstalledFilter(ItemStack replacement) {
        if (!hasInstalledFilter() || isFilterLocked()) {
            return ItemStack.EMPTY;
        }

        ItemStack previous = filter.exchange(replacement);
        if (previous.isEmpty()) {
            return ItemStack.EMPTY;
        }

        updateGasPort();
        scheduleTargetCheck();
        notifyUpdate();
        return previous;
    }

    @Internal
    public SmartGasTankBehaviour getGasTankBehaviour() {
        return tankBehaviour;
    }

    float getRenderedExtension(float partialTicks) {
        return operation.renderedExtension(partialTicks);
    }

    ItemStack getInstalledFilter() {
        return filter.getInstalledFilter();
    }

    boolean isModeButtonHit(BlockHitResult hit) {
        if (!mode.isActive()) {
            return false;
        }

        if (mode.getSlotPositioning() instanceof Sided slot) {
            slot.fromSide(hit.getDirection());
        }

        return mode.testHit(hit.getLocation());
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

    int getFanProcessingTicks() {
        if (level == null) {
            return 0;
        }

        return GasExchangeChamberOperationState.fanProcessingTicks(getGasTank(), AtmosphereStateResolver.resolvePressurePa(level, worldPosition));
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

    boolean isExtracting() {
        if (operation.isRunning()) {
            return operation.isExtracting();
        }

        return !hasInstalledFilter() && mode.get() == EXTRACTION;
    }

    void settleBatch(Runnable settlement) {
        tankBehaviour.beginMutation();
        try {
            settlement.run();
        }
        finally {
            boolean tankChanged = tankBehaviour.endMutation();
            boolean reverse = operation.isExtracting() != (!hasInstalledFilter() && mode.get() == EXTRACTION);
            operation.finishBatch();
            if (reverse) {
                operation.retract();
            }
            if (tankChanged) {
                tankBehaviour.sendDataImmediately();
            }
            else {
                scheduleTargetCheck();
                notifyUpdate();
            }
        }
    }

    void cancelBatch() {
        operation.finishBatch();
        operation.retract();
        scheduleTargetCheck();
        notifyUpdate();
    }

    void onNozzleReturned() {
        updateGasPort();
        scheduleTargetCheck();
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

    private void updateGasPort() {
        if (isExtracting()) {
            tankBehaviour.forbidInsertion();
            return;
        }

        tankBehaviour.allowInsertion();
    }
}
