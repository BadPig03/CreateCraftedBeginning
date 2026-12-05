package net.ty.createcraftedbeginning.compat.kubejs.registry;

import dev.latvian.mods.kubejs.registry.BuilderBase;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasBuilder;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import net.ty.createcraftedbeginning.registry.CCBRegistries;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasKubeJSBuilder extends BuilderBase<Gas> {
    private final GasBuilder builder = GasBuilder.builder();

    public GasKubeJSBuilder(ResourceLocation id) {
        super(id);
    }

    @Override
    public Gas createObject() {
        return new Gas(builder);
    }

    @Override
    public GasKubeJSBuilder tag(ResourceLocation[] locations) {
        super.tag(locations);
        for (ResourceLocation location : locations) {
            builder.tag(TagKey.create(CCBRegistries.GAS_REGISTRY_KEY, location));
        }
        return this;
    }

    @SuppressWarnings("unused")
    public GasKubeJSBuilder defaultTexture() {
        builder.texture(null);
        return this;
    }

    public GasKubeJSBuilder texture(ResourceLocation location) {
        builder.texture(location);
        return this;
    }

    @SuppressWarnings("unused")
    public GasKubeJSBuilder tint(@Nullable Object tint) {
        builder.tint((int) KubeJSIntegers.requireInRange(tint, "Gas tint", 0, 0xFFFFFF));
        return this;
    }

    @SuppressWarnings("unused")
    public GasKubeJSBuilder usableInEquipment(boolean usableInEquipment) {
        builder.usableInEquipment(usableInEquipment);
        return this;
    }

    @SuppressWarnings("unused")
    public GasKubeJSBuilder alpha(@Nullable Object alpha) {
        builder.alpha((int) KubeJSIntegers.requireInRange(alpha, "Gas alpha", 0, 255));
        return this;
    }
}
