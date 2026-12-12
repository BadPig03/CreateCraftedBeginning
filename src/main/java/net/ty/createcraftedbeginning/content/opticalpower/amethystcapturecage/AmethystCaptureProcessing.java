package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.simibubi.create.AllDataComponents;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureProcessing {
    private @Nullable ItemContainerContents currentItem;
    private @Nullable Generation recipeGeneration;
    private @Nullable Boolean fallbackPolishingEnabled;
    private double minimumFlux;
    private int remainingTicks;
    private long lastTick = Long.MIN_VALUE;

    private static void pack(List<ItemStack> stacks, ItemStack output) {
        int remaining = output.getCount();
        for (ItemStack stack : stacks) {
            if (!ItemStack.isSameItemSameComponents(stack, output)) {
                continue;
            }

            int added = Math.min(remaining, stack.getMaxStackSize() - stack.getCount());
            stack.grow(added);
            remaining -= added;
            if (remaining == 0) {
                return;
            }
        }
        while (remaining > 0) {
            int count = Math.min(remaining, output.getMaxStackSize());
            stacks.add(output.copyWithCount(count));
            remaining -= count;
        }
    }

    private static List<ItemStack> prepare(ServerLevel level, Recipe<SingleRecipeInput> matched, SingleRecipeInput input, int count) {
        List<ItemStack> outputs = new ArrayList<>();
        if (matched instanceof LaserProcessingRecipe recipe) {
            for (int i = 0; i < count; i++) {
                for (ItemStack output : recipe.rollResults(level.random)) {
                    pack(outputs, output);
                }
            }
        }
        else {
            ItemStack output = matched.assemble(input, level.registryAccess());
            for (int i = 0; i < count; i++) {
                pack(outputs, output);
            }
        }

        return outputs;
    }

    boolean hasRecipe(ServerLevel level, ItemContainerContents item, boolean polishingEnabled) {
        Generation generation = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        if (currentItem != item || recipeGeneration != generation || fallbackPolishingEnabled != null && fallbackPolishingEnabled != polishingEnabled) {
            currentItem = item;
            recipeGeneration = generation;
            RecipeHolder<? extends Recipe<SingleRecipeInput>> match = LaserProcessingRecipe.find(level, new SingleRecipeInput(item.copyOne()), polishingEnabled);
            if (match != null && match.value() instanceof LaserProcessingRecipe laser) {
                fallbackPolishingEnabled = null;
                remainingTicks = laser.getProcessingDuration();
                minimumFlux = laser.minimumFlux();
            }
            else {
                fallbackPolishingEnabled = polishingEnabled;
                remainingTicks = match == null ? 0 : LaserProcessingRecipe.DEFAULT_PROCESSING_TIME;
                minimumFlux = 0;
            }
        }
        return remainingTicks > 0;
    }

    void process(ServerLevel level, AmethystCaptureCageBlockEntity cage, ItemContainerContents item, double receivedFlux) {
        long tick = level.getGameTime();
        if (tick == lastTick) {
            return;
        }

        lastTick = tick;
        boolean polishingEnabled = CCBConfig.server().opticalPower.amethystCaptureCage.enableAutomaticPolishingRecipes.get();
        if (!hasRecipe(level, item, polishingEnabled) || receivedFlux < minimumFlux) {
            return;
        }

        if (--remainingTicks > 0) {
            return;
        }

        ItemStack stack = item.copyOne();
        SingleRecipeInput input = new SingleRecipeInput(stack);
        RecipeHolder<? extends Recipe<SingleRecipeInput>> match = LaserProcessingRecipe.find(level, input, polishingEnabled);
        if (match == null) {
            return;
        }

        List<ItemStack> outputs = prepare(level, match.value(), input, stack.getCount());
        ItemContainerContents nextInput = null;
        if (!outputs.isEmpty()) {
            ItemStack first = outputs.getFirst();
            if (first.has(AllDataComponents.SEQUENCED_ASSEMBLY) && outputs.stream().allMatch(stackOutput -> ItemStack.isSameItemSameComponents(first, stackOutput)) && LaserProcessingRecipe.find(level, new SingleRecipeInput(first), polishingEnabled) != null) {
                int count = outputs.stream().mapToInt(ItemStack::getCount).sum();
                nextInput = ItemContainerContents.fromItems(List.of(first.copyWithCount(count)));
                outputs.clear();
            }
        }
        cage.setComponents(DataComponentMap.builder().addAll(cage.components()).set(CCBDataComponents.CAGED_ITEM, nextInput).set(CCBDataComponents.CAGED_OUTPUT, AmethystCaptureOutput.fromStacks(outputs)).build());
        cage.notifyUpdate();
        cage.getBehaviour(CCBAdvancementBehaviour.TYPE).awardPlayer(CCBAdvancements.METEOR_BEAM);
        BlockPos pos = cage.getBlockPos();
        level.sendParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.18, 0.14, 0.18, 0.65);
    }
}
