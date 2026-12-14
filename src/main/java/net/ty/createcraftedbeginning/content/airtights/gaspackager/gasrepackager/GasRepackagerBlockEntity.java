package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager;

import com.simibubi.create.compat.computercraft.FallbackComputerBehaviour;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.repackager.RepackagerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonPressureSemantics;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasRepackagerBlockEntity extends RepackagerBlockEntity {
    public GasRepackagerBlockEntity(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(ItemHandler.BLOCK, CCBBlockEntities.GAS_REPACKAGER.get(), (repackager, context) -> repackager.inventory);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.remove(computerBehaviour);
        computerBehaviour = new FallbackComputerBehaviour(this);
        behaviours.add(computerBehaviour);
    }

    @Override
    public boolean unwrapBox(ItemStack box, boolean simulate) {
        return PackageItem.isPackage(box) && super.unwrapBox(box.copyWithCount(1), simulate);
    }

    @Override
    protected void attemptToRepackage(IItemHandler targetInv) {
        new GasRepackagerController(this, targetInv).attemptToRepackage();
    }

    long ambientPressurePa() {
        if (level == null) {
            return GasPressure.VACUUM_PA;
        }

        return BalloonPressureSemantics.ambientPressurePa(level, worldPosition);
    }

    String resolveGasOutputAddress(String originalAddress) {
        updateSignAddress();
        if (signBasedAddress.isBlank()) {
            return originalAddress;
        }

        return signBasedAddress;
    }

    void acceptPassThroughPackage(ItemStack packageStack) {
        ItemStack packageCopy = packageStack.copy();
        if (PackageItem.hasOrderData(packageCopy)) {
            queuedExitingPackages.add(new BigItemStack(packageCopy, 1));
            notifyUpdate();
            return;
        }

        heldBox = packageCopy;
        animationInward = false;
        animationTicks = CYCLE;
        notifyUpdate();
    }

    void restoreRollbackRemainders(List<ItemStack> remainders) {
        boolean restoredAnyRemainder = false;
        for (ItemStack remainder : remainders) {
            if (remainder.isEmpty()) {
                continue;
            }

            restoredAnyRemainder = true;
            if (PackageItem.isPackage(remainder)) {
                queuedExitingPackages.addFirst(new BigItemStack(remainder.copyWithCount(1), remainder.getCount()));
                continue;
            }

            if (level == null) {
                continue;
            }

            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), remainder.copy());
        }
        if (!restoredAnyRemainder) {
            return;
        }

        notifyUpdate();
    }

    void enqueueRepackagedBoxes(List<BigItemStack> boxes) {
        if (boxes.isEmpty()) {
            return;
        }

        queuedExitingPackages.addAll(boxes);
        notifyUpdate();
    }
}
