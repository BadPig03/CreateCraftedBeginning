package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerScan.Candidate;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasRepackagerExtraction {

    private GasRepackagerExtraction() {
    }

    static boolean extractCandidates(IItemHandler targetInv, List<Candidate> candidates, Consumer<List<ItemStack>> recover) {
        Set<Integer> candidateSlots = new HashSet<>();
        for (Candidate candidate : candidates) {
            if (candidate.slot() < 0 || candidate.slot() >= targetInv.getSlots() || !candidateSlots.add(candidate.slot())) {
                return false;
            }

            ItemStack simulatedExtraction = targetInv.extractItem(candidate.slot(), 1, true);
            if (isSamePackage(simulatedExtraction, candidate.box())) {
                continue;
            }

            return false;
        }

        List<Candidate> sortedCandidates = new ArrayList<>(candidates);
        sortedCandidates.sort(Comparator.comparingInt(Candidate::slot).reversed());
        List<ExtractedItem> extractedItems = new ArrayList<>(sortedCandidates.size());
        for (Candidate candidate : sortedCandidates) {
            ItemStack extractedStack;
            try {
                extractedStack = targetInv.extractItem(candidate.slot(), 1, false);
            }
            catch (RuntimeException | Error failure) {
                try {
                    restore(targetInv, extractedItems, recover);
                }
                catch (RuntimeException | Error recoveryFailure) {
                    if (recoveryFailure != failure) {
                        failure.addSuppressed(recoveryFailure);
                    }
                }
                throw failure;
            }

            if (!extractedStack.isEmpty()) {
                extractedItems.add(new ExtractedItem(candidate.slot(), extractedStack.copy()));
            }
            if (!isSamePackage(extractedStack, candidate.box())) {
                restore(targetInv, extractedItems, recover);
                return false;
            }
        }
        return true;
    }

    private static void restore(IItemHandler inventory, List<ExtractedItem> acquired, Consumer<List<ItemStack>> recover) {
        List<ItemStack> remainders = new ArrayList<>();
        try {
            while (!acquired.isEmpty()) {
                ExtractedItem item = acquired.removeLast();
                ItemStack remainder = inventory.insertItem(item.slot(), item.stack(), false);
                for (int slot = 0; !remainder.isEmpty() && slot < inventory.getSlots(); slot++) {
                    if (slot != item.slot()) {
                        remainder = inventory.insertItem(slot, remainder, false);
                    }
                }
                if (!remainder.isEmpty()) {
                    remainders.add(remainder);
                }
            }
        }
        catch (RuntimeException | Error failure) {
            // The throwing insertion has unknown ownership; only hand back untouched packages.
            acquired.forEach(item -> remainders.add(item.stack()));
            try {
                recover.accept(remainders);
            }
            catch (RuntimeException | Error recoveryFailure) {
                if (recoveryFailure != failure) {
                    failure.addSuppressed(recoveryFailure);
                }
            }
            throw failure;
        }
        recover.accept(remainders);
    }

    private static boolean isSamePackage(ItemStack actual, ItemStack expected) {
        return actual.getCount() == 1 && !expected.isEmpty() && ItemStack.isSameItemSameComponents(actual, expected);
    }

    private record ExtractedItem(int slot, ItemStack stack) {}
}
