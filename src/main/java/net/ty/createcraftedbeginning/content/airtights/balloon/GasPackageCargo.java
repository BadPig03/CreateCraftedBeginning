package net.ty.createcraftedbeginning.content.airtights.balloon;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.box.PackageItem;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidPackageCargo;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPackageCargo {
    private GasPackageCargo() {
    }

    public static boolean containsGas(ItemStack stack) {
        return amount(stack) > 0;
    }

    public static ItemStack createGasOnlyBalloon(ItemStack carton) {
        BalloonContents cargo = read(carton);
        ItemStack balloon = BalloonFactory.create(cargo, PackageItem.getAddress(carton));
        if (balloon.isEmpty() || !cargo.equals(read(balloon))) {
            return ItemStack.EMPTY;
        }

        balloon.applyComponents(carton.getComponentsPatch());
        balloon.remove(AllDataComponents.PACKAGE_CONTENTS);
        FluidPackageCargo.removeFluid(balloon);
        balloon.remove(AllDataComponents.PACKAGE_ORDER_DATA);
        return balloon;
    }

    public static boolean hasItemCargo(ItemStack box) {
        return !box.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY).equals(ItemContainerContents.EMPTY);
    }

    public static boolean hasOtherCargo(ItemStack box) {
        return hasItemCargo(box) || FluidPackageCargo.hasFluid(box);
    }

    public static ItemStack withRemainingGas(ItemStack box, BalloonContents remainder) {
        if (remainder.isEmpty() && !hasOtherCargo(box)) {
            return ItemStack.EMPTY;
        }

        ItemStack result = box.copyWithCount(1);
        write(result, remainder);
        if (remainder.isEmpty() && !hasItemCargo(result) && FluidPackageCargo.hasFluid(result)) {
            return FluidPackageCargo.fluidOnly(result);
        }

        return result;
    }

    public static BalloonContents read(ItemStack stack) {
        if (!PackageItem.isPackage(stack)) {
            return BalloonContents.EMPTY;
        }

        BalloonContents mixed = stack.get(CCBDataComponents.BALLOON_MIXTURE);
        if (mixed != null) {
            return mixed;
        }

        GasStack single = stack.getOrDefault(CCBDataComponents.BALLOON_GAS, GasStack.EMPTY);
        if (single.isEmpty()) {
            return BalloonContents.EMPTY;
        }

        return new BalloonContents(List.of(single));
    }

    public static void write(ItemStack stack, BalloonContents contents) {
        if (!PackageItem.isPackage(stack)) {
            return;
        }

        if (!contents.isMixed()) {
            setGas(stack, contents.singleGas());
            return;
        }

        stack.remove(CCBDataComponents.BALLOON_GAS);
        stack.set(CCBDataComponents.BALLOON_MIXTURE, contents);
    }

    static void appendTooltip(ItemStack box, List<Component> tooltip) {
        BalloonContents contents = read(box);
        if (contents.isEmpty()) {
            return;
        }

        for (GasStack gas : contents.gases()) {
            tooltip.add(gas.getHoverName().copy().append(" ").append(GasUnitFormat.amount(gas.getAmount()).component()).withStyle(ChatFormatting.GRAY));
        }
    }

    static GasStack getGas(ItemStack stack) {
        if (!PackageItem.isPackage(stack)) {
            return GasStack.EMPTY;
        }

        GasStack gas = stack.getOrDefault(CCBDataComponents.BALLOON_GAS, GasStack.EMPTY);
        if (gas.isEmpty()) {
            return GasStack.EMPTY;
        }

        return gas.copy();
    }

    static void setGas(ItemStack stack, GasStack gas) {
        if (!PackageItem.isPackage(stack)) {
            return;
        }

        stack.remove(CCBDataComponents.BALLOON_MIXTURE);
        if (gas.isEmpty()) {
            stack.remove(CCBDataComponents.BALLOON_GAS);
            return;
        }

        stack.set(CCBDataComponents.BALLOON_GAS, gas.copy());
    }

    static long amount(ItemStack stack) {
        if (!PackageItem.isPackage(stack)) {
            return 0;
        }

        BalloonContents mixed = stack.get(CCBDataComponents.BALLOON_MIXTURE);
        if (mixed != null) {
            return mixed.amount();
        }

        return stack.getOrDefault(CCBDataComponents.BALLOON_GAS, GasStack.EMPTY).getAmount();
    }
}
