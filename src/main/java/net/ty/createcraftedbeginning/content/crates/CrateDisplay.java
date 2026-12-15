package net.ty.createcraftedbeginning.content.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CrateDisplay {
    private final CrateBlockEntityStorage storage;

    CrateDisplay(CrateBlockEntityStorage storage) {
        this.storage = storage;
    }

    int maxValue() {
        return storage.handler().getConfiguredCapacity();
    }

    int currentValue() {
        return Math.min(storage.storedCount(), maxValue());
    }

    MutableComponent format(int value) {
        return CCBLang.text(String.valueOf(value) + ' ').add(CCBLang.translate("gui.threshold.items")).component();
    }

    void addToGoggleTooltip(List<Component> tooltip) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.crates.header");
        int indent = GoggleTooltip.isVisible(tooltip, Section.BLOCK_NAME) ? 1 : 0;
        ItemStack storedItem = storage.storedItem();
        int storedCount = storage.storedCount();
        int capacity = maxValue();
        if (storedItem.isEmpty() || storedCount == 0 || !GoggleTooltip.isVisible(tooltip, Section.ITEM_STORAGE)) {
            CCBLang.translate("gui.crates.capacity").style(ChatFormatting.GRAY).add(CCBLang.number(capacity).style(ChatFormatting.GOLD)).forGoggles(tooltip, indent);
            return;
        }

        CCBLang.itemName(storedItem).style(ChatFormatting.GRAY).forGoggles(tooltip, indent);
        CCBLang.number(storedCount).style(ChatFormatting.GOLD).add(CCBLang.text(" / ").style(ChatFormatting.GRAY)).add(CCBLang.number(capacity).style(ChatFormatting.DARK_GRAY)).forGoggles(tooltip, indent);
    }
}
