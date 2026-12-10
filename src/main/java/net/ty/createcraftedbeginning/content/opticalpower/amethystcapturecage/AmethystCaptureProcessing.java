package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureProcessing {
    private @Nullable CustomData unprocessedItem;
    private @Nullable Generation recipeGeneration;

    private static boolean ejectSurplus(ServerLevel level, AmethystCaptureCageBlockEntity cage, CustomData input, ItemStack result, int surplus) {
        BlockPos pos = cage.getBlockPos();
        int limit = result.getMaxStackSize();
        List<ItemEntity> emitted = new ArrayList<>();
        boolean complete = false;
        try {
            for (int remaining = surplus; remaining > 0; remaining -= limit) {
                ItemStack stack = result.copyWithCount(Math.min(remaining, limit));
                ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, stack);
                drop.setDefaultPickUpDelay();
                emitted.add(drop);
                if (!level.addFreshEntity(drop)) {
                    return false;
                }

                if (cage.isRemoved() || cage.components().get(CCBDataComponents.CAGED_ITEM) != input) {
                    return false;
                }
            }
            complete = true;
            return true;
        }
        finally {
            if (!complete) {
                emitted.forEach(ItemEntity::discard);
            }
        }
    }

    void process(ServerLevel level, AmethystCaptureCageBlockEntity cage, CustomData item) {
        RecipeManager manager = level.getRecipeManager();
        Generation generation = CCBRecipeReloads.getGeneration(manager);
        if (unprocessedItem == item && recipeGeneration == generation) {
            return;
        }

        Provider registries = level.registryAccess();
        ItemStack stack = AmethystCaptureStack.read(item, registries);
        SingleRecipeInput input = new SingleRecipeInput(stack);
        RecipeHolder<LaserProcessingRecipe> match = manager.getRecipeFor(CCBRecipeTypes.LASER_PROCESSING.<SingleRecipeInput, LaserProcessingRecipe>getType(), input, level).orElse(null);
        if (match == null) {
            unprocessedItem = item;
            recipeGeneration = generation;
            return;
        }

        ItemStack result = match.value().assemble(input, registries);
        int total = result.getCount() * stack.getCount();
        int limit = result.getMaxStackSize();
        result.setCount(Math.min(total, limit));
        CustomData processed = AmethystCaptureStack.replace(item, registries, result);
        int surplus = total - result.getCount();
        if (surplus > 0 && !ejectSurplus(level, cage, item, result, surplus)) {
            return;
        }

        cage.updateContents(level, CCBDataComponents.CAGED_ITEM, processed, true);
        BlockPos pos = cage.getBlockPos();
        level.sendParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.18, 0.14, 0.18, 0.65);
    }
}
