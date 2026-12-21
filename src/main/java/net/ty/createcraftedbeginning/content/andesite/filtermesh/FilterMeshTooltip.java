package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshTooltip {
    private FilterMeshTooltip() {
    }

    public static boolean addToGoggles(List<Component> tooltip, ItemStack filter, boolean enabled) {
        if (filter.isEmpty()) {
            return false;
        }

        if (!tooltip.isEmpty()) {
            tooltip.add(CommonComponents.EMPTY);
        }
        CCBLang.translate("gui.filter_mesh.installed_type").style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.builder().add(processingTypeName(filter, enabled)).forGoggles(tooltip, 1);
        return true;
    }

    static MutableComponent processingTypeName(ItemStack filter, boolean enabled) {
        ChatFormatting color = enabled ? ChatFormatting.AQUA : ChatFormatting.GRAY;
        return FilterMeshItem.getFanProcessingTypeId(filter).map(typeId -> Component.translatableWithFallback(typeId.toLanguageKey("fan_processing_type"), typeId.toString()).withStyle(color)).orElseGet(() -> Component.translatable("fan_processing_type.empty").withStyle(ChatFormatting.GRAY));
    }
}
