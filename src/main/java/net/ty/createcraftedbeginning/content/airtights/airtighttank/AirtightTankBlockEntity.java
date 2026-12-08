package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchObservable;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightengine.airtightassemblydriver.AirtightAssemblyDriverCore;
import net.ty.createcraftedbeginning.gas.behaviour.OverpressureBehaviour;
import net.ty.createcraftedbeginning.gas.multiblock.GasTankMultiblockConnectivity;
import net.ty.createcraftedbeginning.gas.multiblock.GasTankMultiblockPart;
import net.ty.createcraftedbeginning.gas.multiblock.OverpressureMultiblockPart;
import net.ty.createcraftedbeginning.gas.overpressure.PressureRuptureService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.GasTankState;
import net.ty.createcraftedbeginning.gas.storage.SmartGasTank;
import net.ty.createcraftedbeginning.gas.visual.GasPressureDisplayScale;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.OverpressureReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips.Snapshot;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightTankBlockEntity extends AbstractAirtightTankBlockEntity implements IHaveGoggleInformation, IHaveHoveringInformation, ChamberGasTank, ThresholdSwitchObservable, OverpressureMultiblockPart, GasStorageReadoutSource, OverpressureReadoutSource {
    private static final float TANK_GAUGE_ZERO_PRESSURE_ANGLE = 85;
    private static final float TANK_GAUGE_MAX_PRESSURE_ANGLE = -85;
    private static final float TANK_GAUGE_CHASE_SPEED = 0.2F;
    private final AirtightAssemblyDriverCore driverCore;
    private final AirtightTankStorageController storageController;
    private final AirtightTankDisplay display;
    private final AirtightTankSerialization serialization;
    private final LerpedFloat tankGaugeNeedle;
    private OverpressureBehaviour overpressureBehaviour;
    private final boolean[] tankGaugeOccluded = new boolean[4];
    private boolean tankGaugeInstalled;
    private boolean loadingAssemblySnapshot;
    private boolean rupturing;

    public AirtightTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        driverCore = new AirtightAssemblyDriverCore();
        storageController = new AirtightTankStorageController(this);
        display = new AirtightTankDisplay(this);
        serialization = new AirtightTankSerialization(this, storageController);
        tankGaugeNeedle = LerpedFloat.linear().startWithValue(TANK_GAUGE_ZERO_PRESSURE_ANGLE);
        initializeTank(new SmartGasTank(getVolumePerBlock(), GasPressureLimits.HARD_PRESSURE_PA, this::onTankStateChanged));
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.AIRTIGHT_TANK.get(), (tank, ignoredDirection) -> tank.getCapability());
    }

    public static int getConfiguredMaxLength() {
        return configuredMaxLength();
    }

    public static int getConfiguredMaxWidth() {
        return configuredMaxWidth();
    }

    public static BlockPos offsetInMulti(BlockPos origin, Axis axis, int lengthOffset, int uOffset, int vOffset) {
        return switch (axis) {
            case X -> origin.offset(lengthOffset, uOffset, vOffset);
            case Y -> origin.offset(uOffset, lengthOffset, vOffset);
            case Z -> origin.offset(uOffset, vOffset, lengthOffset);
        };
    }

    static long getVolumePerBlock() {
        return CCBConfig.server().machines.airtightTank.gasVolumePerBlock.get() * GasUnits.LITERS_PER_KILOLITER;
    }

    private static boolean areTankChunksLoaded(Level world, BlockPos origin, BlockPos end) {
        return ChunkPos.rangeClosed(new ChunkPos(origin), new ChunkPos(end)).allMatch(chunk -> world.isLoaded(chunk.getMiddleBlockPosition(origin.getY())));
    }

    @Override
    public @Nullable Snapshot getOverpressureReadout() {
        AirtightTankBlockEntity controller = getControllerBE();
        if (controller == null) {
            return null;
        }

        OverpressureBehaviour overpressure = BlockEntityBehaviour.get(controller, OverpressureBehaviour.TYPE);
        if (overpressure == null) {
            return null;
        }

        return OverpressureTooltips.snapshot(overpressure, controller.getTankInventory());
    }

    @Override
    public GasStorageReadout getGasStorageReadout() {
        return GasStorageReadout.PRESSURE_ONLY;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        overpressureBehaviour = new OverpressureBehaviour(this, this::isController, this::getCurrentGasPressurePa);
        behaviours.add(overpressureBehaviour);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        BlockPos previousPos = getLastKnownPos();
        if (level == null || level.isClientSide || previousPos != null && !previousPos.equals(worldPosition)) {
            return;
        }

        AirtightTankBlockEntity controller = getControllerBE();
        if (controller == null || !controller.isController() || controller.getTotalTankSize() == 1) {
            return;
        }

        if (controller != this && tankGaugeInstalled == controller.tankGaugeInstalled) {
            return;
        }

        controller.synchronizeTankGaugeAttachment();
    }

    @Override
    public void tick() {
        releasePendingOverflow();
        super.tick();
        ruptureIfOverstressed();
    }

    @Override
    protected AABB createRenderBoundingBox() {
        AABB bounds = super.createRenderBoundingBox();
        if (!tankGaugeInstalled || !isController()) {
            return bounds;
        }

        return bounds.inflate(0.25, 0, 0.25);
    }

    @Override
    public GasTank getTankInventory() {
        return (GasTank) super.getTankInventory();
    }

    @Override
    protected void resetTankBeforeControllerRemoval(boolean keepFluids) {
        storageController.resizeToBlocks(1);
    }

    @Override
    void tickController() {
        driverCore.tick(this);
        if (level == null || !level.isClientSide || !tankGaugeInstalled) {
            return;
        }

        tankGaugeNeedle.chase(getTankGaugeTargetAngle(), TANK_GAUGE_CHASE_SPEED, Chaser.EXP);
        tankGaugeNeedle.tickChaser();
    }

    @Override
    void afterMultiUpdated() {
        overpressureBehaviour.restartStabilizationGrace();
        synchronizeTankGaugeAttachment();
        updateTankState();
    }

    @Override
    void afterControllerStateCleared(boolean keepFluids) {
        overpressureBehaviour.restartStabilizationGrace();
        driverCore.reset();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        updateTankGaugeOcclusion();
    }

    @Override
    public void notifyUpdate() {
        if (loadingAssemblySnapshot) {
            return;
        }

        super.notifyUpdate();
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        serialization.write(compoundTag, provider, clientPacket);
    }

    @Override
    public void saveToItem(ItemStack stack, Provider registries) {
        if (!stack.is(getBlockState().getBlock().asItem())) {
            super.saveToItem(stack, registries);
            return;
        }

        CompoundTag data = new CompoundTag();
        serialization.writePickedItem(data, registries);
        BlockItem.setBlockEntityData(stack, getType(), data);
        stack.applyComponents(collectComponents());
    }

    @Override
    public void writeSafe(CompoundTag compoundTag, Provider provider) {
        serialization.writeSafe(compoundTag);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        if (!clientPacket && serialization.applySchematicAppearance(compoundTag)) {
            return;
        }

        super.read(compoundTag, provider, clientPacket);
        serialization.read(compoundTag, provider, clientPacket);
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
    public void setTankBlockCount(int tank, int blocks) {
        storageController.resizeToBlocks(blocks);
    }

    @Override
    public void mergeTankStateFrom(GasTankMultiblockPart source) {
        storageController.mergeTankStateFrom(source);
    }

    @Override
    public GasStack prepareTankStateForSplit(int tank, boolean controllerRemoved) {
        return storageController.prepareTankStateForSplit();
    }

    @Override
    public void applySplitTankState(int tank, GasStack state, int remainingTankCount) {
        storageController.applySplitTankState(state, remainingTankCount);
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
    public double getMultiblockOverpressureStress() {
        return overpressureBehaviour.getStress();
    }

    @Override
    public void setMultiblockOverpressureStress(double stress) {
        overpressureBehaviour.setStress(stress);
    }

    @Override
    public void setExtraData(@Nullable Object data) {
        if (!(data instanceof Boolean installed)) {
            return;
        }

        setLocalTankGaugeInstalled(installed);
    }

    @Override
    public Object getExtraData() {
        return tankGaugeInstalled;
    }

    public void loadForAssemblyRecovery(CompoundTag tag, Provider provider) {
        boolean previousLoading = loadingAssemblySnapshot;
        loadingAssemblySnapshot = true;
        try {
            loadWithComponents(tag, provider);
        }
        finally {
            loadingAssemblySnapshot = previousLoading;
        }
    }

    public AirtightAssemblyDriverCore getCore() {
        return driverCore;
    }

    public boolean installTankGauge() {
        return setTankGaugeInstalled(true);
    }

    public boolean removeTankGauge() {
        return setTankGaugeInstalled(false);
    }

    public boolean hasTankGauge() {
        AirtightTankBlockEntity controller = getControllerBE();
        return controller != null && controller.tankGaugeInstalled;
    }

    OverpressureBehaviour getOverpressureBehaviour() {
        return overpressureBehaviour;
    }

    float getTankGaugeNeedleAngle(float partialTicks) {
        return tankGaugeNeedle.getValue(partialTicks);
    }

    boolean isTankGaugeOccluded(Direction direction) {
        return tankGaugeOccluded[direction.get2DDataValue()];
    }

    boolean isLocalTankGaugeInstalled() {
        return tankGaugeInstalled;
    }

    void setLocalTankGaugeInstalled(boolean installed) {
        if (tankGaugeInstalled == installed) {
            return;
        }

        tankGaugeInstalled = installed;
        invalidateRenderBounds();
        if (!installed) {
            return;
        }

        updateTankGaugeOcclusion();
    }

    void applySchematicAppearance(boolean installed) {
        if (level == null || level.isClientSide) {
            setLocalTankGaugeInstalled(installed);
            return;
        }

        AirtightTankBlockEntity controller = getControllerBE();
        if (controller != null) {
            updateEndCaps(controller.getBlockPos(), controller.getHeight());
            if (installed && controller.isController() && !controller.tankGaugeInstalled) {
                controller.applyTankGaugeAttachment(true);
                return;
            }
        }

        if (tankGaugeInstalled == installed || !installed && (!isController() || getTotalTankSize() > 1)) {
            return;
        }

        storeTankGauge(level, installed);
        sendData();
    }

    void settleRemoval(boolean moving) {
        Level world = level;
        if (world == null || world.isClientSide || rupturing) {
            return;
        }

        List<GasReleaseRequest> releases = new ArrayList<>();
        if (!moving) {
            storageController.collectPendingOverflow(releases);
            if (isController() && getTotalTankSize() == 1) {
                GasTank tank = getTankInventory();
                long pressure = tank.getPressurePa();
                GasStack removed = tank.drain(tank.getStoredAmount(), GasAction.EXECUTE);
                if (!removed.isEmpty()) {
                    releases.add(GasReleaseRequest.radial(removed, worldPosition, GasReleaseCause.TANK_REMOVAL, pressure));
                }
            }
        }
        GasTankMultiblockConnectivity.splitMultiblockOnRemoval(this, !moving, releases);
        GasReleaseService.releaseAll(world, releases);
    }

    void releasePendingOverflow() {
        storageController.releasePendingOverflow();
    }

    void applyMountedState(GasTankState state) {
        storageController.applyMountedState(state);
    }

    void updateTankState() {
        if (level == null || level.isClientSide || !isController()) {
            return;
        }

        driverCore.requestStructureEvaluation();
    }

    private void ruptureIfOverstressed() {
        Level world = level;
        if (world == null || world.isClientSide || isRemoved() || rupturing || !isController() || overpressureBehaviour.getFailureReadyChannel() < 0) {
            return;
        }

        Axis axis = getMainConnectionAxis();
        int span = getWidth() - 1;
        BlockPos end = offsetInMulti(worldPosition, axis, getHeight() - 1, span, span);
        if (!areTankChunksLoaded(world, worldPosition, end)) {
            return;
        }

        List<AirtightTankBlockEntity> members = new ArrayList<>(getTotalTankSize());
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition, end)) {
            AirtightTankBlockEntity member = getLoadedMember(world, pos);
            if (member == null || member.getMainConnectionAxis() != axis) {
                GasTankMultiblockConnectivity.splitMultiblock(this);
                return;
            }

            members.add(member);
        }

        Vec3 center = worldPosition.getCenter().lerp(end.getCenter(), 0.5);
        ruptureTank(world, members, center);
    }

    private void ruptureTank(Level world, List<AirtightTankBlockEntity> members, Vec3 center) {
        List<GasReleaseRequest> releases = new ArrayList<>();
        for (AirtightTankBlockEntity member : members) {
            member.rupturing = true;
        }

        try {
            PressureRuptureService.drainFailedCompartment(worldPosition, getTankInventory(), releases);
            for (AirtightTankBlockEntity member : members) {
                member.storageController.collectPendingOverflow(releases);
                BlockPos pos = member.getBlockPos();
                if (world.getBlockEntity(pos) != member) {
                    continue;
                }

                world.destroyBlock(pos, false);
            }

            PressureRuptureService.finishMultiblockRupture(world, releases, center, members.size());
        }
        finally {
            for (AirtightTankBlockEntity member : members) {
                member.rupturing = false;
            }
        }
    }

    private void updateTankGaugeOcclusion() {
        if (level == null || !level.isClientSide || !isController() || !tankGaugeInstalled) {
            return;
        }

        Axis axis = getMainConnectionAxis();
        int xSize = axis == Axis.X ? getHeight() : getWidth();
        int zSize = axis == Axis.Z ? getHeight() : getWidth();
        double minX = worldPosition.getX();
        double maxX = minX + xSize;
        double minZ = worldPosition.getZ();
        double maxZ = minZ + zSize;
        double centerX = (minX + maxX) / 2;
        double centerZ = (minZ + maxZ) / 2;
        double minY = worldPosition.getY() + 0.0625;
        double maxY = worldPosition.getY() + 0.9375;
        for (Direction direction : Iterate.horizontalDirections) {
            AABB gaugeBounds = switch (direction) {
                case EAST -> new AABB(maxX + 9.765625E-4, minY, centerZ - 0.4375, maxX + 0.125, maxY, centerZ + 0.4375);
                case WEST -> new AABB(minX - 0.125, minY, centerZ - 0.4375, minX - 9.765625E-4, maxY, centerZ + 0.4375);
                case SOUTH -> new AABB(centerX - 0.4375, minY, maxZ + 9.765625E-4, centerX + 0.4375, maxY, maxZ + 0.125);
                case NORTH -> new AABB(centerX - 0.4375, minY, minZ - 0.125, centerX + 0.4375, maxY, minZ - 9.765625E-4);
                default -> throw new IllegalArgumentException("Airtight tank face must be horizontal; got " + direction + '.');
            };
            tankGaugeOccluded[direction.get2DDataValue()] = !level.noBlockCollision(null, gaugeBounds);
        }
    }

    private long getCurrentGasPressurePa() {
        return getTankInventory().getPressurePa();
    }

    private boolean setTankGaugeInstalled(boolean installed) {
        Level world = level;
        if (world == null || world.isClientSide) {
            return false;
        }

        AirtightTankBlockEntity controller = getControllerBE();
        if (controller == null || !controller.isController() || controller.tankGaugeInstalled == installed) {
            return false;
        }

        BlockPos origin = controller.getBlockPos();
        int span = controller.getWidth() - 1;
        BlockPos end = offsetInMulti(origin, controller.getMainConnectionAxis(), controller.getHeight() - 1, span, span);
        if (!areTankChunksLoaded(world, origin, end)) {
            return false;
        }

        controller.applyTankGaugeAttachment(installed);
        return true;
    }

    private void applyTankGaugeAttachment(boolean installed) {
        if (level == null || level.isClientSide || !isController()) {
            return;
        }

        boolean controllerChanged = tankGaugeInstalled != installed;
        Axis axis = getMainConnectionAxis();
        for (int lengthOffset = 0; lengthOffset < getHeight(); lengthOffset++) {
            for (int uOffset = 0; uOffset < getWidth(); uOffset++) {
                for (int vOffset = 0; vOffset < getWidth(); vOffset++) {
                    BlockPos partPos = offsetInMulti(worldPosition, axis, lengthOffset, uOffset, vOffset);
                    AirtightTankBlockEntity part = getLoadedMember(level, partPos);
                    if (part == null || part.tankGaugeInstalled == installed) {
                        continue;
                    }

                    part.storeTankGauge(level, installed);
                }
            }
        }
        if (!controllerChanged) {
            return;
        }

        sendData();
    }

    private void storeTankGauge(Level world, boolean installed) {
        setLocalTankGaugeInstalled(installed);
        world.blockEntityChanged(worldPosition);
    }

    private @Nullable AirtightTankBlockEntity getLoadedMember(Level world, BlockPos pos) {
        if (!world.isLoaded(pos) || !(world.getBlockEntity(pos) instanceof AirtightTankBlockEntity part) || part.getType() != getType() || !worldPosition.equals(part.getController())) {
            return null;
        }

        return part;
    }

    private float getTankGaugeTargetAngle() {
        float pressureProgress = GasPressureDisplayScale.fractionForPressure(getTankInventory().getPressurePa());
        return Mth.lerp(pressureProgress, TANK_GAUGE_ZERO_PRESSURE_ANGLE, TANK_GAUGE_MAX_PRESSURE_ANGLE);
    }

    private void synchronizeTankGaugeAttachment() {
        if (level == null || level.isClientSide || !isController() || !hasInstalledGaugeInStructure(level)) {
            return;
        }

        applyTankGaugeAttachment(true);
    }

    private boolean hasInstalledGaugeInStructure(Level level) {
        if (tankGaugeInstalled) {
            return true;
        }

        Axis axis = getMainConnectionAxis();
        for (int lengthOffset = 0; lengthOffset < getHeight(); lengthOffset++) {
            for (int uOffset = 0; uOffset < getWidth(); uOffset++) {
                for (int vOffset = 0; vOffset < getWidth(); vOffset++) {
                    BlockPos partPos = offsetInMulti(worldPosition, axis, lengthOffset, uOffset, vOffset);
                    AirtightTankBlockEntity part = getLoadedMember(level, partPos);
                    if (part == null || !part.tankGaugeInstalled) {
                        continue;
                    }

                    return true;
                }
            }
        }

        return false;
    }
}
