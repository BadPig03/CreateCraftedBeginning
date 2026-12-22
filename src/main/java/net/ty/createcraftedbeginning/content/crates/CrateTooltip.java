package net.ty.createcraftedbeginning.content.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CrateTooltip {
    private CrateTooltip() {
    }

    static void append(ItemStack crateStack, int capacity, List<Component> tooltips) {
        CrateContents storedContents = PortableCrateStorage.read(crateStack);
        ItemStack storedItem = storedContents.content();
        int storedCount = storedContents.count();
        if (!storedItem.isEmpty()) {
            tooltips.add(CCBLang.translate("gui.sturdy_crate.item").add(CCBLang.itemName(storedItem)).style(ChatFormatting.GRAY).component());
        }

        ItemStack filter = storedContents.filterItem();
        if (!filter.isEmpty()) {
            tooltips.add(CCBLang.translate("gui.crates.filter").add(CCBLang.itemName(filter)).style(ChatFormatting.GRAY).component());
        }

        tooltips.add(CCBLang.translate("gui.sturdy_crate.capacity").style(ChatFormatting.GRAY).add(CCBLang.number(storedCount).style(ChatFormatting.GOLD)).add(CCBLang.text(" / ").style(ChatFormatting.GRAY)).add(CCBLang.number(capacity).style(ChatFormatting.DARK_GRAY)).component());
    }
}
