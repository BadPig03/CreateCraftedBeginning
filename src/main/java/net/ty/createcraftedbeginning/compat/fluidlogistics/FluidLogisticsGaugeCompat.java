package net.ty.createcraftedbeginning.compat.fluidlogistics;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.yision.fluidlogistics.api.factorygauge.FactoryGaugeType;
import com.yision.fluidlogistics.api.factorygauge.FactoryGauges;
import com.yision.fluidlogistics.api.packager.PackageResourceTypes;
import com.yision.fluidlogistics.content.logistics.factoryGauge.FactoryGaugeDropPolicy;
import com.yision.fluidlogistics.content.logistics.factoryGauge.ResourceFactoryGaugeNbt;
import com.yision.fluidlogistics.content.logistics.factoryGauge.ResourceFactoryPanelBehaviour;
import com.yision.fluidlogistics.datacomponent.FluidTankContent;
import com.yision.fluidlogistics.datacomponent.PackageFluidContents;
import com.yision.fluidlogistics.registry.AllDataComponents;
import com.yision.fluidlogistics.registry.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FluidLogisticsGaugeCompat {
    public static final ResourceLocation GAUGE_ID = CCBAPI.asResource("gas_factory_gauge");

    private FluidLogisticsGaugeCompat() {
    }

    public static boolean isFluidGauge(ItemStack stack) {
        return AllItems.FLUID_FACTORY_GAUGE.isIn(stack);
    }

    public static boolean isFluidGauge(FactoryPanelBehaviour panel) {
        return panel instanceof ResourceFactoryPanelBehaviour resource && AllItems.FLUID_GAUGE_TYPE_ID.equals(resource.gaugeTypeId());
    }

    public static FluidStack fluidFilter(ItemStack filter) {
        return PackageResourceTypes.getFluid(filter);
    }

    public static long fluidAmount(ItemStack box, FluidStack sample) {
        PackageFluidContents contents = box.get(AllDataComponents.PACKAGE_FLUID_CONTENT);
        if (contents == null) {
            return 0;
        }

        long amount = 0;
        for (FluidTankContent tank : contents.tanks()) {
            FluidStack fluid = tank.fluid();
            if (!FluidStack.isSameFluidSameComponents(fluid, sample)) {
                continue;
            }

            amount += fluid.getAmount();
        }
        return amount;
    }

    @SuppressWarnings("UnstableApiUsage")
    public static boolean hasSavedGauge(CompoundTag slot) {
        return slot.contains(ResourceFactoryGaugeNbt.TYPE_KEY);
    }

    public static FactoryPanelBehaviour newOrdinaryPanel(FactoryPanelBlockEntity host, PanelSlot slot) {
        return new ResourceFactoryPanelBehaviour(host, slot);
    }

    public static Item createGaugeItem(Properties properties) {
        return FactoryGauges.createItem(GAUGE_ID, properties);
    }

    @SuppressWarnings("UnstableApiUsage")
    public static ItemStack resolveResourceGaugeStack(FactoryPanelBehaviour panel, ItemStack original) {
        if (!(panel instanceof ResourceFactoryPanelBehaviour resource) || !resource.isResourceGauge()) {
            return original;
        }

        return FactoryGaugeDropPolicy.stackFor(resource);
    }

    static void register(ResourceLocation resourceType) {
        FactoryGauges.register(new FactoryGaugeType(GAUGE_ID, resourceType, CCBItems.GAS_FACTORY_GAUGE, (level, stack) -> {
            List<ItemStack> samples = VirtualGasItems.createVirtualItems(stack);
            if (samples.size() != 1) {
                return Optional.empty();
            }

            return Optional.of(samples.getFirst());
        }));
    }
}
