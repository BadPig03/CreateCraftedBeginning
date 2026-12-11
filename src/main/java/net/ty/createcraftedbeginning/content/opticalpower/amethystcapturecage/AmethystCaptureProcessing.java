package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;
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
    private @Nullable Batch retry;

    private static boolean ejectSurplus(ServerLevel level, AmethystCaptureCageBlockEntity cage, ItemContainerContents input, List<ItemStack> surplus) {
        BlockPos pos = cage.getBlockPos();
        List<ItemEntity> emitted = new ArrayList<>();
        boolean complete = false;
        try {
            for (ItemStack stack : surplus) {
                ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, stack.copy());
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

    void process(ServerLevel level, AmethystCaptureCageBlockEntity cage, ItemContainerContents item, double receivedFlux) {
        long tick = level.getGameTime();
        if (tick == lastTick) {
            return;
        }

        lastTick = tick;
        Generation generation = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        boolean polishingEnabled = CCBConfig.server().opticalPower.amethystCaptureCage.enableAutomaticPolishingRecipes.get();
        if (currentItem != item || recipeGeneration != generation || fallbackPolishingEnabled != null && fallbackPolishingEnabled != polishingEnabled) {
            currentItem = item;
            recipeGeneration = generation;
            retry = null;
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
        if (receivedFlux < minimumFlux) {
            return;
        }

        Batch batch = retry;
        if (batch == null) {
            if (remainingTicks == 0 || --remainingTicks > 0) {
                return;
            }

            ItemStack stack = item.copyOne();
            SingleRecipeInput input = new SingleRecipeInput(stack);
            RecipeHolder<? extends Recipe<SingleRecipeInput>> match = LaserProcessingRecipe.find(level, input, polishingEnabled);
            if (match == null) {
                return;
            }

            batch = prepare(level, match.value(), input, stack.getCount());
        }
        if (!batch.surplus().isEmpty() && !ejectSurplus(level, cage, item, batch.surplus())) {
            retry = batch;
            return;
        }

        retry = null;
        cage.updateContents(level, CCBDataComponents.CAGED_ITEM, batch.stored(), true);
        BlockPos pos = cage.getBlockPos();
        level.sendParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.18, 0.14, 0.18, 0.65);
    }

    private static Batch prepare(ServerLevel level, Recipe<SingleRecipeInput> matched, SingleRecipeInput input, int count) {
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

        ItemContainerContents stored = null;
        if (!outputs.isEmpty()) {
            stored = ItemContainerContents.fromItems(List.of(outputs.removeFirst()));
        }
        return new Batch(stored, outputs);
    }

    private record Batch(@Nullable ItemContainerContents stored, List<ItemStack> surplus) {}
}
