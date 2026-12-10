package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record AmethystCaptureCageDisplay(boolean item, Component name) {
    private static final MapCodec<ResourceLocation> ENTITY_ID = ResourceLocation.CODEC.fieldOf(Entity.ID_TAG);

    static @Nullable AmethystCaptureCageDisplay read(DataComponentMap contents, @Nullable Provider registries) {
        CustomData item = contents.get(CCBDataComponents.CAGED_ITEM);
        if (item != null && registries != null) {
            ItemStack stack = AmethystCaptureStack.read(item, registries);
            if (stack.isEmpty()) {
                return null;
            }

            MutableComponent name = Component.empty().withStyle(ChatFormatting.GOLD);
            stack.getHoverName().visit((style, text) -> {
                name.append(Component.literal(text).withStyle(style.withColor(ChatFormatting.GOLD)));
                return Optional.empty();
            }, Style.EMPTY);
            name.append(" ×" + stack.getCount());
            return new AmethystCaptureCageDisplay(true, name);
        }

        CustomData mob = contents.get(CCBDataComponents.CAGED_MOB);
        if (mob == null) {
            return null;
        }

        return mob.read(ENTITY_ID).result().flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional).map(EntityType::getDescription).map(name -> new AmethystCaptureCageDisplay(false, name.copy().withStyle(ChatFormatting.GOLD))).orElse(null);
    }

    Component itemTooltip() {
        String key = item ? "item.createcraftedbeginning.amethyst_capture_cage.item_occupant" : "item.createcraftedbeginning.amethyst_capture_cage.occupant";
        return Component.translatable(key, name).withStyle(ChatFormatting.GRAY);
    }

    void addToGoggleTooltip(List<Component> tooltip) {
        String key = item ? "gui.amethyst_capture_cage.item" : "gui.amethyst_capture_cage.mob";
        CCBLang.translate("gui.amethyst_capture_cage.header").forGoggles(tooltip);
        CCBLang.translate(key).style(ChatFormatting.GRAY).forGoggles(tooltip);
        CCBLang.builder().add(name).forGoggles(tooltip, 1);
    }
}
