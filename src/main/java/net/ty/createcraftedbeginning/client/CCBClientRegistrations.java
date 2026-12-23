package net.ty.createcraftedbeginning.client;

import com.google.common.collect.ImmutableSet;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import com.simibubi.create.foundation.block.render.CustomBlockModels;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.client.render.DualHalfShaftVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightboots.AirtightBootsScreen;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.AirtightChestplateScreen;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtighthelmet.AirtightHelmetScreen;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightleggings.AirtightLeggingsScreen;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightcannon.windcharge.AirtightCannonWindChargeProjectileEntityRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightengine.AirtightEngineRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightengine.AirtightEngineVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressClientExtensions;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralClientExtensions;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralShaftRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralShaftVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressVisual;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillScreen;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightMeterRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightMeterVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeAttachmentModel;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.ShaftDrivenAirtightPumpRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleClientExtensions;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralClientExtensions;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralCogRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralCogVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankRenderer;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankVisual;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveRenderer;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentRenderer;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentVisual;
import net.ty.createcraftedbeginning.content.airtights.gascanisterpack.GasCanisterPackScreen;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberRenderer;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberVisual;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeSetGasScreen;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilterScreen;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerRenderer;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerVisual;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerRenderer;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerVisual;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerRenderer;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerVisual;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceRenderer;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceVisual;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeRenderer;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineRenderer;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineVisual;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineClientExtensions;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineRenderer;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralClientExtensions;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineVisual;
import net.ty.createcraftedbeginning.content.airtights.weatherflares.projectile.WeatherFlareProjectileRenderer;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsRenderer;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsVisual;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberRenderer;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberVisual;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerRenderer;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerVisual;
import net.ty.createcraftedbeginning.content.end.endwarpgate.EndWarpGateRenderer;
import net.ty.createcraftedbeginning.content.fluids.CCBFluidClientExtensions;
import net.ty.createcraftedbeginning.content.fluids.TintedFluidType;
import net.ty.createcraftedbeginning.content.magmacubeburner.animation.MagmaCubeBurnerRenderer;
import net.ty.createcraftedbeginning.content.magmacubeburner.animation.MagmaCubeBurnerVisual;
import net.ty.createcraftedbeginning.content.opticalpower.amethystantenna.AmethystAntennaRenderer;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageBlockEntityRenderer;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelClientExtensions;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelModel;
import net.ty.createcraftedbeginning.content.opticalpower.amethystmirror.AmethystMirrorRenderer;
import net.ty.createcraftedbeginning.content.opticalpower.amethystmirror.AmethystMirrorVisual;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerRenderer;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerVisual;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerScreen;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterClientExtensions;
import net.ty.createcraftedbeginning.content.opticalpower.opticalfiber.OpticalFiberModel;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberClientExtensions;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberRenderer;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberVisual;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBEntityTypes;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBClientRegistrations {
    private static final Set<ResourceLocation> PIPE_ATTACHMENT_MODELS = ImmutableSet.of(
            CCBAPI.asResource("airtight_pipe"),
            CCBAPI.asResource("airtight_check_valve"),
            CCBAPI.asResource("smart_airtight_pipe"),
            CCBAPI.asResource("airtight_pump"),
            CCBAPI.asResource("shaft_driven_airtight_pump"),
            CCBAPI.asResource("airtight_regulator_pump"),
            CCBAPI.asResource("airtight_pressure_reducing_valve"),
            CCBAPI.asResource("airtight_valve"));

    private CCBClientRegistrations() {
    }

    public static void initialize() {
        CCBPartialModels.register();

        CustomBlockModels models = CreateClient.MODEL_SWAPPER.getCustomBlockModels();
        for (ResourceLocation id : PIPE_ATTACHMENT_MODELS) {
            models.register(id, AirtightPipeAttachmentModel::withAO);
        }

        models.register(CCBAPI.asResource("amethyst_collector_panel"), AmethystCollectorPanelModel::new);
        models.register(CCBAPI.asResource("optical_fiber"), OpticalFiberModel::new);
    }

    public static boolean hasPipeAttachmentModel(BlockState state) {
        return PIPE_ATTACHMENT_MODELS.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        TintedFluidType brimstone = (TintedFluidType) CCBFluids.BRIMSTONE.get().getFluidType();
        event.registerFluidType(CCBFluidClientExtensions.tinted(brimstone), brimstone);

        event.registerBlock(new TeslaTurbineClientExtensions(), CCBBlocks.TESLA_TURBINE_BLOCK.get());
        event.registerBlock(new TeslaTurbineStructuralClientExtensions(), CCBBlocks.TESLA_TURBINE_STRUCTURAL_BLOCK.get());
        event.registerBlock(new AirtightReactorKettleClientExtensions(), CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK.get());
        event.registerBlock(new AirtightReactorKettleStructuralClientExtensions(), CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_BLOCK.get(), CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_COG_BLOCK.get());
        event.registerBlock(new AirtightForgingPressClientExtensions(), CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK.get());
        event.registerBlock(new AirtightForgingPressStructuralClientExtensions(), CCBBlocks.AIRTIGHT_FORGING_PRESS_STRUCTURAL_BLOCK.get(), CCBBlocks.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT_BLOCK.get());
        event.registerBlock(new AmethystCollectorPanelClientExtensions(), CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK.get());
        event.registerBlock(new LaserEmitterClientExtensions(), CCBBlocks.LASER_EMITTER_BLOCK);
        event.registerBlock(new PhotothermalChamberClientExtensions(), CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK);
    }

    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(CCBMenuTypes.CHUNK_STABILIZER_MENU.get(), ChunkStabilizerScreen::new);
        event.register(CCBMenuTypes.AIRTIGHT_HELMET_MENU.get(), AirtightHelmetScreen::new);
        event.register(CCBMenuTypes.AIRTIGHT_CHESTPLATE_MENU.get(), AirtightChestplateScreen::new);
        event.register(CCBMenuTypes.AIRTIGHT_LEGGINGS_MENU.get(), AirtightLeggingsScreen::new);
        event.register(CCBMenuTypes.AIRTIGHT_BOOTS_MENU.get(), AirtightBootsScreen::new);
        event.register(CCBMenuTypes.AIRTIGHT_HANDHELD_DRILL_MENU.get(), AirtightHandheldDrillScreen::new);
        event.register(CCBMenuTypes.GAS_CANISTER_PACK_MENU.get(), GasCanisterPackScreen::new);
        event.register(CCBMenuTypes.GAS_FILTER_MENU.get(), GasFilterScreen::new);
        event.register(CCBMenuTypes.GAS_FACTORY_GAUGE_SET_GAS_MENU.get(), GasFactoryGaugeSetGasScreen::new);
    }

    public static void registerRenderers(RegisterRenderers event) {
        event.registerBlockEntityRenderer(CCBBlockEntities.BELLOWS.get(), BellowsRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.SMART_AIRTIGHT_PIPE.get(), SmartAirtightPipeRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_FLOWMETER.get(), AirtightMeterRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_MANOMETER.get(), AirtightMeterRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_TANK.get(), AirtightTankRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.HORIZONTAL_AIRTIGHT_TANK.get(), AirtightTankRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_PUMP.get(), AirtightPumpRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.SHAFT_DRIVEN_AIRTIGHT_PUMP.get(), ShaftDrivenAirtightPumpRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_REGULATOR_PUMP.get(), AirtightRegulatorPumpRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_VALVE.get(), AirtightValveRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_BASIN.get(), AirtightBasinRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.GAS_EXCHANGE_CHAMBER.get(), GasExchangeChamberRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.PORTABLE_GAS_INTERFACE.get(), PortableGasInterfaceRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.MAGMA_CUBE_BURNER.get(), MagmaCubeBurnerRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.BREEZE_COOLER.get(), BreezeCoolerRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.BREEZE_CHAMBER.get(), BreezeChamberRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_ENGINE.get(), AirtightEngineRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.TANK_STEAM_ENGINE.get(), TankSteamEngineRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.STEAM_DRIVE_SHAFT.get(), KineticBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.TESLA_TURBINE.get(), TeslaTurbineRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_REACTOR_KETTLE.get(), AirtightReactorKettleRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_COG.get(), AirtightReactorKettleStructuralCogRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_FORGING_PRESS.get(), AirtightForgingPressRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_FORGING_PRESS_STRUCTURAL.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT.get(), AirtightForgingPressStructuralShaftRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.GAS_PACKAGER.get(), GasPackagerRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.GAS_UNPACKAGER.get(), GasUnpackagerRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.GAS_REPACKAGER.get(), GasRepackagerRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AMETHYST_MIRROR.get(), AmethystMirrorRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.CHUNK_STABILIZER.get(), ChunkStabilizerRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AMETHYST_ANTENNA.get(), AmethystAntennaRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AMETHYST_CAPTURE_CAGE.get(), AmethystCaptureCageBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.PHOTOTHERMAL_CHAMBER.get(), PhotothermalChamberRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.ANDESITE_CRATE.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.BRASS_CRATE.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.STURDY_CRATE.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.CARDBOARD_CRATE.get(), SmartBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.AIR_VENT.get(), AirVentRenderer::new);
        event.registerBlockEntityRenderer(CCBBlockEntities.END_WARP_GATE.get(), EndWarpGateRenderer::new);

        event.registerEntityRenderer(CCBEntityTypes.AIRTIGHT_CANNON_WIND_CHARGE_PROJECTILE.get(), AirtightCannonWindChargeProjectileEntityRenderer::new);
        event.registerEntityRenderer(CCBEntityTypes.WEATHER_FLARE_PROJECTILE.get(), WeatherFlareProjectileRenderer::new);
    }

    public static void registerVisualizers(FMLClientSetupEvent ignoredEvent) {
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.BELLOWS.get()).factory(BellowsVisual::new).skipVanillaRender(bellows -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_FLOWMETER.get()).factory(AirtightMeterVisual::new).skipVanillaRender(entity -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_MANOMETER.get()).factory(AirtightMeterVisual::new).skipVanillaRender(entity -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_TANK.get()).factory(AirtightTankVisual::new).skipVanillaRender(entity -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.HORIZONTAL_AIRTIGHT_TANK.get()).factory(AirtightTankVisual::new).skipVanillaRender(entity -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.TANK_STEAM_ENGINE.get()).factory(TankSteamEngineVisual::new).skipVanillaRender(entity -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.PHOTOTHERMAL_CHAMBER.get()).factory(PhotothermalChamberVisual::new).skipVanillaRender(entity -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AMETHYST_MIRROR.get()).factory(AmethystMirrorVisual::new).skipVanillaRender(mirror -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.CHUNK_STABILIZER.get()).factory(ChunkStabilizerVisual::new).skipVanillaRender(loader -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIR_VENT.get()).factory(AirVentVisual::new).skipVanillaRender(vent -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_ENGINE.get()).factory(AirtightEngineVisual::new).skipVanillaRender(engine -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_FORGING_PRESS.get()).factory(AirtightForgingPressVisual::new).neverSkipVanillaRender().apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT.get()).factory(AirtightForgingPressStructuralShaftVisual::new).skipVanillaRender(shaft -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_PUMP.get()).factory(SingleAxisRotatingVisual.ofZ(CCBPartialModels.AIRTIGHT_PUMP_COGS)).skipVanillaRender(pump -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.SHAFT_DRIVEN_AIRTIGHT_PUMP.get()).factory(DualHalfShaftVisual::new).skipVanillaRender(pump -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_REGULATOR_PUMP.get()).factory(DualHalfShaftVisual::new).skipVanillaRender(pump -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_VALVE.get()).factory(DualHalfShaftVisual::new).skipVanillaRender(valve -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_REACTOR_KETTLE.get()).factory(AirtightReactorKettleVisual::new).neverSkipVanillaRender().apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_COG.get()).factory(AirtightReactorKettleStructuralCogVisual::new).skipVanillaRender(cog -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.BREEZE_CHAMBER.get()).factory(BreezeChamberVisual::new).skipVanillaRender(chamber -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.MAGMA_CUBE_BURNER.get()).factory(MagmaCubeBurnerVisual::new).skipVanillaRender(burner -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.BREEZE_COOLER.get()).factory(BreezeCoolerVisual::new).skipVanillaRender(cooler -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.GAS_EXCHANGE_CHAMBER.get()).factory(GasExchangeChamberVisual::new).neverSkipVanillaRender().apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.GAS_PACKAGER.get()).factory(GasPackagerVisual::new).neverSkipVanillaRender().apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.GAS_UNPACKAGER.get()).factory(GasUnpackagerVisual::new).neverSkipVanillaRender().apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.GAS_REPACKAGER.get()).factory(GasRepackagerVisual::new).neverSkipVanillaRender().apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.PORTABLE_GAS_INTERFACE.get()).factory(PortableGasInterfaceVisual::new).skipVanillaRender(gasInterface -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.STEAM_DRIVE_SHAFT.get()).factory(SingleAxisRotatingVisual.of(AllPartialModels.POWERED_SHAFT)).skipVanillaRender(shaft -> true).apply();
        SimpleBlockEntityVisualizer.builder(CCBBlockEntities.TESLA_TURBINE.get()).factory(TeslaTurbineVisual::new).skipVanillaRender(turbine -> true).apply();
    }
}
