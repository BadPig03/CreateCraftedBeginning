package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipesKubeEvent;
import dev.latvian.mods.kubejs.script.ConsoleJS;
import dev.latvian.mods.kubejs.util.ErrorStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class MachineKubeRecipe extends KubeRecipe {
    @Override
    public KubeRecipe serializeChanges() {
        if (!newRecipe && !hasChanged()) {
            return this;
        }

        try {
            afterLoaded(new ErrorStack());
            validateScriptSettings();
            super.serializeChanges();
            Recipe<?> recipe = type.schemaType.getSerializer().codec().codec().parse(type.event.ops.json(), json).getOrThrow(error -> new IllegalStateException("Failed to decode recipe for serializer '" + type.idString + "': " + error));
            if (!(recipe instanceof ProcessingRecipe<?, ?>)) {
                throw new IllegalArgumentException("Recipe must be a CCB processing recipe; got serializer '" + type.idString + "'.");
            }
        }
        catch (RuntimeException exception) {
            ResourceLocation recipeId = getOrCreateId();
            JsonObject original = originalJson;
            if (original != null) {
                json = original.deepCopy();
                ConsoleJS.SERVER.error("Failed to validate edits to CCB machine recipe '%s'; keeping the original recipe: %s".formatted(recipeId, exception.getMessage()), sourceLine, exception, RecipesKubeEvent.CREATE_RECIPE_SKIP_ERROR);
                return this;
            }

            ConsoleJS.SERVER.error("Failed to validate CCB machine recipe '%s'; skipping the new recipe: %s".formatted(recipeId, exception.getMessage()), sourceLine, exception, RecipesKubeEvent.CREATE_RECIPE_SKIP_ERROR);
            json = new JsonObject();
            json.addProperty("type", type.idString);
            JsonObject condition = new JsonObject();
            condition.addProperty("type", "neoforge:false");
            JsonArray conditions = new JsonArray();
            conditions.add(condition);
            json.add("neoforge:conditions", conditions);
        }

        return this;
    }

    protected void validateScriptSettings() {
    }
}
