package net.ty.createcraftedbeginning.compat.jade;

import com.simibubi.create.content.logistics.box.PackageEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.jade.gas.GasStorageDataProvider;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
enum GasPackageTooltipProvider implements IComponentProvider<EntityAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = CCBAPI.asResource("gas_package_tooltip");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public int getDefaultPriority() {
        return 1001;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        if (!(accessor.getEntity() instanceof PackageEntity packageEntity)) {
            return;
        }

        BalloonContents cargo = GasPackageCargo.read(packageEntity.getBox());
        if (cargo.isEmpty()) {
            return;
        }

        GasStorageDataProvider.appendCargo(tooltip, cargo.gases(), accessor.showDetails());
    }
}
