package net.ty.createcraftedbeginning.content.airtights.gaspackager;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.CraftableBigItemStack;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasCraftableBigItemStack extends CraftableBigItemStack {
    private final int outputPerCraft;
    private final List<BigItemStack> requirements;
    private int undisplayedSets;

    public GasCraftableBigItemStack(ItemStack displayStack, Recipe<?> recipe, int outputPerCraft, List<BigItemStack> requirements) {
        super(displayStack.copyWithCount(1), recipe);
        count = 0;
        this.outputPerCraft = Math.max(1, outputPerCraft);
        this.requirements = requirements.stream().map(requirement -> new BigItemStack(requirement.stack.copyWithCount(1), requirement.count)).toList();
    }

    @Override
    public List<Ingredient> getIngredients() {
        return requirements.stream().map(requirement -> Ingredient.of(requirement.stack.copyWithCount(Math.max(1, requirement.count)))).toList();
    }

    @Override
    public int getOutputCount(Level level) {
        return outputPerCraft;
    }

    public int getOutputPerCraft() {
        return outputPerCraft;
    }

    public int getOrderedSets() {
        int visibleSets = count / outputPerCraft;
        if (count == BigItemStack.INF) {
            return visibleSets + undisplayedSets;
        }

        return visibleSets;
    }

    public void setOrderedSets(int sets) {
        int orderedSets = Math.max(0, sets);
        count = (int) Math.min((long) orderedSets * outputPerCraft, BigItemStack.INF);
        undisplayedSets = orderedSets - count / outputPerCraft;
    }

    public List<BigItemStack> getRequirements() {
        return requirements.stream().map(requirement -> new BigItemStack(requirement.stack.copy(), requirement.count)).toList();
    }

    boolean matches(Recipe<?> recipe, ItemStack displayStack) {
        return this.recipe == recipe && ItemStack.isSameItemSameComponents(stack, displayStack);
    }
}
