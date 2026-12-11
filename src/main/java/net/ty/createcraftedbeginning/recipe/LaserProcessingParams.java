package net.ty.createcraftedbeginning.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserProcessingParams extends ProcessingRecipeParams {
    static final MapCodec<LaserProcessingParams> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            codec(LaserProcessingParams::new).forGetter(Function.identity()),
            Codec.doubleRange(0, Double.MAX_VALUE).optionalFieldOf("minimum_flux", 0.0).forGetter(LaserProcessingParams::minimumFlux)
    ).apply(instance, (params, flux) -> {
        params.minimumFlux = flux;
        return params;
    }));
    static final StreamCodec<RegistryFriendlyByteBuf, LaserProcessingParams> STREAM_CODEC = streamCodec(LaserProcessingParams::new);

    private double minimumFlux;

    static LaserProcessingParams polishingDisplay(Ingredient input, ItemStack output) {
        LaserProcessingParams params = new LaserProcessingParams();
        params.ingredients.add(input);
        params.results.add(new ProcessingOutput(output.copy(), 1));
        return params;
    }

    double minimumFlux() {
        return minimumFlux;
    }

    @Override
    protected void encode(RegistryFriendlyByteBuf buffer) {
        super.encode(buffer);
        buffer.writeDouble(minimumFlux);
    }

    @Override
    protected void decode(RegistryFriendlyByteBuf buffer) {
        super.decode(buffer);
        minimumFlux = buffer.readDouble();
    }
}
