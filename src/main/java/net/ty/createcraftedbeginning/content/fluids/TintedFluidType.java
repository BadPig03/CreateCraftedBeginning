package net.ty.createcraftedbeginning.content.fluids;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class TintedFluidType extends FluidType {
    private final ResourceLocation stillTexture;
    private final ResourceLocation flowingTexture;

    TintedFluidType(Properties properties, ResourceLocation stillTexture, ResourceLocation flowingTexture) {
        super(properties);
        this.stillTexture = stillTexture;
        this.flowingTexture = flowingTexture;
    }

    public final ResourceLocation clientStillTexture() {
        return stillTexture;
    }

    public final ResourceLocation clientFlowingTexture() {
        return flowingTexture;
    }

    public final @Nullable Vector3f clientCustomFogColor() {
        return getCustomFogColor();
    }

    public final float clientFogDistanceModifier() {
        return getFogDistanceModifier();
    }

    @SuppressWarnings("SameReturnValue")
    abstract int getStackTintColor();

    @SuppressWarnings("SameReturnValue")
    abstract int getWorldTintColor();

    @Nullable Vector3f getCustomFogColor() {
        return null;
    }

    float getFogDistanceModifier() {
        return 1;
    }
}
