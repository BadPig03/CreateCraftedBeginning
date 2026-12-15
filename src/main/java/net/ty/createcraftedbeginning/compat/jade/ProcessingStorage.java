package net.ty.createcraftedbeginning.compat.jade;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructural;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructural;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ItemView;
import snownee.jade.api.view.ViewGroup;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ProcessingStorage {
    private ProcessingStorage() {
    }

    static boolean isGrouped(@Nullable BlockEntity entity) {
        return entity instanceof AirtightForgingPressBlockEntity || entity instanceof AirtightReactorKettleBlockEntity || entity instanceof AirtightBasinBlockEntity || entity instanceof AirtightFractionationTowerBlockEntity;
    }

    static @Nullable Accessor<?> resolve(IWailaClientRegistration registration, @Nullable Accessor<?> accessor) {
        if (!(accessor instanceof BlockAccessor block) || block.isFakeBlock()) {
            return accessor;
        }

        BlockState state = block.getBlockState();
        BlockPos master;
        Class<? extends BlockEntity> type;
        if (state.getBlock() instanceof AirtightForgingPressStructural) {
            master = AirtightForgingPressStructural.getMaster(block.getPosition(), state);
            type = AirtightForgingPressBlockEntity.class;
        }
        else if (state.getBlock() instanceof AirtightReactorKettleStructural) {
            master = AirtightReactorKettleStructural.getMaster(block.getPosition(), state);
            type = AirtightReactorKettleBlockEntity.class;
        }
        else {
            return accessor;
        }

        Level level = block.getLevel();
        if (!level.isLoaded(master)) {
            return accessor;
        }

        BlockEntity owner = level.getBlockEntity(master);
        if (owner == null || owner.isRemoved() || !type.isInstance(owner)) {
            return accessor;
        }

        return registration.blockAccessor().from(block).hit(block.getHitResult().withPosition(master)).blockState(owner.getBlockState()).blockEntity(owner).build();
    }

    enum Items implements IServerExtensionProvider<ItemStack>, IClientExtensionProvider<ItemStack, ItemView> {
        INSTANCE;

        private static final ResourceLocation ID = CCBAPI.asResource("forging_press_items");

        private static void addItems(List<ItemStack> stacks, IItemHandler inventory) {
            int slots = inventory.getSlots();
            for (int slot = 0; slot < slots; slot++) {
                ItemStack stack = inventory.getStackInSlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }

                stacks.add(stack.copy());
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        @Override
        public @Nullable List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor) {
            if (!(accessor.getTarget() instanceof AirtightForgingPressBlockEntity press) || press.isRemoved()) {
                return null;
            }

            List<ItemStack> stacks = new ArrayList<>();
            addItems(stacks, press.getPressHeadInventory());
            addItems(stacks, press.getAdditionInventory());
            addItems(stacks, press.getInputOutputCapability());
            if (stacks.isEmpty()) {
                return List.of();
            }

            return List.of(new ViewGroup<>(stacks));
        }

        @Override
        public List<ClientViewGroup<ItemView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<ItemStack>> groups) {
            return ClientViewGroup.map(groups, ItemView::new, null);
        }
    }

    enum Fluids implements IServerExtensionProvider<CompoundTag>, IClientExtensionProvider<CompoundTag, FluidView> {
        INSTANCE;

        private static final ResourceLocation ID = CCBAPI.asResource("forging_press_fluids");

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        @Override
        public @Nullable List<ViewGroup<CompoundTag>> getGroups(Accessor<?> accessor) {
            if (!(accessor.getTarget() instanceof BlockEntity entity) || entity.isRemoved() || !isGrouped(entity)) {
                return null;
            }

            IFluidHandler storage = switch (entity) {
                case AirtightForgingPressBlockEntity press -> press.getFluidCapability();
                case AirtightReactorKettleBlockEntity kettle -> kettle.getAvailableFluids();
                default -> accessor.getLevel().getCapability(FluidHandler.BLOCK, entity.getBlockPos(), entity.getBlockState(), entity, null);
            };
            if (storage == null) {
                return List.of();
            }

            List<CompoundTag> rows = new ArrayList<>();
            int tanks = storage.getTanks();
            for (int tank = 0; tank < tanks; tank++) {
                FluidStack stack = storage.getFluidInTank(tank);
                if (stack.isEmpty()) {
                    continue;
                }

                JadeFluidObject fluid = JadeFluidObject.of(stack.getFluid(), stack.getAmount(), stack.getComponentsPatch());
                rows.add(FluidView.writeDefault(fluid, storage.getTankCapacity(tank)));
            }
            if (rows.isEmpty()) {
                return List.of();
            }

            return List.of(new ViewGroup<>(rows));
        }

        @Override
        public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<CompoundTag>> groups) {
            return ClientViewGroup.map(groups, FluidView::readDefault, null);
        }
    }
}
