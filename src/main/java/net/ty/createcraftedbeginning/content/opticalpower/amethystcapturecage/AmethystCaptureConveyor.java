package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureConveyor extends DirectBeltInputBehaviour {
    private static final int ARRIVAL_TICKS = 5;
    private static final String COMPOUND_KEY_ROUTE = "BeltTravelDirection";
    private static final String COMPOUND_KEY_ARRIVAL = "BeltArrival";
    private final AmethystCaptureCageBlockEntity cage;
    private @Nullable Direction travel;
    private long arrival;

    AmethystCaptureConveyor(AmethystCaptureCageBlockEntity cage) {
        super(cage);
        this.cage = cage;
        allowingBeltFunnels();
        onlyInsertWhen(side -> side.getAxis().isHorizontal());
        considerOccupiedWhen(side -> AmethystCaptureCageItem.isFilled(cage.components()));
        setInsertionHandler(this::receive);
    }

    @Override
    public void tick() {
        if (!(cage.getLevel() instanceof ServerLevel level) || cage.components().has(CCBDataComponents.CAGED_MOB) || arriving(level.getGameTime())) {
            return;
        }

        if (!cage.components().has(CCBDataComponents.CAGED_OUTPUT) && routeUnmatched(level)) {
            cage.notifyUpdate();
        }
        AmethystCaptureOutput output = cage.components().get(CCBDataComponents.CAGED_OUTPUT);
        if (output == null) {
            return;
        }

        Direction direction = outlet();
        BlockPos target = cage.getBlockPos().relative(direction);
        if (!level.isLoaded(target)) {
            return;
        }

        ItemStack first = output.copyFirst();
        int offered = first.getCount();
        ItemStack remainder = tryExportingToBeltFunnel(first, direction.getOpposite(), false);
        if (remainder == null) {
            DirectBeltInputBehaviour receiver = get(level, target, TYPE);
            if (receiver != null) {
                if (!receiver.canInsertFromSide(direction) || receiver.isOccupied(direction)) {
                    return;
                }

                remainder = receiver.handleInsertion(first, direction, false);
            }
            else {
                IItemHandler port = level.getCapability(ItemHandler.BLOCK, target, direction.getOpposite());
                if (port == null) {
                    return;
                }

                remainder = ItemHandlerHelper.insertItemStacked(port, first, false);
            }
        }
        if (offered == remainder.getCount()) {
            return;
        }

        cage.updateContents(level, CCBDataComponents.CAGED_OUTPUT, output.afterTaking(remainder), true);
    }

    @Override
    public void read(CompoundTag tag, Provider registries, boolean clientPacket) {
        travel = tag.contains(COMPOUND_KEY_ROUTE) ? Direction.from3DDataValue(tag.getByte(COMPOUND_KEY_ROUTE)) : null;
        arrival = tag.getLong(COMPOUND_KEY_ARRIVAL);
    }

    @Override
    public void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        if (travel == null) {
            return;
        }

        tag.putByte(COMPOUND_KEY_ROUTE, (byte) travel.get3DDataValue());
        tag.putLong(COMPOUND_KEY_ARRIVAL, arrival);
    }

    void resetRoute() {
        travel = null;
    }

    Direction outlet() {
        if (travel != null) {
            return travel;
        }

        return cage.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    boolean arriving(long time) {
        return travel != null && time - arrival < ARRIVAL_TICKS;
    }

    float offset(long time, float partialTick) {
        if (!arriving(time)) {
            return 0;
        }

        return 0.5F * Math.clamp((time - arrival + partialTick) / ARRIVAL_TICKS, 0, 1) - 0.5F;
    }

    private ItemStack receive(TransportedItemStack transported, Direction side, boolean simulate) {
        ItemStack stack = transported.stack;
        if (!canInsertFromSide(side) || isOccupied(side) || !(cage.getLevel() instanceof ServerLevel level)) {
            return stack;
        }

        ItemStack remainder = cage.inventory.insertItem(0, stack, simulate);
        if (simulate || remainder.getCount() == stack.getCount()) {
            return remainder;
        }

        travel = side;
        arrival = level.getGameTime();
        routeUnmatched(level);
        cage.notifyUpdate();
        return remainder;
    }

    private boolean routeUnmatched(ServerLevel level) {
        ItemContainerContents input = cage.components().get(CCBDataComponents.CAGED_ITEM);
        if (travel == null || input == null || cage.processing.hasRecipe(level, input, CCBConfig.server().opticalPower.amethystCaptureCage.enableAutomaticPolishingRecipes.get())) {
            return false;
        }

        ItemStack remaining = input.copyOne();
        List<ItemStack> output = new ArrayList<>();
        while (!remaining.isEmpty()) {
            output.add(remaining.split(remaining.getMaxStackSize()));
        }
        cage.setComponents(DataComponentMap.builder().addAll(cage.components()).set(CCBDataComponents.CAGED_ITEM, null).set(CCBDataComponents.CAGED_OUTPUT, AmethystCaptureOutput.fromStacks(output)).build());
        return true;
    }
}
