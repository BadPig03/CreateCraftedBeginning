package net.ty.createcraftedbeginning.compat.fluidlogistics;

import com.yision.fluidlogistics.content.logistics.fluidPackage.FluidPackageItem;
import com.yision.fluidlogistics.datacomponent.FluidTankContent;
import com.yision.fluidlogistics.datacomponent.PackageFluidContents;
import com.yision.fluidlogistics.registry.AllDataComponents;
import com.yision.fluidlogistics.registry.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.ty.createcraftedbeginning.compat.CCBCompatMods;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FluidPackageCargo {
    private static final @Nullable DataComponentType<?> CONTENTS = BuiltInRegistries.DATA_COMPONENT_TYPE.get(CCBCompatMods.CREATE_FLUID_LOGISTICS.asResource("package_fluid_content"));

    private FluidPackageCargo() {
    }

    public static boolean isFluidComponent(DataComponentType<?> type) {
        return type == CONTENTS;
    }

    public static boolean hasFluid(ItemStack box) {
        return CONTENTS != null && box.has(CONTENTS) && Native.hasFluid(box);
    }

    public static void removeFluid(ItemStack box) {
        if (CONTENTS == null) {
            return;
        }

        box.remove(CONTENTS);
    }

    public static ItemStack fluidOnly(ItemStack box) {
        return Native.fluidOnly(box);
    }

    public static boolean transfer(ItemStack box, IFluidHandler target, FluidAction action) {
        if (CONTENTS == null || !box.has(CONTENTS)) {
            return false;
        }

        return Native.transfer(box, target, action);
    }

    private static final class Native {
        private Native() {
        }

        private static boolean hasFluid(ItemStack box) {
            PackageFluidContents contents = box.get(AllDataComponents.PACKAGE_FLUID_CONTENT);
            return contents != null && !contents.isEmpty();
        }

        private static ItemStack fluidOnly(ItemStack box) {
            if (box.getItem() instanceof FluidPackageItem) {
                return box;
            }

            ItemStack fluidPackage = AllItems.createFluidPackage();
            fluidPackage.applyComponents(box.getComponentsPatch());
            return fluidPackage;
        }

        private static boolean transfer(ItemStack box, IFluidHandler target, FluidAction action) {
            PackageFluidContents contents = box.get(AllDataComponents.PACKAGE_FLUID_CONTENT);
            if (contents == null || contents.isEmpty()) {
                return false;
            }

            List<FluidTankContent> remaining = new ArrayList<>();
            boolean moved = false;
            for (FluidTankContent tank : contents.tanks()) {
                FluidStack fluid = tank.fluid();
                int amount = fluid.getAmount();
                int accepted = target.fill(fluid.copy(), action);
                if (accepted > 0) {
                    if (action.simulate()) {
                        return true;
                    }

                    moved = true;
                }
                if (accepted >= amount) {
                    continue;
                }

                remaining.add(new FluidTankContent(fluid.copyWithAmount(amount - accepted)));
            }
            if (!moved) {
                return false;
            }

            if (remaining.isEmpty()) {
                box.remove(AllDataComponents.PACKAGE_FLUID_CONTENT);
            }
            else {
                box.set(AllDataComponents.PACKAGE_FLUID_CONTENT, new PackageFluidContents(remaining));
            }
            return true;
        }
    }
}
