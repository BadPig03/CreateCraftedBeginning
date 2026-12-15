package net.ty.createcraftedbeginning.content.airtights.airtightforgingpress;

import com.simibubi.create.api.packager.InventoryIdentifier;
import com.simibubi.create.api.packager.InventoryIdentifier.Single;
import com.simibubi.create.content.kinetics.base.IRotate.StressImpact;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchObservable;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.logistics.GasInventoryIdentifierProvider;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasStorageObservationSource;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightForgingPressStructuralShaftBlockEntity extends KineticBlockEntity implements ThresholdSwitchObservable, GasInventoryIdentifierProvider, GasStorageObservationSource {
    public AirtightForgingPressStructuralShaftBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(ItemHandler.BLOCK, CCBBlockEntities.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT.get(), (shaft, ignoredContext) -> shaft.getItemCapability());
        event.registerBlockEntity(FluidHandler.BLOCK, CCBBlockEntities.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT.get(), (shaft, ignoredDirection) -> shaft.getFluidCapability());
        event.registerBlockEntity(GasCapabilities.BLOCK, CCBBlockEntities.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT.get(), (shaft, ignoredDirection) -> shaft.getGasCapability());
    }

    public static boolean isUpperStore(BlockState blockState) {
        AirtightForgingPressStructuralPosition structuralPosition = blockState.getValue(AirtightForgingPressStructuralShaftBlock.STRUCTURAL_POSITION);
        return structuralPosition.isUpperStore() && structuralPosition == AirtightForgingPressStructuralPosition.TOP_CENTER;
    }

    @Override
    public @Nullable AirtightForgingPressBlockEntity getGasStorageOwner() {
        BlockState state = getBlockState();
        if (!isUpperStore(state)) {
            return null;
        }

        BlockPos masterPos = AirtightForgingPressStructural.getMaster(getBlockPos(), state);
        if (level == null || !level.isLoaded(masterPos)) {
            return null;
        }

        if (!(level.getBlockEntity(masterPos) instanceof AirtightForgingPressBlockEntity master) || master.isRemoved()) {
            return null;
        }

        return master;
    }

    @Override
    public int getMaxValue() {
        AirtightForgingPressBlockEntity press = getMasterBlockEntity();
        if (press == null || !isUpperStore(getBlockState())) {
            return 0;
        }

        IItemHandlerModifiable itemHandler = getItemCapability();
        IFluidHandler fluidHandler = getFluidCapability();
        GasHandler gasHandler = getGasCapability();
        if (itemHandler == null || fluidHandler == null || gasHandler == null) {
            return 0;
        }

        long totalCapacity = 0;
        for (int slot = 0; slot < itemHandler.getSlots(); slot++) {
            totalCapacity += itemHandler.getSlotLimit(slot);
        }
        for (int tank = 0; tank < fluidHandler.getTanks(); tank++) {
            totalCapacity += fluidHandler.getTankCapacity(tank);
        }
        if (gasHandler instanceof GasStorageHandler storageGasHandler) {
            for (int tank = 0; tank < storageGasHandler.getTanks(); tank++) {
                totalCapacity += storageGasHandler.getTankMaxAmount(tank);
            }
        }
        return BoundedMath.clampToNonNegativeInt(totalCapacity);
    }

    @Override
    public int getMinValue() {
        return 0;
    }

    @Override
    public int getCurrentValue() {
        AirtightForgingPressBlockEntity press = getMasterBlockEntity();
        if (press == null || !isUpperStore(getBlockState())) {
            return 0;
        }

        IItemHandlerModifiable itemHandler = getItemCapability();
        IFluidHandler fluidHandler = getFluidCapability();
        GasHandler gasHandler = getGasCapability();
        if (itemHandler == null || fluidHandler == null || gasHandler == null) {
            return 0;
        }

        long storedAmount = 0;
        for (int slot = 0; slot < itemHandler.getSlots(); slot++) {
            storedAmount += itemHandler.getStackInSlot(slot).getCount();
        }
        for (int tank = 0; tank < fluidHandler.getTanks(); tank++) {
            storedAmount += fluidHandler.getFluidInTank(tank).getAmount();
        }
        for (int tank = 0; tank < gasHandler.getTanks(); tank++) {
            storedAmount += gasHandler.getGasInTank(tank).getAmount();
        }
        return BoundedMath.clampToNonNegativeInt(storedAmount);
    }

    @Override
    public MutableComponent format(int value) {
        return CCBLang.text(String.valueOf(value) + ' ').add(CCBLang.translate("gui.threshold.items")).component();
    }

    @Override
    public @Nullable InventoryIdentifier getGasInventoryIdentifier(Direction ignoredDirection) {
        BlockPos masterPos = AirtightForgingPressStructural.getMaster(getBlockPos(), getBlockState());
        return new Single(masterPos);
    }

    @Nullable AirtightForgingPressBlockEntity getMasterBlockEntity() {
        BlockPos masterPos = AirtightForgingPressStructural.getMaster(getBlockPos(), getBlockState());
        if (level == null || !level.isLoaded(masterPos) || !(level.getBlockEntity(masterPos) instanceof AirtightForgingPressBlockEntity press)) {
            return null;
        }

        return press;
    }

    void appendStressImpact(List<Component> tooltip) {
        if (!StressImpact.isEnabled()) {
            return;
        }

        float stressAtBase = calculateStressApplied();
        if (Mth.equal(stressAtBase, 0)) {
            return;
        }

        addStressImpactStats(tooltip, stressAtBase);
    }

    boolean getOverstressed() {
        return overStressed;
    }

    private @Nullable IItemHandlerModifiable getItemCapability() {
        AirtightForgingPressBlockEntity press = getMasterBlockEntity();
        if (press == null || !isUpperStore(getBlockState())) {
            return null;
        }

        return press.getAdditionInventory();
    }

    private @Nullable IFluidHandler getFluidCapability() {
        AirtightForgingPressBlockEntity press = getMasterBlockEntity();
        if (press == null || !isUpperStore(getBlockState())) {
            return null;
        }

        return press.getFluidTankBehaviour().getCapability();
    }

    private @Nullable GasHandler getGasCapability() {
        AirtightForgingPressBlockEntity press = getGasStorageOwner();
        if (press == null) {
            return null;
        }

        return press.findGasPortHandler();
    }
}
