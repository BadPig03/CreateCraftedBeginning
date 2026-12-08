package net.ty.createcraftedbeginning.content.airtights.gascanister.container;

import com.google.common.collect.MapMaker;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.canister.CanisterCapabilities;
import net.ty.createcraftedbeginning.api.canister.GasCanisterContainer;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.creativegascanister.CreativeGasCanisterContainerContents;
import net.ty.createcraftedbeginning.content.airtights.creativegascanister.CreativeGasCanisterItem;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterItem;
import net.ty.createcraftedbeginning.content.airtights.gascanisterpack.GasCanisterPackContainerContents;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CanisterContainerSuppliers {
    private static final List<ContainerSupplier> CANISTER_CONTAINER_SUPPLIERS = new ArrayList<>();
    private static final Map<Player, SupplierCache> SUPPLIER_CACHE = new MapMaker().weakKeys().makeMap();

    static {
        addCanisterContainerSuppliers(CanisterContainerSuppliers::getOffhandCanister, SupplyOrder.EQUIPPED_SLOT);
        addCanisterContainerSuppliers(CanisterContainerSuppliers::getCanisterContainersInInventory, SupplyOrder.CONTAINER_PRIORITY);
    }

    private CanisterContainerSuppliers() {
    }

    public static void addCanisterContainerSuppliers(Function<Player, List<GasCanisterContainer>> supplier, SupplyOrder order) {
        CANISTER_CONTAINER_SUPPLIERS.add(new ContainerSupplier(supplier, order));
        synchronized (SUPPLIER_CACHE) {
            SUPPLIER_CACHE.clear();
        }
    }

    public static boolean isValidCanisterContainer(ItemStack itemStack) {
        return !itemStack.isEmpty() && itemStack.getCapability(CanisterCapabilities.ITEM) != null;
    }

    public static boolean isValidGasCanister(ItemStack itemStack) {
        return isValidCanisterContainer(itemStack) && (itemStack.is(CCBItems.GAS_CANISTER) || itemStack.getItem() instanceof GasCanisterItem);
    }

    public static boolean isValidCreativeGasCanister(ItemStack itemStack) {
        return isValidCanisterContainer(itemStack) && (itemStack.is(CCBItems.CREATIVE_GAS_CANISTER) || itemStack.getItem() instanceof CreativeGasCanisterItem);
    }

    public static @Unmodifiable List<GasCanisterContainer> getAllSuppliers(Player player) {
        Level level = player.level();
        long gameTime = level.getGameTime();
        synchronized (SUPPLIER_CACHE) {
            SupplierCache cache = SUPPLIER_CACHE.get(player);
            if (cache != null && cache.level().get() == level && cache.gameTime() == gameTime && cache.matches(player.getInventory())) {
                List<GasCanisterContainer> cachedContainers = cache.containers().get();
                if (cachedContainers != null) {
                    return cachedContainers;
                }
            }
        }

        List<SuppliedContainer> supplied = new ArrayList<>();
        for (ContainerSupplier source : CANISTER_CONTAINER_SUPPLIERS) {
            List<GasCanisterContainer> containers = source.supplier().apply(player);
            if (containers == null) {
                continue;
            }

            for (GasCanisterContainer container : containers) {
                if (container == null) {
                    continue;
                }

                supplied.add(new SuppliedContainer(container, source.order()));
            }
        }

        supplied.sort((first, second) -> {
            int sourceOrder = first.order().compareTo(second.order());
            if (sourceOrder != 0) {
                return sourceOrder;
            }

            if (first.order() != SupplyOrder.CONTAINER_PRIORITY) {
                return 0;
            }

            return Integer.compare(second.container().getPriority(), first.container().getPriority());
        });
        List<GasCanisterContainer> containers = new ArrayList<>();
        Set<GasCanisterContainer> seenContainers = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<ItemStack> seenStacks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (SuppliedContainer entry : supplied) {
            GasCanisterContainer container = entry.container();
            if (!seenContainers.add(container)) {
                continue;
            }

            ItemStack stack = container.getContainer();
            if (!stack.isEmpty() && !seenStacks.add(stack)) {
                continue;
            }

            containers.add(container);
        }

        List<GasCanisterContainer> resolvedContainers = List.copyOf(containers);
        synchronized (SUPPLIER_CACHE) {
            SUPPLIER_CACHE.put(player, SupplierCache.capture(level, gameTime, resolvedContainers, player.getInventory()));
        }
        return resolvedContainers;
    }

    public static boolean isOrdinaryEquipmentFuel(Gas gas) {
        return gas.isUsableInEquipment();
    }

    public static GasStack getFirstEquipmentFuel(Player player) {
        return findFirstGasContent(player, CanisterContainerSuppliers::isOrdinaryEquipmentFuel);
    }

    public static GasStack getFirstAvailableGasContent(Player player) {
        return findFirstGasContent(player, gas -> true);
    }

    public static void invalidateCache(Player player) {
        synchronized (SUPPLIER_CACHE) {
            SUPPLIER_CACHE.remove(player);
        }
    }

    public static void invalidateCaches(Level level) {
        synchronized (SUPPLIER_CACHE) {
            SUPPLIER_CACHE.values().removeIf(cache -> {
                Level cachedLevel = cache.level().get();
                return cachedLevel == null || cachedLevel == level;
            });
        }
    }

    static CanisterSupplierSnapshot getFirstCanisterSupplierSnapshot(Player player, Predicate<Gas> acceptsGas) {
        for (GasCanisterContainer container : getAllSuppliers(player)) {
            for (int tankIndex = 0; tankIndex < container.getTanks(); tankIndex++) {
                GasStack gasContent = container.getGasInTank(tankIndex);
                Gas gasType = gasContent.getGasType();
                if (gasContent.isEmpty() || !acceptsGas.test(gasType)) {
                    continue;
                }

                boolean creative = container instanceof CreativeGasCanisterContainerContents;
                if (container instanceof GasCanisterPackContainerContents packContents) {
                    creative = packContents.isCreative(tankIndex);
                }
                return new CanisterSupplierSnapshot(gasContent, container.getTankMaxAmount(tankIndex), container.getTankPressurePa(tankIndex), creative);
            }
        }
        return CanisterSupplierSnapshot.EMPTY;
    }

    private static GasStack findFirstGasContent(Player player, Predicate<Gas> acceptsGas) {
        for (GasCanisterContainer container : getAllSuppliers(player)) {
            for (int tankIndex = 0; tankIndex < container.getTanks(); tankIndex++) {
                GasStack gasContent = container.getGasInTank(tankIndex);
                Gas gasType = gasContent.getGasType();
                if (gasContent.isEmpty() || !acceptsGas.test(gasType)) {
                    continue;
                }

                return gasContent;
            }
        }
        return GasStack.EMPTY;
    }

    private static List<GasCanisterContainer> getOffhandCanister(Player player) {
        ItemStack offhand = player.getOffhandItem();
        if (offhand.isEmpty()) {
            return List.of();
        }

        GasCanisterContainer container = offhand.getCapability(CanisterCapabilities.ITEM);
        if (container == null) {
            return List.of();
        }

        return List.of(container);
    }

    private static List<GasCanisterContainer> getCanisterContainersInInventory(Player player) {
        List<GasCanisterContainer> containers = new ArrayList<>();
        ItemStack offhand = player.getOffhandItem();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || offhand == stack) {
                continue;
            }

            GasCanisterContainer container = stack.getCapability(CanisterCapabilities.ITEM);
            if (container == null) {
                continue;
            }

            containers.add(container);
        }
        return containers;
    }

    record CanisterSupplierSnapshot(GasStack content, long maxAmount, long pressurePa, boolean creative) {
        private static final CanisterSupplierSnapshot EMPTY = new CanisterSupplierSnapshot(GasStack.EMPTY, 0, 0, false);

        CanisterSupplierSnapshot {
            content = content.copy();
        }
    }

    public enum SupplyOrder {
        EQUIPPED_SLOT,
        SLOT_ORDER,
        CONTAINER_PRIORITY
    }

    private record ContainerSupplier(Function<Player, List<GasCanisterContainer>> supplier, SupplyOrder order) {}

    private record SuppliedContainer(GasCanisterContainer container, SupplyOrder order) {}

    private record InventorySlot(int index, WeakReference<ItemStack> stack, ItemStack snapshot) {}

    private record SupplierCache(WeakReference<Level> level, long gameTime, WeakReference<List<GasCanisterContainer>> containers, List<InventorySlot> occupiedSlots) {
        private static SupplierCache capture(Level level, long gameTime, List<GasCanisterContainer> containers, Inventory inventory) {
            List<InventorySlot> occupied = new ArrayList<>();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.isEmpty()) {
                    continue;
                }

                occupied.add(new InventorySlot(slot, new WeakReference<>(stack), stack.copy()));
            }
            return new SupplierCache(new WeakReference<>(level), gameTime, new WeakReference<>(containers), List.copyOf(occupied));
        }

        private boolean matches(Inventory inventory) {
            int occupied = 0;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.isEmpty()) {
                    continue;
                }

                if (occupied == occupiedSlots.size()) {
                    return false;
                }

                InventorySlot previous = occupiedSlots.get(occupied++);
                if (previous.index() != slot || previous.stack().get() != stack || !ItemStack.matches(previous.snapshot(), stack)) {
                    return false;
                }
            }
            return occupied == occupiedSlots.size();
        }
    }
}
