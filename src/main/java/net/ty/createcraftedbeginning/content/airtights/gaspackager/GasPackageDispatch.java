package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPackageDispatch {
    private final GasPackagerBlockEntity machine;
    private final ItemStack previousTray;
    private final int previousQueueSize;

    public GasPackageDispatch(GasPackagerBlockEntity machine) {
        this.machine = machine;
        previousTray = machine.heldBox;
        previousQueueSize = machine.queuedExitingPackages.size();
    }

    public void finish(Collection<PackagingRequest> requests) {
        // Create discards the request list here, even when the last request could not ship.
        Map<Link, ItemStack> tails = new HashMap<>();
        if (machine.heldBox != previousTray && PackageItem.hasOrderData(machine.heldBox)) {
            tails.put(Link.of(machine.heldBox), machine.heldBox);
        }
        for (BigItemStack output : machine.queuedExitingPackages.subList(previousQueueSize, machine.queuedExitingPackages.size())) {
            if (PackageItem.hasOrderData(output.stack)) {
                tails.put(Link.of(output.stack), output.stack);
            }
        }
        if (tails.isEmpty()) {
            return;
        }

        Map<Link, PackageOrderWithCrafts> contexts = new HashMap<>();
        for (PackagingRequest request : requests) {
            if (request.context() != null) {
                contexts.put(new Link(request.orderId(), request.linkIndex(), request.address()), request.context());
            }
        }
        tails.forEach((link, tail) -> {
            PackageOrderWithCrafts context = PackageItem.getOrderContext(tail);
            if (!PackageItem.isFinal(tail) || context == null && contexts.containsKey(link)) {
                PackageItem.setOrder(tail, link.orderId(), link.linkIndex(), PackageItem.isFinalLink(tail), PackageItem.getIndex(tail), true, context != null ? context : contexts.get(link));
            }
        });
    }

    private record Link(int orderId, int linkIndex, String address) {
        private static Link of(ItemStack balloon) {
            return new Link(PackageItem.getOrderId(balloon), PackageItem.getLinkIndex(balloon), PackageItem.getAddress(balloon));
        }
    }
}
