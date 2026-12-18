package net.ty.createcraftedbeginning.compat.jade;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.logistics.box.PackageEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.jade.MagmaCubeBurnerProvider.FuelTank;
import net.ty.createcraftedbeginning.compat.jade.ProcessingStorage.Fluids;
import net.ty.createcraftedbeginning.compat.jade.ProcessingStorage.Items;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleBlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlock;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlockEntity;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlock;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@WailaPlugin
public class JadePlugin implements IWailaPlugin {
    public static final ResourceLocation GAS_STORAGE_BLOCK_TOOLTIP = CCBAPI.asResource("gas_storage_block_tooltip");
    public static final ResourceLocation GAS_STORAGE_CONTRAPTION_TOOLTIP = CCBAPI.asResource("gas_storage_contraption_tooltip");
    public static final ResourceLocation GAS_STORAGE_BAR_MODE = CCBAPI.asResource("gas_storage_bar_mode");
    public static final ResourceLocation GAS_PIPE_TELEMETRY_TOOLTIP = CCBAPI.asResource("gas_pipe_telemetry_tooltip");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerItemStorage(Items.INSTANCE, AirtightForgingPressBlockEntity.class);
        registration.registerFluidStorage(Fluids.INSTANCE, AirtightForgingPressBlockEntity.class);
        registration.registerFluidStorage(Fluids.INSTANCE, AirtightBasinBlockEntity.class);
        registration.registerFluidStorage(Fluids.INSTANCE, AirtightReactorKettleBlockEntity.class);
        registration.registerFluidStorage(Fluids.INSTANCE, AirtightFractionationTowerBlockEntity.class);
        registration.registerFluidStorage(FuelTank.INSTANCE, MagmaCubeBurnerBlockEntity.class);
        registration.registerEntityDataProvider(GasStorageContraptionTooltipProvider.INSTANCE, AbstractContraptionEntity.class);
        registration.registerBlockDataProvider(GasStorageTooltipProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(GasPipeTelemetryTooltipProvider.INSTANCE, BlockEntity.class);

        registration.registerBlockDataProvider(BreezeChamberProvider.INSTANCE, BreezeChamberBlockEntity.class);
        registration.registerBlockDataProvider(BreezeCoolerProvider.INSTANCE, BreezeCoolerBlockEntity.class);
        registration.registerBlockDataProvider(MagmaCubeBurnerProvider.INSTANCE, MagmaCubeBurnerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addConfig(GAS_STORAGE_BAR_MODE, GasStorageBarMode.ALWAYS_FULL);
        registration.addRayTraceCallback((hit, accessor, original) -> ProcessingStorage.resolve(registration, accessor));
        registration.registerItemStorageClient(Items.INSTANCE);
        registration.registerFluidStorageClient(Fluids.INSTANCE);
        registration.addTooltipCollectedCallback(JadeGoggleTooltip::onTooltipCollected);

        registration.registerEntityComponent(GasPackageTooltipProvider.INSTANCE, PackageEntity.class);
        registration.registerEntityComponent(GasStorageContraptionTooltipProvider.INSTANCE, AbstractContraptionEntity.class);
        registration.registerBlockComponent(GasStorageTooltipProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(GasPipeTelemetryTooltipProvider.INSTANCE, Block.class);

        registration.registerBlockComponent(BreezeChamberProvider.INSTANCE, BreezeChamberBlock.class);
        registration.registerBlockComponent(MagmaCubeBurnerProvider.INSTANCE, MagmaCubeBurnerBlock.class);
        registration.registerBlockComponent(BreezeCoolerProvider.INSTANCE, BreezeCoolerBlock.class);
    }

    public enum GasStorageBarMode {
        ALWAYS_FULL,
        PROPORTIONAL
    }
}
