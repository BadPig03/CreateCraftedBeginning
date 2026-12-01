package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeParams;
import net.ty.createcraftedbeginning.recipe.gas.processing.StandardGasProcessingRecipe;
import net.ty.createcraftedbeginning.recipe.pressure.PressureRequirement;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirflowPrecipitationRecipe extends StandardGasProcessingRecipe<SingleRecipeInput> {

    AirflowPrecipitationRecipe(GasProcessingRecipeParams params) {
        super(CCBRecipeTypes.AIRFLOW_PRECIPITATION, params);
    }

    @Override
    public List<String> validate() {
        List<String> errors = super.validate();
        int duration = getProcessingDuration();
        if (duration <= 0) {
            errors.add("Precipitation time must be positive; got " + duration + " ticks.");
        }

        if (gasIngredients.size() != 1) {
            errors.add("Airflow precipitation recipes must have exactly one gas input.");
            return errors;
        }

        GasRecipeRequirement gas = getGasRequirement();
        long gasAmount = gas.amount();
        if (gasAmount <= 0) {
            errors.add("Precipitation gas input must be positive; got " + gasAmount + " GU.");
        }

        PressureRequirement pressure = gas.pressure();
        pressure.minimumPressurePa().ifPresent(value -> errors.add("Airflow precipitation recipes must not specify minimum pressure; got " + value + " Pa."));
        pressure.maximumPressurePa().ifPresent(value -> errors.add("Airflow precipitation recipes must not specify maximum pressure; got " + value + " Pa."));
        for (ProcessingOutput item : results) {
            int count = item.getStack().getCount();
            float chance = item.getChance();
            if (count > 0 && chance > 0 && chance <= 1) {
                continue;
            }

            errors.add("Item output must have positive count and chance in (0, 1]; got count=" + count + ", chance=" + chance + '.');
        }
        for (FluidStack fluid : fluidResults) {
            int amount = fluid.getAmount();
            if (amount > 0) {
                continue;
            }

            errors.add("Fluid output must have positive volume; got " + amount + " mB.");
        }
        return errors;
    }

    @Override
    protected boolean canSpecifyDuration() {
        return true;
    }

    @Override
    protected int getMaxInputCount() {
        return 0;
    }

    @Override
    protected int getMaxOutputCount() {
        return 9;
    }

    @Override
    protected int getMaxFluidOutputCount() {
        return 2;
    }

    @Override
    protected int getMaxGasInputCount() {
        return 1;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return true;
    }

    public GasRecipeRequirement getGasRequirement() {
        if (getGasRequirements().isEmpty()) {
            throw new IllegalStateException("Airflow precipitation recipe has no gas requirement.");
        }

        return getGasRequirements().getFirst();
    }

    public boolean hasPrecipitate() {
        return !results.isEmpty() || !fluidResults.isEmpty();
    }
}
