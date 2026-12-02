package net.ty.createcraftedbeginning.api.weatherflares;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WeatherFlareSources {
    private static final List<Function<Player, List<ItemStack>>> FLARE_SUPPLIERS = new ArrayList<>();

    private WeatherFlareSources() {
    }

    @SuppressWarnings("unused")
    public static void register(Function<Player, List<ItemStack>> supplier) {
        FLARE_SUPPLIERS.add(supplier);
    }

    public static List<ItemStack> findInInventory(Player player) {
        List<ItemStack> flares = new ArrayList<>();

        ItemStack offHandItem = player.getOffhandItem();
        if (WeatherFlareQueries.isValidFlare(offHandItem)) {
            flares.add(offHandItem);
        }

        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (!WeatherFlareQueries.isValidFlare(item) || offHandItem == item) {
                continue;
            }

            flares.add(item);
        }
        return flares;
    }

    @SuppressWarnings("unused")
    public static @Unmodifiable List<ItemStack> findAll(Player player) {
        List<ItemStack> inventoryFlares = findInInventory(player);
        return Stream.concat(inventoryFlares.stream(), FLARE_SUPPLIERS.stream().flatMap(supplier -> supplier.apply(player).stream())).filter(WeatherFlareQueries::isValidFlare).toList();
    }

    public static ItemStack findFirst(Player player) {
        Source source = findFirstSource(player);
        if (source == null) {
            return ItemStack.EMPTY;
        }

        return source.selected;
    }

    /** Binds a shot to its original inventory slot or registered supplier. */
    @Nullable
    public static Source findFirstSource(Player player) {
        ItemStack offHandItem = player.getOffhandItem();
        if (WeatherFlareQueries.isValidFlare(offHandItem)) {
            return new Source(offHandItem, player::getOffhandItem);
        }

        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (item == offHandItem || !WeatherFlareQueries.isValidFlare(item)) {
                continue;
            }

            int slot = i;
            return new Source(item, () -> inventory.getItem(slot));
        }

        for (Function<Player, List<ItemStack>> supplier : FLARE_SUPPLIERS) {
            for (ItemStack flare : supplier.apply(player)) {
                if (!WeatherFlareQueries.isValidFlare(flare)) {
                    continue;
                }

                return new Source(flare, () -> {
                    for (ItemStack current : supplier.apply(player)) {
                        if (current == flare) {
                            return current;
                        }
                    }
                    return ItemStack.EMPTY;
                });
            }
        }
        return null;
    }

    public static final class Source {
        private final ItemStack selected;
        private final Supplier<ItemStack> currentStack;

        private Source(ItemStack selected, Supplier<ItemStack> currentStack) {
            this.selected = selected;
            this.currentStack = currentStack;
        }

        private static boolean matchesShot(ItemStack current, ItemStack shot) {
            return WeatherFlareQueries.isValidFlare(current) && ItemStack.isSameItemSameComponents(current, shot);
        }

        public ItemStack createShotStack() {
            return selected.copyWithCount(1);
        }

        public boolean contains(ItemStack shot) {
            return matchesShot(currentStack.get(), shot);
        }

        public boolean consumeOne(ItemStack shot) {
            ItemStack current = currentStack.get();
            if (!matchesShot(current, shot)) {
                return false;
            }

            current.shrink(1);
            return true;
        }
    }
}
