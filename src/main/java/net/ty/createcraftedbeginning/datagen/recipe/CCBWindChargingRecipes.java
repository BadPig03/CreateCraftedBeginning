package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.datagen.recipe.generator.WindChargingRecipeGen;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBTags;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

import static net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction.CHARGE;
import static net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction.CLEAR_ILL;
import static net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction.CYCLE_CREATIVE;
import static net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction.RETURN_ONLY;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public class CCBWindChargingRecipes extends WindChargingRecipeGen {
    private final GeneratedRecipe CAKE = create("cake", CHARGE, builder -> builder.require(Items.CAKE).duration(2434));
    private final GeneratedRecipe BUILDERS_TEA = create("builders_tea", RETURN_ONLY, builder -> builder.require(AllItems.BUILDERS_TEA).output(Items.GLASS_BOTTLE));
    private final GeneratedRecipe MILK = create("milk", CLEAR_ILL, builder -> builder.require(CCBTags.commonFluidTag("milk"), 1000));
    private final GeneratedRecipe MILK_BUCKET = create("milk_bucket", CLEAR_ILL, builder -> builder.require(Items.MILK_BUCKET));
    private final GeneratedRecipe MILK_ICE_CREAM = create("milk_ice_cream", CLEAR_ILL, builder -> builder.require(CCBItems.MILK_ICE_CREAM));
    private final GeneratedRecipe CREATIVE_ICE_CREAM = create("creative_ice_cream", CYCLE_CREATIVE, builder -> builder.require(CCBItems.CREATIVE_ICE_CREAM));

    public CCBWindChargingRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
