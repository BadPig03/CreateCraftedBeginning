package net.ty.createcraftedbeginning.registry.registrate;

import com.tterrag.registrate.builders.Builder;
import com.tterrag.registrate.util.entry.RegistryEntry;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.ty.createcraftedbeginning.registry.CCBCreativeTabLayout.CCBCreativeTabSection;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBCreativeSectionTracker {
    private static final Map<ResourceKey<?>, CCBCreativeTabSection> SECTION_LOOKUP = new ConcurrentHashMap<>();

    private CCBCreativeSectionTracker() {
    }

    public static <R extends ItemLike, B extends Builder<R, ?, ?, ?>> NonNullUnaryOperator<B> inSection(CCBCreativeTabSection section) {
        return builder -> {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(builder.getOwner().getModid(), builder.getName());
            ResourceKey<R> key = ResourceKey.create(builder.getRegistryKey(), id);
            SECTION_LOOKUP.put(key, section);
            if (key.isFor(Registries.BLOCK)) {
                SECTION_LOOKUP.putIfAbsent(ResourceKey.create(Registries.ITEM, id), section);
            }

            return builder;
        };
    }

    public static @Nullable CCBCreativeTabSection getSection(RegistryEntry<?, ?> entry) {
        return SECTION_LOOKUP.get(entry.getKey());
    }

    public static boolean isOutOfSection(RegistryEntry<?, ?> entry, CCBCreativeTabSection section) {
        return getSection(entry) != section;
    }
}
