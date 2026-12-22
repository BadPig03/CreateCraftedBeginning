package net.ty.createcraftedbeginning.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeParams;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExtractionRecipe extends GasExchangeRecipe {
    public static final int DEFAULT_MUD_OUTPUT_GU = 500;

    private final long maximumPressurePa;

    public GasExtractionRecipe(GasProcessingRecipeParams params) {
        this(params, Long.MAX_VALUE);
    }

    public GasExtractionRecipe(GasProcessingRecipeParams params, long maximumPressurePa) {
        super(CCBRecipeTypes.GAS_EXTRACTION, params);
        this.maximumPressurePa = maximumPressurePa;
    }

    @Override
    protected int getMaxGasOutputCount() {
        return 1;
    }

    @Override
    protected void validateSpecial(List<String> errors) {
        super.validateSpecial(errors);
        if (gasResults.size() != 1 || getPrimaryGasResult().isEmpty()) {
            errors.add("Gas extraction recipes require exactly one non-empty gas output.");
        }
        if (maximumPressurePa < 0) {
            errors.add("Gas extraction maximum pressure must be non-negative; got " + maximumPressurePa + " Pa.");
        }
    }

    public long getMaximumPressurePa() {
        return maximumPressurePa;
    }

    public static final class Serializer implements RecipeSerializer<GasExtractionRecipe> {
        private static final MapCodec<GasExtractionRecipe> CODEC = RecordCodecBuilder.<GasExtractionRecipe>mapCodec(instance -> instance.group(GasProcessingRecipeParams.CODEC.forGetter(GasExtractionRecipe::getParams), Codec.LONG.optionalFieldOf("maximum_pressure", Long.MAX_VALUE).forGetter(GasExtractionRecipe::getMaximumPressurePa)).apply(instance, GasExtractionRecipe::new)).validate(recipe -> {
            List<String> errors = recipe.validate();
            if (!errors.isEmpty()) {
                return DataResult.error(() -> String.join("\n", errors));
            }

            return DataResult.success(recipe);
        });
        private static final StreamCodec<RegistryFriendlyByteBuf, GasExtractionRecipe> STREAM_CODEC = StreamCodec.composite(GasProcessingRecipeParams.STREAM_CODEC, GasExtractionRecipe::getParams, ByteBufCodecs.VAR_LONG, GasExtractionRecipe::getMaximumPressurePa, GasExtractionRecipe::new);

        @Override
        public MapCodec<GasExtractionRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GasExtractionRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
