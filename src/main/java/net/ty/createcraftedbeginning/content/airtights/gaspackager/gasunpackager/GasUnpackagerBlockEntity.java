package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import com.simibubi.create.compat.computercraft.FallbackComputerBehaviour;
import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase.InterfaceProvider;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasInventorySource;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerInput.InsertionResult;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceBlockEntity;
import net.ty.createcraftedbeginning.gas.behaviour.GasManipulationBehaviour;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBGasTags;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasUnpackagerBlockEntity extends PackagerBlockEntity implements Clearable {
    private final GasUnpackagerPendingDelivery pending = new GasUnpackagerPendingDelivery();
    private GasManipulationBehaviour gasInventory;

    public GasUnpackagerBlockEntity(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(ItemHandler.BLOCK, CCBBlockEntities.GAS_UNPACKAGER.get(), (unpackager, context) -> unpackager.inventory);
    }

    private static boolean isForeignGas(Level level, GasStack gas) {
        if (gas.isEmpty()) {
            return false;
        }

        ResourceKey<Level> dimension = level.dimension();
        if (gas.is(CCBGasTags.ETHEREAL.tag)) {
            return dimension != Level.END;
        }

        if (gas.is(CCBGasTags.ULTRAWARM.tag)) {
            return dimension != Level.NETHER;
        }

        return (gas.is(CCBGasTags.NATURAL.tag) || gas.is(CCBGasTags.MOIST.tag) || gas.is(CCBGasTags.SPORE.tag) || gas.is(CCBGasTags.SCULK.tag)) && dimension != Level.OVERWORLD;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        gasInventory = new GasManipulationBehaviour(this, InterfaceProvider.oppositeOfBlockFacing()).withFilter(target -> target != null && !(target instanceof PortableGasInterfaceBlockEntity));
        behaviours.add(gasInventory);

        targetInventory = new InvManipulationBehaviour(this, InterfaceProvider.oppositeOfBlockFacing()).withFilter(target -> target != null && !(target instanceof PortableStorageInterfaceBlockEntity));
        behaviours.add(targetInventory);

        behaviours.add(new CCBAdvancementBehaviour(this, CCBAdvancements.A_GUIDE_TO_OTHERWORLDLY_LOGISTICS));
        computerBehaviour = new FallbackComputerBehaviour(this);
        behaviours.add(computerBehaviour);
    }

    @Override
    public void tick() {
        boolean deliveryReady = animationInward && animationTicks == 1 && !pending.isEmpty();
        super.tick();
        if (!deliveryReady || level == null || level.isClientSide()) {
            return;
        }

        InsertionResult result = pending.deliver(findInput(level), previouslyUnwrapped);
        pending.clear();
        GasUnpackagerRestock.settle(level, worldPosition, previouslyUnwrapped, result);
        ItemStack remainder = result.returnedPackage();
        if (!remainder.isEmpty()) {
            queuedExitingPackages.addFirst(new BigItemStack(remainder, 1));
        }
        if (result.transferred().gases().stream().anyMatch(gas -> isForeignGas(level, gas))) {
            getBehaviour(CCBAdvancementBehaviour.TYPE).awardPlayer(CCBAdvancements.A_GUIDE_TO_OTHERWORLDLY_LOGISTICS);
        }

        notifyUpdate();
    }

    @Override
    public InventorySummary getAvailableItems() {
        return new InventorySummary();
    }

    @Override
    public void lazyTick() {
        redstonePowered = false;
        super.lazyTick();
    }

    @Override
    public void recheckIfLinksPresent() {
    }

    @Override
    public boolean redstoneModeActive() {
        return false;
    }

    @Override
    public void activate() {
    }

    @Override
    public boolean unwrapBox(ItemStack box, boolean simulate) {
        if (level == null || animationTicks > 0 || !heldBox.isEmpty() || !queuedExitingPackages.isEmpty() || !PackageItem.isPackage(box)) {
            return false;
        }

        GasUnpackagerInput input = findInput(level);
        if (input == null) {
            return false;
        }

        BalloonContents contents = GasPackageCargo.read(box);
        if (!contents.isEmpty() && input.isItemInventoryOnly()) {
            return splitCarton(box, simulate);
        }

        if (!input.canAccept(box, contents)) {
            return false;
        }

        if (simulate) {
            return true;
        }

        pending.stage(contents, input);
        beginUnpacking(box);
        return true;
    }

    @Override
    public void attemptToSend(@Nullable List<PackagingRequest> queuedRequests) {
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        redstonePowered = false;
        pending.read(compoundTag, provider, clientPacket);
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        pending.write(compoundTag, provider, clientPacket);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        pending.clear();
    }

    @Override
    public void destroy() {
        if (level != null && !level.isClientSide()) {
            if (!pending.isEmpty()) {
                dropPackage(level, previouslyUnwrapped);
            }

            dropPackage(level, heldBox);
            heldBox = ItemStack.EMPTY;
            while (!queuedExitingPackages.isEmpty()) {
                BigItemStack queued = queuedExitingPackages.removeFirst();
                for (int i = 0; i < queued.count; i++) {
                    dropPackage(level, queued.stack);
                }
            }
        }

        pending.clear();
        super.destroy();
    }

    public boolean hasRestockInput(FactoryPanelBehaviour panel) {
        GasUnpackagerInput input = findInput(level);
        return input != null && GasUnpackagerRestock.hasInput(input, panel);
    }

    public InventorySummary getRestockSummary(FactoryPanelBehaviour panel) {
        GasUnpackagerInput input = findInput(level);
        if (input == null) {
            return InventorySummary.EMPTY;
        }

        return GasUnpackagerRestock.summary(input, panel);
    }

    public @Nullable IdentifiedInventory getIdentifiedGasInventory() {
        GasUnpackagerInput input = findInput(level);
        if (input == null || input.gas() == null) {
            return null;
        }

        return GasInventorySource.identify(GasInventorySource.at(input.level(), new BlockFace(input.port(), input.side())));
    }

    public @Nullable BlockEntity getFluidRestockTarget() {
        GasUnpackagerInput input = findInput(level);
        if (input == null || input.fluids() == null) {
            return null;
        }

        return input.level().getBlockEntity(input.port());
    }

    void targetChanged(BlockPos neighborPos) {
        if (gasInventory != null) {
            gasInventory.onNeighborChanged(neighborPos);
        }
        if (targetInventory == null) {
            return;
        }

        targetInventory.onNeighborChanged(neighborPos);
    }

    private void dropPackage(Level world, ItemStack box) {
        if (box.isEmpty()) {
            return;
        }

        world.addFreshEntity(new ItemEntity(world, worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5, box.copy()));
    }

    private boolean splitCarton(ItemStack box, boolean simulate) {
        if (!GasPackageCargo.hasOtherCargo(box)) {
            return false;
        }

        if (simulate) {
            return true;
        }

        ItemStack balloon = GasPackageCargo.createGasOnlyBalloon(box);
        if (balloon.isEmpty()) {
            return false;
        }

        ItemStack carton = GasPackageCargo.withRemainingGas(box, BalloonContents.EMPTY);
        queuedExitingPackages.addLast(new BigItemStack(carton, 1));
        queuedExitingPackages.addLast(new BigItemStack(balloon, 1));
        beginUnpacking(box);
        return true;
    }

    private void beginUnpacking(ItemStack box) {
        previouslyUnwrapped = box.copyWithCount(1);
        animationInward = true;
        animationTicks = CYCLE;
        notifyUpdate();
    }

    @Nullable
    private GasUnpackagerInput findInput(@Nullable Level world) {
        if (world == null) {
            return null;
        }

        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        BlockPos port = worldPosition.relative(facing.getOpposite());
        if (!world.isLoaded(port)) {
            return null;
        }

        BlockEntity target = world.getBlockEntity(port);
        if (target instanceof PortableStorageInterfaceBlockEntity || target instanceof PackagerBlockEntity) {
            return null;
        }

        BlockState state = world.getBlockState(port);
        targetInventory.findNewCapability();
        gasInventory.findNewCapability();
        return new GasUnpackagerInput(world, port, state, facing, targetInventory.getInventory(), gasInventory.getInventory(), world.getCapability(FluidHandler.BLOCK, port, state, target, facing));
    }
}
