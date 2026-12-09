package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.repackager.PackageRepackageHelper;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonFactory;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonItem;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonPackingLimits;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerOutputBudget.ItemPlan;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerScan.Candidate;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasRepackagerOutputs {
    private GasRepackagerOutputs() {
    }

    static OutputResult createBalloons(GasStack inputGas, String address, long ambientPressurePa) {
        long localPackingLimit = BalloonPackingLimits.getLocalPackingLimit(ambientPressurePa);
        if (inputGas.isEmpty() || localPackingLimit <= 0) {
            return OutputResult.EMPTY;
        }

        if (!new GasRepackagerOutputBudget().reserveGas(inputGas.getAmount(), localPackingLimit)) {
            return OutputResult.LIMIT_EXCEEDED;
        }

        List<BigItemStack> outputPackages = new ArrayList<>();
        long remainingAmount = inputGas.getAmount();
        while (remainingAmount > 0) {
            long packedAmount = Math.min(remainingAmount, localPackingLimit);
            GasStack packedGas = inputGas.copyWithAmount(packedAmount);
            ItemStack balloon = BalloonFactory.create(packedGas, address);
            if (!GasStack.matches(BalloonItem.getGas(balloon), packedGas)) {
                return OutputResult.EMPTY;
            }

            outputPackages.add(new BigItemStack(balloon, 1));

            remainingAmount -= packedAmount;
        }
        return new OutputResult(outputPackages, false);
    }

    public static OutputResult createMixedOrderOutput(int orderId, List<Candidate> candidates, long ambientPressurePa, RandomSource random) {
        List<Candidate> sortedCandidates = new ArrayList<>(candidates);
        sortedCandidates.sort(GasRepackagerPlanner.ORDER_POSITION);
        List<Candidate> gasCandidates = sortedCandidates.stream().filter(Candidate::isGasPackage).toList();
        if (gasCandidates.isEmpty()) {
            return OutputResult.EMPTY;
        }

        String finalAddress = PackageItem.getAddress(sortedCandidates.getLast().box());
        long packingLimit = BalloonPackingLimits.getLocalPackingLimit(ambientPressurePa);
        if (packingLimit <= 0) {
            return OutputResult.EMPTY;
        }

        GasRepackagerOutputBudget budget = new GasRepackagerOutputBudget();
        List<BalloonContents> loads = planGasLoads(gasCandidates, packingLimit, budget);
        if (loads == null) {
            return OutputResult.LIMIT_EXCEEDED;
        }

        List<Candidate> itemCandidates = sortedCandidates.stream().filter(candidate -> !candidate.isGasPackage()).toList();
        PackageOrderWithCrafts orderContext = sortedCandidates.reversed().stream().map(candidate -> PackageItem.getOrderContext(candidate.box())).filter(context -> context != null && !context.isEmpty()).findFirst().orElse(null);
        ItemPlan itemPlan = budget.planItems(itemCandidates, orderContext);
        if (itemPlan == null) {
            return OutputResult.LIMIT_EXCEEDED;
        }

        List<BigItemStack> gasPackages = createLoadedBalloons(loads, finalAddress);
        if (gasPackages.isEmpty()) {
            return OutputResult.EMPTY;
        }

        List<BigItemStack> itemPackages = List.of();
        if (!itemCandidates.isEmpty()) {
            PackageRepackageHelper helper = new PackageRepackageHelper();
            for (int candidateIndex = 0; candidateIndex < itemCandidates.size(); candidateIndex++) {
                ItemStack fragment = itemCandidates.get(candidateIndex).box().copyWithCount(1);
                boolean last = candidateIndex == itemCandidates.size() - 1;
                PackageItem.setOrder(fragment, orderId, PackageItem.getLinkIndex(fragment), PackageItem.isFinalLink(fragment), PackageItem.getIndex(fragment), PackageItem.isFinal(fragment), last ? itemPlan.context() : null);
                if (last) {
                    PackageItem.clearAddress(fragment);
                    if (!finalAddress.isBlank()) {
                        PackageItem.addAddress(fragment, finalAddress);
                    }
                }
                helper.addPackageFragment(fragment);
            }
            itemPackages = helper.repack(orderId, random);
        }
        List<BigItemStack> outputPackages = new ArrayList<>(itemPackages.size() + gasPackages.size());
        outputPackages.addAll(itemPackages);
        outputPackages.addAll(gasPackages);
        if (outputPackages.isEmpty()) {
            return OutputResult.EMPTY;
        }

        List<ItemStack> outerOrderPackages = new ArrayList<>();
        for (BigItemStack output : itemPackages) {
            if (PackageItem.getOrderId(output.stack) != orderId) {
                continue;
            }

            outerOrderPackages.add(output.stack);
        }
        for (BigItemStack output : gasPackages) {
            outerOrderPackages.add(output.stack);
        }
        for (int packageIndex = 0; packageIndex < outerOrderPackages.size(); packageIndex++) {
            ItemStack outputPackage = outerOrderPackages.get(packageIndex);
            boolean finalPackage = packageIndex == outerOrderPackages.size() - 1;
            PackageItem.setOrder(outputPackage, orderId, 0, true, packageIndex, finalPackage, finalPackage ? orderContext : null);
        }
        return new OutputResult(outputPackages, false);
    }

    static OutputResult resizeMixedBalloon(Candidate candidate, String address, long limit) {
        List<BalloonContents> loads = planGasLoads(List.of(candidate), limit, new GasRepackagerOutputBudget());
        if (loads == null) {
            return OutputResult.LIMIT_EXCEEDED;
        }

        return new OutputResult(createLoadedBalloons(loads, address), false);
    }

    private static List<BigItemStack> createLoadedBalloons(List<BalloonContents> loads, String address) {
        List<BigItemStack> balloons = new ArrayList<>(loads.size());
        for (BalloonContents load : loads) {
            ItemStack balloon = BalloonFactory.create(load, address);
            if (!load.equals(BalloonItem.getContentsOfBalloon(balloon))) {
                return List.of();
            }

            balloons.add(new BigItemStack(balloon, 1));
        }
        return balloons;
    }

    private static @Nullable List<BalloonContents> planGasLoads(List<Candidate> candidates, long limit, GasRepackagerOutputBudget budget) {
        Map<GasStack, List<Long>> amounts = new LinkedHashMap<>();
        for (Candidate candidate : candidates) {
            for (GasStack gas : candidate.contents().gases()) {
                amounts.computeIfAbsent(gas.copyWithAmount(1), unused -> new ArrayList<>()).add(gas.getAmount());
            }
        }

        List<BalloonContents> loads = new ArrayList<>();
        List<GasStack> current = new ArrayList<>();
        long space = limit;
        for (Entry<GasStack, List<Long>> entry : amounts.entrySet()) {
            GasStack key = entry.getKey();
            for (long remaining : entry.getValue()) {
                while (remaining > 0) {
                    boolean same = !current.isEmpty() && GasStack.isSameGasSameComponents(current.getLast(), key);
                    if (space == 0 || !same && current.size() == BalloonContents.MAX_TYPES) {
                        loads.add(new BalloonContents(current));
                        current.clear();
                        space = limit;
                        same = false;
                    }
                    if (current.isEmpty() && !budget.reserveGas(1, limit)) {
                        return null;
                    }

                    long packed = Math.min(remaining, space);
                    if (same) {
                        GasStack last = current.getLast();
                        last.setAmount(last.getAmount() + packed);
                    }
                    else {
                        current.add(key.copyWithAmount(packed));
                    }
                    remaining -= packed;
                    space -= packed;
                }
            }
        }
        if (!current.isEmpty()) {
            loads.add(new BalloonContents(current));
        }
        return loads;
    }

    public record OutputResult(List<BigItemStack> packages, boolean limitExceeded) {
        private static final OutputResult EMPTY = new OutputResult(List.of(), false);
        private static final OutputResult LIMIT_EXCEEDED = new OutputResult(List.of(), true);

        public OutputResult {
            packages = List.copyOf(packages);
        }
    }
}
