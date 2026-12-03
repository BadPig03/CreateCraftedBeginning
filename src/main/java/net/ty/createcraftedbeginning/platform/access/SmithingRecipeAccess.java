package net.ty.createcraftedbeginning.platform.access;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.Ingredient;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface SmithingRecipeAccess {
    @SuppressWarnings("EmptyMethod")
    Ingredient ccb$getTemplate();

    @SuppressWarnings("EmptyMethod")
    Ingredient ccb$getBase();

    @SuppressWarnings("EmptyMethod")
    Ingredient ccb$getAddition();
}
