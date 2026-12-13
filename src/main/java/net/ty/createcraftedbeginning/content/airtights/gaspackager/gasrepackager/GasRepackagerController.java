package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonPackingLimits;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerOutputs.OutputResult;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerScan.Candidate;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerScan.GasGroupCandidates;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerScan.ScanResult;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.BitSet;
import java.util.List;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasRepackagerController {
    private final GasRepackagerBlockEntity blockEntity;
    private final IItemHandler inventory;
    private final long ambientPressurePa;
    private final long packingLimit;
    private final BitSet skippedSlots = new BitSet();
    private boolean outputLimitExceeded;

    GasRepackagerController(GasRepackagerBlockEntity blockEntity, IItemHandler inventory) {
        this.blockEntity = blockEntity;
        this.inventory = inventory;
        ambientPressurePa = blockEntity.ambientPressurePa();
        packingLimit = BalloonPackingLimits.getLocalPackingLimit(ambientPressurePa);
    }

    void attemptToRepackage() {
        ScanResult scan = GasRepackagerScan.scanPackages(inventory);
        if (!tryHandleCompletedOrder(scan) && !tryRepackageSimpleGasGroup(scan)) {
            passThroughFirstReadyPackage(scan);
        }

        blockEntity.setOutputLimitExceeded(outputLimitExceeded);
    }

    private boolean tryHandleCompletedOrder(ScanResult scan) {
        Level level = blockEntity.getLevel();
        for (Entry<Integer, List<Candidate>> orderEntry : scan.orderedPackagesByOrder().entrySet()) {
            int orderId = orderEntry.getKey();
            List<Candidate> candidates = orderEntry.getValue();
            if (orderId == -1 || !GasRepackagerPlanner.isOrderComplete(candidates)) {
                skipPassThrough(candidates);
                continue;
            }

            boolean hasGas = candidates.stream().anyMatch(Candidate::isGasPackage);
            if (hasGas && candidates.size() == 1 && candidates.getFirst().contents().amount() <= packingLimit) {
                continue;
            }

            OutputResult output;
            if (hasGas && packingLimit <= 0) {
                output = GasRepackagerOutputs.createUnchangedOrderOutput(candidates);
            }
            else if (level == null) {
                continue;
            }
            else if (hasGas) {
                output = GasRepackagerOutputs.createMixedOrderOutput(orderId, candidates, ambientPressurePa, level.getRandom());
            }
            else {
                output = GasRepackagerOutputs.createNonGasOrderOutput(orderId, candidates, level.getRandom());
            }

            if (!tryEnqueue(candidates, output)) {
                continue;
            }

            return true;
        }

        return false;
    }

    private boolean tryRepackageSimpleGasGroup(ScanResult scan) {
        if (packingLimit <= 0) {
            return false;
        }

        for (GasGroupCandidates group : scan.simpleGroups()) {
            String address = blockEntity.resolveGasOutputAddress(group.address());
            OutputResult output = GasRepackagerOutputs.createBalloons(group.gas(), address, ambientPressurePa);
            List<BigItemStack> packages = output.packages();
            if (!packages.isEmpty() && !GasRepackagerPlanner.isRepackUseful(group, packages)) {
                continue;
            }

            if (!tryEnqueue(group.candidates(), output)) {
                continue;
            }

            return true;
        }

        return false;
    }

    private void passThroughFirstReadyPackage(ScanResult scan) {
        for (Candidate candidate : scan.passThroughPackages()) {
            if (skippedSlots.get(candidate.slot())) {
                continue;
            }

            ItemStack box = candidate.box();
            BalloonContents contents = candidate.contents();
            List<Candidate> single = List.of(candidate);
            if (packingLimit > 0 && !PackageItem.hasOrderData(box) && contents.amount() > packingLimit && (contents.isMixed() || GasPackageCargo.hasOtherCargo(box))) {
                String address = blockEntity.resolveGasOutputAddress(PackageItem.getAddress(box));
                OutputResult output = GasRepackagerOutputs.resizeGasPackage(candidate, address, packingLimit);
                if (tryEnqueue(single, output)) {
                    return;
                }

                continue;
            }

            if (!tryProduceOutput(single, () -> blockEntity.acceptPassThroughPackage(box))) {
                continue;
            }

            return;
        }
    }

    private boolean tryEnqueue(List<Candidate> candidates, OutputResult output) {
        boolean exceeded = output.limitExceeded();
        List<BigItemStack> packages = output.packages();
        if (exceeded || packages.isEmpty()) {
            outputLimitExceeded |= exceeded;
            skipPassThrough(candidates);
            return false;
        }

        return tryProduceOutput(candidates, () -> blockEntity.enqueueRepackagedBoxes(packages));
    }

    private boolean tryProduceOutput(List<Candidate> candidates, Runnable publish) {
        if (!GasRepackagerExtraction.extractCandidates(inventory, candidates, blockEntity::restoreRollbackRemainders)) {
            skipPassThrough(candidates);
            return !blockEntity.queuedExitingPackages.isEmpty();
        }

        publish.run();
        return true;
    }

    private void skipPassThrough(List<Candidate> candidates) {
        for (Candidate candidate : candidates) {
            skippedSlots.set(candidate.slot());
        }
    }
}
