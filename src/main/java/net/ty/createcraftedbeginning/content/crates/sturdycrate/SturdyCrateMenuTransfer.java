package net.ty.createcraftedbeginning.content.crates.sturdycrate;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.crates.CrateContents;
import net.ty.createcraftedbeginning.content.crates.PortableCrateStorage;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SturdyCrateMenuTransfer {
    private SturdyCrateMenuTransfer() {
    }

    static boolean clickSlot(ItemStack crate, Slot slot, ClickAction action, Player player) {
        if (!canTransfer(crate, slot, action, player)) {
            return false;
        }

        CrateContents contents = PortableCrateStorage.read(crate);
        ItemStack source = slot.getItem();
        if (source.isEmpty()) {
            ItemStack output = extractStack(contents);
            if (output.isEmpty()) {
                return false;
            }

            int offered = output.getCount();
            int moved = offered - slot.safeInsert(output).getCount();
            if (moved <= 0) {
                return true;
            }

            PortableCrateStorage.write(crate, contents.afterExtraction(moved));
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE);
            return true;
        }

        int amount = insertionCount(contents, source, player);
        if (amount <= 0) {
            return true;
        }

        ItemStack taken = slot.safeTake(amount, amount, player);
        if (taken.isEmpty()) {
            return true;
        }

        CrateContents inserted = contents.afterInsertion(taken, taken.getCount());
        PortableCrateStorage.write(crate, inserted);
        onInserted(player, inserted);
        return true;
    }

    static boolean clickCrate(ItemStack crate, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
        if (!canTransfer(crate, slot, action, player) || !slot.allowModification(player)) {
            return false;
        }

        CrateContents contents = PortableCrateStorage.read(crate);
        CrateContents nextContents;
        ItemStack nextCursor;
        boolean taking = carried.isEmpty();
        if (taking) {
            nextCursor = extractStack(contents);
            if (nextCursor.isEmpty()) {
                return false;
            }

            nextContents = contents.afterExtraction(nextCursor.getCount());
        }
        else {
            int amount = insertionCount(contents, carried, player);
            if (amount <= 0) {
                return true;
            }

            nextCursor = carried.copyWithCount(carried.getCount() - amount);
            nextContents = contents.afterInsertion(carried, amount);
        }

        ItemStack updated = crate.copy();
        PortableCrateStorage.write(updated, nextContents);
        if (!slot.mayPlace(updated) || slot.getMaxStackSize(updated) < updated.getCount() || !cursor.set(nextCursor)) {
            return true;
        }

        slot.setByPlayer(updated, crate);
        if (taking) {
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE);
        }
        else {
            onInserted(player, nextContents);
        }
        return true;
    }

    private static void onInserted(Player player, CrateContents contents) {
        player.playSound(SoundEvents.BUNDLE_INSERT);
        if (!(player instanceof ServerPlayer) || player instanceof FakePlayer) {
            return;
        }

        if (!SturdyCrateBlockEntity.qualifiesForLavaSea(contents.content(), contents.count())) {
            return;
        }

        CCBAdvancements.PORTABLE_LAVA_SEA.awardTo(player);
    }

    private static boolean canTransfer(ItemStack crate, Slot slot, ClickAction action, Player player) {
        return action == ClickAction.SECONDARY && crate.getCount() == 1 && !player.isSpectator() && slot.isActive() && !slot.isFake();
    }

    private static ItemStack extractStack(CrateContents contents) {
        ItemStack stored = contents.content();
        return stored.copyWithCount(Math.min(contents.count(), stored.getMaxStackSize()));
    }

    private static int insertionCount(CrateContents contents, ItemStack input, Player player) {
        int remaining = CCBConfig.server().storage.sturdyCrate.itemCapacity.get() - contents.count();
        if (remaining <= 0 || !input.canFitInsideContainerItems()) {
            return 0;
        }

        if (contents.count() > 0 && !ItemStack.isSameItemSameComponents(contents.content(), input)) {
            return 0;
        }

        if (!FilterItemStack.of(contents.filterItem()).test(player.level(), input)) {
            return 0;
        }

        return Math.min(remaining, input.getCount());
    }
}
