package net.ty.createcraftedbeginning.content.airtights.schematic;

import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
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
    private final List<IItemHandler> inventories;
    private final Consumer<ItemStack> returnRemainder;
    private final List<Debit> debits = new ArrayList<>();
    private ItemStack missing = ItemStack.EMPTY;

    AirtightSchematicPayment(List<StackRequirement> requirements, Iterable<IItemHandler> inventories, Consumer<ItemStack> returnRemainder) {
        this.requirements = List.copyOf(requirements);
        List<IItemHandler> available = new ArrayList<>();
        inventories.forEach(available::add);
        this.inventories = List.copyOf(available);
        this.returnRemainder = returnRemainder;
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
                if (debit.slot() < debit.inventory().getSlots()) {
                    remainder = debit.inventory().insertItem(debit.slot(), remainder, false);
                }
                if (!remainder.isEmpty()) {
                    remainder = ItemHandlerHelper.insertItemStacked(debit.inventory(), remainder, false);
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
        for (IItemHandler inventory : inventories) {
            for (int slot = 0; slot < inventory.getSlots() && left > 0; slot++) {
                ItemStack expected = inventory.extractItem(slot, left, true).copy();
                if (expected.isEmpty() || !requirement.matches(expected)) {
                    continue;
                }

                ItemStack extracted = withdraw(inventory, slot, expected.getCount());
                if (!extracted.isEmpty()) {
                    debits.add(new Debit(inventory, slot, extracted.copy()));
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

    private ItemStack withdraw(IItemHandler inventory, int slot, int count) {
        ItemStack before = inventory.getStackInSlot(slot).copy();
        try {
            return inventory.extractItem(slot, count, false);
        }
        catch (RuntimeException | Error failure) {
            try {
                ItemStack remaining = inventory.getStackInSlot(slot);
                int removed = before.getCount() - remaining.getCount();
                if (removed > 0 && (remaining.isEmpty() || ItemStack.isSameItemSameComponents(before, remaining))) {
                    debits.add(new Debit(inventory, slot, before.copyWithCount(removed)));
                }
            }
            catch (RuntimeException | Error inspectionFailure) {
                failure.addSuppressed(inspectionFailure);
            }
            throw failure;
        }
    }

    private record Debit(IItemHandler inventory, int slot, ItemStack stack) {}
}
