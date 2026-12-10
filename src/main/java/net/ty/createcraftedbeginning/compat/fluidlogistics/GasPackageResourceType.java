package net.ty.createcraftedbeginning.compat.fluidlogistics;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.yision.fluidlogistics.api.packager.PackageResource;
import com.yision.fluidlogistics.api.packager.PackageResourceDisplay;
import com.yision.fluidlogistics.api.packager.PackageResourceType;
import com.yision.fluidlogistics.api.packager.PackageResources;
import com.yision.fluidlogistics.api.packager.PackageUnpackContext;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonItem;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonPackingLimits;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonStyles;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBItems;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPackageResourceType implements PackageResourceType {
    private static final ResourceLocation ID = CCBAPI.asResource("gas");
    private static final GasPackageResourceDisplay DISPLAY = new GasPackageResourceDisplay();

    private GasPackageResourceType() {
    }

    public static void register() {
        PackageResources.register(new GasPackageResourceType());
        FluidLogisticsGaugeCompat.register(ID);
    }

    public static boolean isResourceApiReady() {
        return PackageResources.isBootstrapped();
    }

    private static PackageResource describe(GasStack gas) {
        return new PackageResource(ID, VirtualGasItems.createVirtualItem(gas), (int) Math.min(gas.getAmount(), Integer.MAX_VALUE));
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public List<Item> keyItems() {
        return List.of(CCBItems.GAS_VIRTUAL_ITEM.get());
    }

    @Override
    public boolean isValidCarrier(ItemStack stack) {
        return VirtualGasItems.isVirtualItem(stack);
    }

    @Override
    public boolean isPhysicalCarrier(ItemStack stack) {
        return false;
    }

    @Override
    public ItemStack normalizeKey(ItemStack stack) {
        return VirtualGasItems.createVirtualItem(VirtualGasItems.readGasSample(stack));
    }

    @Override
    public boolean matches(ItemStack first, ItemStack second) {
        return GasStack.isSameGasSameComponents(VirtualGasItems.readGasSample(first), VirtualGasItems.readGasSample(second));
    }

    @Override
    public int identityHash(ItemStack key) {
        return VirtualGasItems.readGasSample(key).hashCode();
    }

    @Override
    public int amountOf(ItemStack stack) {
        return stack.getCount();
    }

    @Override
    public List<PackageResource> readPackageResources(ItemStack box) {
        return GasPackageCargo.read(box).gases().stream().map(GasPackageResourceType::describe).toList();
    }

    @Override
    public Optional<PackageResource> readCanonicalPackage(ItemStack box) {
        if (!BalloonItem.isBalloon(box) || GasPackageCargo.hasOtherCargo(box)) {
            return Optional.empty();
        }

        GasStack gas = GasPackageCargo.read(box).singleGas();
        if (gas.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(describe(gas));
    }

    @Override
    public Set<DataComponentType<?>> packageComponents() {
        return Set.of(CCBDataComponents.BALLOON_GAS, CCBDataComponents.BALLOON_MIXTURE);
    }

    @Override
    public void validatePackage(ItemStack box) {
        for (GasStack gas : GasPackageCargo.read(box).gases()) {
            if (gas.getAmount() > Integer.MAX_VALUE) {
                throw new ArithmeticException("Gas package amount must not exceed " + Integer.MAX_VALUE + " GU for resource API transfers; got " + gas.getAmount() + " GU.");
            }
        }
    }

    @Override
    public void setPackageResources(ItemStack box, List<PackageResource> resources) {
        if (!PackageItem.isPackage(box)) {
            throw new IllegalArgumentException("Expected a package for gas cargo; got " + box + '.');
        }

        validatePackage(box);
        List<GasStack> gases = resources.stream().map(resource -> {
            ItemStack key = resource.key();
            if (!ID.equals(resource.typeId()) || !isValidCarrier(key)) {
                throw new IllegalArgumentException("Expected a gas resource and key; got " + resource + '.');
            }

            return VirtualGasItems.readGasSample(key).copyWithAmount(resource.amount());
        }).toList();
        GasPackageCargo.write(box, new BalloonContents(gases));
    }

    @Override
    public int maxPerPackage(ItemStack key) {
        return (int) Math.min(BigItemStack.INF, BalloonPackingLimits.getBaseAmount());
    }

    @Override
    public ItemStack createPackage(ItemStack key, int amount) {
        ItemStack balloon = BalloonStyles.createDefaultBalloon();
        BalloonItem.setGas(balloon, VirtualGasItems.readGasSample(key).copyWithAmount(amount));
        return balloon;
    }

    @Override
    public ItemStack withPackageAmount(ItemStack box, ItemStack key, int amount) {
        validatePackage(box);
        GasStack sample = VirtualGasItems.readGasSample(key);
        List<GasStack> gases = GasPackageCargo.read(box).gases();
        GasStack matching = gases.stream().filter(gas -> GasStack.isSameGasSameComponents(gas, sample)).findFirst().orElseThrow(() -> new IllegalArgumentException("Package has no matching gas for " + key + '.'));
        matching.setAmount(amount);
        GasPackageCargo.write(box, new BalloonContents(gases));
        return box;
    }

    @Override
    public int unpackAmount(PackageUnpackContext context, PackageResource resource, boolean simulate) {
        return 0;
    }

    @Override
    public PackageResourceDisplay display() {
        return DISPLAY;
    }
}
