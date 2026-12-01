package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.google.common.collect.Multimap;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonPackingLimits;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasNetworkStock;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasFactoryGaugeRestockController {
    private GasFactoryGaugeRestockController() {
    }

    static Result request(UUID network, ItemStack gasToken, IdentifiedInventory excludedInventory, int targetAmount, int promisedAmount, int storedAmount, String recipeAddress) {
        int availableAmount = GasNetworkStock.getUniqueStockOf(network, gasToken, excludedInventory);
        if (availableAmount <= 0) {
            return Result.failed();
        }

        int missingAmount = Math.max(0, targetAmount - promisedAmount - storedAmount);
        int cycleLimit = (int) Mth.clamp(Math.max(1, BalloonPackingLimits.getBaseAmount()) * 9, 0L, BigItemStack.INF);
        int orderAmount = Math.min(Math.min(missingAmount, availableAmount), cycleLimit);
        if (orderAmount <= 0) {
            return Result.NONE;
        }

        BigItemStack orderedGas = new BigItemStack(gasToken, orderAmount);
        PackageOrderWithCrafts packageOrder = PackageOrderWithCrafts.simple(List.of(orderedGas));
        Multimap<PackagerBlockEntity, PackagingRequest> requests = LogisticsManager.findPackagersForRequest(network, packageOrder, excludedInventory, recipeAddress);
        for (PackagerBlockEntity source : requests.keySet()) {
            if (source.isTooBusyFor(RequestType.RESTOCK)) {
                return Result.failed();
            }
        }

        int allocated = requests.values().stream().mapToInt(PackagingRequest::getCount).sum();
        if (allocated == 0) {
            return Result.failed();
        }

        LogisticsManager.performPackageRequests(requests);
        int shipped = allocated - requests.values().stream().mapToInt(PackagingRequest::getCount).sum();
        if (shipped <= 0) {
            return Result.failed();
        }

        return Result.accepted(new BigItemStack(gasToken, shipped));
    }

    enum Status {
        NONE,
        SUCCESS,
        FAILURE
    }

    record Result(Status status, @Nullable BigItemStack promisedGas) {
        private static final Result NONE = new Result(Status.NONE, null);

        private static Result accepted(BigItemStack orderedGas) {
            return new Result(Status.SUCCESS, orderedGas);
        }

        private static Result failed() {
            return new Result(Status.FAILURE, null);
        }
    }
}
