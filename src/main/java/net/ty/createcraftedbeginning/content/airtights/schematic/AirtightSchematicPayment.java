package net.ty.createcraftedbeginning.content.airtights.schematic;

import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.foundation.transaction.TransactionParticipant;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightSchematicPayment implements TransactionParticipant<Integer> {
    private final List<StackRequirement> requirements;
    private final List<Source> sources = new ArrayList<>();
    private final Consumer<ItemStack> returnRemainder;
    private final List<Debit> debits = new ArrayList<>();
    private ItemStack missing = ItemStack.EMPTY;

    AirtightSchematicPayment(ServerLevel level, BlockPos cannon, List<StackRequirement> requirements, Consumer<ItemStack> returnRemainder) {
        this.requirements = List.copyOf(requirements);
        this.returnRemainder = returnRemainder;
        if (requirements.isEmpty()) {
            return;
        }

        for (Direction face : Iterate.directions) {
            BlockPos pos = cannon.relative(face);
            if (!level.isLoaded(pos)) {
                continue;
            }

            BlockEntity owner = level.getBlockEntity(pos);
            if (owner == null) {
                continue;
            }

            BlockCapabilityCache<IItemHandler, Direction> port = BlockCapabilityCache.create(ItemHandler.BLOCK, level, pos, face.getOpposite());
            IItemHandler inventory = port.getCapability();
            if (inventory == null) {
                continue;
            }

            sources.add(new Source(owner, port, inventory));
        }
    }

    @Override
    public boolean validate() {
        return requirements.stream().allMatch(requirement -> requirement.usage == ItemUseType.CONSUME);
    }

    @Override
    public Integer snapshot() {
        return debits.size();
    }

    @Override
    public boolean execute() {
        for (StackRequirement requirement : requirements) {
            if (take(requirement)) {
                continue;
            }

            missing = requirement.stack.copy();
            return false;
        }
        return true;
    }

    @Override
    public void restore(Integer previousSize) {
        List<Throwable> failures = new ArrayList<>();
        for (int i = debits.size() - 1; i >= previousSize; i--) {
            Debit debit = debits.get(i);
            try {
                ItemStack remainder = debit.stack().copy();
                Source source = debit.source();
                IItemHandler inventory = source.inventory();
                if (source.isCurrent() && debit.slot() < inventory.getSlots()) {
                    remainder = inventory.insertItem(debit.slot(), remainder, false);
                }
                if (!remainder.isEmpty() && source.isCurrent()) {
                    remainder = ItemHandlerHelper.insertItemStacked(inventory, remainder, false);
                }
                if (remainder.isEmpty()) {
                    continue;
                }

                returnRemainder.accept(remainder);
            }
            catch (RuntimeException | Error failure) {
                failures.add(failure);
            }
        }
        if (failures.isEmpty()) {
            return;
        }

        IllegalStateException failure = new IllegalStateException("Failed to return all materials from a rejected CCB blueprint shot.");
        failures.forEach(failure::addSuppressed);
        throw failure;
    }

    ItemStack getMissingItem() {
        return missing;
    }

    private boolean take(StackRequirement requirement) {
        int left = requirement.stack.getCount();
        for (Source source : sources) {
            IItemHandler inventory = source.inventory();
            for (int slot = 0; left > 0 && source.isCurrent() && slot < inventory.getSlots(); slot++) {
                ItemStack expected = inventory.extractItem(slot, left, true).copy();
                if (expected.isEmpty() || !requirement.matches(expected) || !source.isCurrent()) {
                    continue;
                }

                ItemStack extracted = withdraw(source, slot, expected.getCount());
                if (!extracted.isEmpty()) {
                    debits.add(new Debit(source, slot, extracted.copy()));
                }
                if (!ItemStack.matches(expected, extracted)) {
                    return false;
                }

                left -= extracted.getCount();
            }
            if (left == 0) {
                return true;
            }
        }
        return left == 0;
    }

    private ItemStack withdraw(Source source, int slot, int count) {
        IItemHandler inventory = source.inventory();
        ItemStack before = inventory.getStackInSlot(slot).copy();
        try {
            return inventory.extractItem(slot, count, false);
        }
        catch (RuntimeException | Error failure) {
            try {
                ItemStack remaining = inventory.getStackInSlot(slot);
                int removed = before.getCount() - remaining.getCount();
                if (removed > 0 && (remaining.isEmpty() || ItemStack.isSameItemSameComponents(before, remaining))) {
                    debits.add(new Debit(source, slot, before.copyWithCount(removed)));
                }
            }
            catch (RuntimeException | Error inspectionFailure) {
                if (inspectionFailure != failure) {
                    failure.addSuppressed(inspectionFailure);
                }
            }
            throw failure;
        }
    }

    private record Source(BlockEntity owner, BlockCapabilityCache<IItemHandler, Direction> port, IItemHandler inventory) {
        private boolean isCurrent() {
            ServerLevel level = port.level();
            BlockPos pos = port.pos();
            return !owner.isRemoved() && level.isLoaded(pos) && level.getBlockEntity(pos) == owner && port.getCapability() == inventory;
        }
    }

    private record Debit(Source source, int slot, ItemStack stack) {}
}
