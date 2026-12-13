package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager;

import com.simibubi.create.content.logistics.box.PackageItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.foundation.BoundedMath;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasRepackagerScan {

    private GasRepackagerScan() {
    }

    public record Candidate(int slot, ItemStack box, BalloonContents contents) {
        public Candidate {
            box = box.copyWithCount(1);
        }

        public Candidate(int slot, ItemStack box, GasStack gas) {
            this(slot, box, gas.isEmpty() ? GasPackageCargo.read(box) : new BalloonContents(List.of(gas)));
        }

        public GasStack gas() {
            return contents.singleGas();
        }

        boolean isGasPackage() {
            return !contents.isEmpty();
        }
    }

    static ScanResult scanPackages(IItemHandler targetInv) {
        List<GasGroupCandidates> simpleGroups = new ArrayList<>();
        LinkedHashMap<Integer, List<Candidate>> orderedPackagesByOrder = new LinkedHashMap<>();
        List<Candidate> passThroughPackages = new ArrayList<>();
        for (int slot = 0; slot < targetInv.getSlots(); slot++) {
            ItemStack simulatedExtraction = targetInv.extractItem(slot, 1, true);
            if (simulatedExtraction.isEmpty()) {
                continue;
            }

            Candidate candidate = new Candidate(slot, simulatedExtraction, GasPackageCargo.read(simulatedExtraction));
            ItemStack packageStack = candidate.box();
            boolean isPackage = PackageItem.isPackage(packageStack);
            if (isPackage && PackageItem.hasOrderData(packageStack)) {
                int orderId = PackageItem.getOrderId(packageStack);
                List<Candidate> order = orderedPackagesByOrder.get(orderId);
                if (order == null) {
                    order = new ArrayList<>();
                }

                order.add(candidate);
                orderedPackagesByOrder.putLast(orderId, order);
                if (candidate.isGasPackage() && isStandaloneFinalOrderPackage(packageStack)) {
                    passThroughPackages.add(candidate);
                }
                continue;
            }

            if (!candidate.isGasPackage()) {
                if (isPackage) {
                    passThroughPackages.add(candidate);
                }
                continue;
            }

            if (!candidate.contents().isMixed() && !GasPackageCargo.hasOtherCargo(packageStack)) {
                addToGroup(simpleGroups, candidate, PackageItem.getAddress(packageStack));
            }
            passThroughPackages.add(candidate);
        }
        return new ScanResult(simpleGroups, orderedPackagesByOrder, passThroughPackages);
    }

    static void addToGroup(List<GasGroupCandidates> groups, Candidate candidate, String address) {
        for (GasGroupCandidates group : groups) {
            if (!group.accepts(candidate, address)) {
                continue;
            }

            group.add(candidate);
            return;
        }

        groups.add(new GasGroupCandidates(candidate, address));
    }

    static boolean isStandaloneFinalOrderPackage(ItemStack box) {
        return PackageItem.hasOrderData(box) && PackageItem.getLinkIndex(box) == 0 && PackageItem.getIndex(box) == 0 && PackageItem.isFinalLink(box) && PackageItem.isFinal(box);
    }

    record ScanResult(List<GasGroupCandidates> simpleGroups, Map<Integer, List<Candidate>> orderedPackagesByOrder, List<Candidate> passThroughPackages) {
        ScanResult {
            simpleGroups = List.copyOf(simpleGroups);
            passThroughPackages = List.copyOf(passThroughPackages);
            Map<Integer, List<Candidate>> immutableOrders = new LinkedHashMap<>();
            orderedPackagesByOrder.forEach((orderId, candidates) -> immutableOrders.put(orderId, List.copyOf(candidates)));
            orderedPackagesByOrder = Collections.unmodifiableMap(immutableOrders);
        }
    }

    static final class GasGroupCandidates {
        private final String address;
        private final List<Candidate> candidates = new ArrayList<>();
        private final List<Candidate> candidateView = Collections.unmodifiableList(candidates);
        private final GasStack gasType;
        private long totalAmount;

        GasGroupCandidates(Candidate firstCandidate, String address) {
            this.address = address;
            gasType = firstCandidate.gas().copyWithAmount(1);
            add(firstCandidate);
        }

        void add(Candidate candidate) {
            candidates.add(candidate);
            totalAmount = BoundedMath.saturatedAdd(totalAmount, candidate.gas().getAmount());
        }

        boolean accepts(Candidate candidate, String address) {
            return this.address.equals(address) && GasStack.isSameGasSameComponents(gasType, candidate.gas());
        }

        GasStack gas() {
            if (gasType.isEmpty() || totalAmount <= 0) {
                return GasStack.EMPTY;
            }

            return gasType.copyWithAmount(totalAmount);
        }

        String address() {
            return address;
        }

        List<Candidate> candidates() {
            return candidateView;
        }
    }
}
