package net.ty.createcraftedbeginning.compat.fluidlogistics;

import com.yision.fluidlogistics.api.packager.PackageResourceDisplay;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasPackageResourceDisplay implements PackageResourceDisplay {
    @Override
    public String baseUnit() {
        return "GU";
    }

    @Override
    public String format(ItemStack key, int amount, Format format) {
        if (amount == Integer.MAX_VALUE) {
            return '≥' + GasUnitFormat.format(amount);
        }

        return switch (format) {
            case COMPACT -> GasUnitFormat.formatCompact(amount);
            case PRECISE -> GasUnitFormat.formatPrecise(amount);
            case DETAILED -> GasUnitFormat.format(amount);
        };
    }

    @Override
    public int adjust(ItemStack key, Adjustment adjustment) {
        long steps = adjustment.forward() ? adjustment.steps() : -(long) adjustment.steps();
        return Math.clamp(adjustment.currentAmount() + steps, adjustment.minAmount(), adjustment.maxAmount());
    }
}
