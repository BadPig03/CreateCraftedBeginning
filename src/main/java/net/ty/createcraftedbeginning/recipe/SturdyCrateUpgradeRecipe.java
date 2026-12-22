package net.ty.createcraftedbeginning.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe.Serializer;
import net.ty.createcraftedbeginning.content.crates.PortableCrateStorage;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SturdyCrateUpgradeRecipe extends ShapedRecipe {
    private SturdyCrateUpgradeRecipe(ShapedRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return CCBRecipeTypes.STURDY_CRATE_UPGRADE.get();
    }

    @Override
    public ItemStack assemble(CraftingInput input, Provider registries) {
        for (ItemStack ingredient : input.items()) {
            if (!CCBBlocks.BRASS_CRATE_BLOCK.isIn(ingredient)) {
                continue;
            }

            ItemStack result = super.assemble(input, registries);
            PortableCrateStorage.write(result, PortableCrateStorage.read(ingredient));
            return result;
        }

        return ItemStack.EMPTY;
    }

    static final class UpgradeSerializer implements RecipeSerializer<SturdyCrateUpgradeRecipe> {
        private static final MapCodec<SturdyCrateUpgradeRecipe> CODEC = Serializer.CODEC.xmap(SturdyCrateUpgradeRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, SturdyCrateUpgradeRecipe> STREAM_CODEC = Serializer.STREAM_CODEC.map(SturdyCrateUpgradeRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<SturdyCrateUpgradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, SturdyCrateUpgradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
