package net.ty.createcraftedbeginning.recipe;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.compat.jei.category.sequencedAssembly.SequencedAssemblySubCategory;
import com.simibubi.create.content.equipment.sandPaper.SandPaperPolishingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.compat.jei.category.LaserAssemblySubCategory;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserProcessingRecipe extends ProcessingRecipe<SingleRecipeInput, LaserProcessingParams> implements IAssemblyRecipe {
    public static final int DEFAULT_PROCESSING_TIME = 20;

    public LaserProcessingRecipe(LaserProcessingParams params) {
        super(CCBRecipeTypes.LASER_PROCESSING, params);
        if (processingDuration <= 0) {
            processingDuration = DEFAULT_PROCESSING_TIME;
        }
    }

    public static LaserProcessingRecipe polishingDisplay(Ingredient input, ItemStack output) {
        return new LaserProcessingRecipe(LaserProcessingParams.polishingDisplay(input, output));
    }

    public static @Nullable RecipeHolder<? extends Recipe<SingleRecipeInput>> find(Level level, SingleRecipeInput input, boolean polishingEnabled) {
        boolean inAssembly = input.item().has(AllDataComponents.SEQUENCED_ASSEMBLY);
        if (!inAssembly) {
            RecipeHolder<LaserProcessingRecipe> nativeRecipe = level.getRecipeManager().getRecipeFor(CCBRecipeTypes.LASER_PROCESSING.<SingleRecipeInput, LaserProcessingRecipe>getType(), input, level).orElse(null);
            if (nativeRecipe != null) {
                return nativeRecipe;
            }
        }

        SingleRecipeInput unit = new SingleRecipeInput(input.item().copyWithCount(1));
        RecipeHolder<LaserProcessingRecipe> step = SequencedAssemblyRecipe.getRecipe(level, unit, CCBRecipeTypes.LASER_PROCESSING.getType(), LaserProcessingRecipe.class, holder -> !AllRecipeTypes.shouldIgnoreInAutomation(holder)).orElse(null);
        if (step != null || inAssembly || !polishingEnabled) {
            return step;
        }

        return SandPaperPolishingRecipe.getMatchingRecipes(level, input.item()).stream().filter(holder -> !AllRecipeTypes.shouldIgnoreInAutomation(holder)).findFirst().orElse(null);
    }

    public double minimumFlux() {
        return params.minimumFlux();
    }

    public Component fluxRequirement() {
        return Component.translatable("createcraftedbeginning.recipe.laser_processing.minimum_flux", BigDecimal.valueOf(minimumFlux()).stripTrailingZeros().toPlainString());
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredients.getFirst().test(input.item());
    }

    @Override
    protected boolean canSpecifyDuration() {
        return true;
    }

    @Override
    protected int getMaxInputCount() {
        return 1;
    }

    @Override
    protected int getMaxOutputCount() {
        return 1;
    }

    @Override
    public List<String> validate() {
        List<String> errors = super.validate();
        if (ingredients.isEmpty() || results.isEmpty()) {
            errors.add("Laser processing requires one item ingredient and one item output.");
        }
        return errors;
    }

    @Override
    public Component getDescriptionForAssembly() {
        return Component.translatable("createcraftedbeginning.recipe.laser_processing");
    }

    @Override
    public void addRequiredMachines(Set<ItemLike> machines) {
        machines.add(CCBBlocks.LASER_EMITTER_BLOCK.get());
        machines.add(CCBItems.AMETHYST_CAPTURE_CAGE.get());
    }

    @Override
    public void addAssemblyIngredients(List<Ingredient> list) {
    }

    @Override
    public Supplier<Supplier<SequencedAssemblySubCategory>> getJEISubCategory() {
        return () -> LaserAssemblySubCategory::new;
    }

    static final class Serializer implements RecipeSerializer<LaserProcessingRecipe> {
        private final MapCodec<LaserProcessingRecipe> codec = ProcessingRecipe.codec(LaserProcessingRecipe::new, LaserProcessingParams.CODEC);
        private final StreamCodec<RegistryFriendlyByteBuf, LaserProcessingRecipe> streamCodec = ProcessingRecipe.streamCodec(LaserProcessingRecipe::new, LaserProcessingParams.STREAM_CODEC);

        @Override
        public MapCodec<LaserProcessingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, LaserProcessingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
