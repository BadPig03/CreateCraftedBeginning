package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.compat.jei.category.sequencedAssembly.SequencedAssemblySubCategory;
import com.simibubi.create.content.processing.sequenced.IAssemblyRecipe;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.compat.jei.category.GasInjectionSequencedAssemblySubCategory;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlanner;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeParams;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasInjectionRecipe extends GasExchangeRecipe implements IAssemblyRecipe {
    public static final int DEFAULT_WIND_CHARGE_GU = 500;

    public GasInjectionRecipe(GasProcessingRecipeParams params) {
        super(CCBRecipeTypes.GAS_INJECTION, params);
    }

    @Override
    protected int getMaxGasInputCount() {
        return 1;
    }

    @Override
    protected void validateSpecial(List<String> errors) {
        super.validateSpecial(errors);
        if (gasIngredients.size() != 1) {
            errors.add("Gas injection recipes require exactly one gas ingredient.");
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public Component getDescriptionForAssembly() {
        String gasName = gasIngredients.getFirst().getFirstGas().getHoverName().getString();
        return CCBLang.translateDirect("recipe.assembly.gas_injection_injecting_gas", gasName);
    }

    @Override
    public void addRequiredMachines(Set<ItemLike> list) {
        list.add(CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK.get());
    }

    @Override
    public void addAssemblyIngredients(List<Ingredient> list) {
    }

    @Override
    public Supplier<Supplier<SequencedAssemblySubCategory>> getJEISubCategory() {
        return () -> GasInjectionSequencedAssemblySubCategory::new;
    }

    public GasRecipeRequirement getGasRequirement() {
        if (getGasRequirements().isEmpty()) {
            throw new IllegalStateException("Gas injection recipe has no gas requirement.");
        }

        return getGasRequirements().getFirst();
    }

    boolean matchesGas(GasPressureCompartment gasSource) {
        return GasConsumptionPlanner.plan(getGasRequirement(), gasSource).isPresent();
    }
}
