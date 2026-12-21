package net.ty.createcraftedbeginning.registry;

import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightengine.AirtightEngineBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralShaftBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtighthatch.AirtightHatchBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightFlowmeterBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightManometerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralCogBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.HorizontalAirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.creativeairtighttank.CreativeAirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.creativegascanister.CreativeGasCanisterBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasrepackager.GasRepackagerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.steampiston.SteamDriveShaftBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineNozzleBlockEntity;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsBlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlockEntity;
import net.ty.createcraftedbeginning.content.crates.andesitecrate.AndesiteCrateBlockEntity;
import net.ty.createcraftedbeginning.content.crates.brasscrate.BrassCrateBlockEntity;
import net.ty.createcraftedbeginning.content.crates.cardboardcrate.CardboardCrateBlockEntity;
import net.ty.createcraftedbeginning.content.crates.sturdycrate.SturdyCrateBlockEntity;
import net.ty.createcraftedbeginning.content.end.endwarpgate.EndWarpGateBlockEntity;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystantenna.AmethystAntennaBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystlens.AmethystLensBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystmirror.AmethystMirrorBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.amethystsoundsuppressor.AmethystSoundSuppressorBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberBlockEntity;
import net.ty.createcraftedbeginning.registry.registrate.CCBRegistrateProvider;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBBlockEntities {
    private static final CreateRegistrate CCB_REGISTRATE = CCBRegistrateProvider.get();

    public static final BlockEntityEntry<BellowsBlockEntity> BELLOWS = CCB_REGISTRATE.blockEntity("bellows", BellowsBlockEntity::new).validBlock(CCBBlocks.BELLOWS_BLOCK).register();

    public static final BlockEntityEntry<AirtightPipeBlockEntity> AIRTIGHT_PIPE = CCB_REGISTRATE.blockEntity("airtight_pipe", AirtightPipeBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_PIPE_BLOCK).register();
    public static final BlockEntityEntry<AirtightFlowmeterBlockEntity> AIRTIGHT_FLOWMETER = CCB_REGISTRATE.blockEntity("airtight_flowmeter", AirtightFlowmeterBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_FLOWMETER_BLOCK).register();
    public static final BlockEntityEntry<AirtightManometerBlockEntity> AIRTIGHT_MANOMETER = CCB_REGISTRATE.blockEntity("airtight_manometer", AirtightManometerBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_MANOMETER_BLOCK).register();
    public static final BlockEntityEntry<AirtightCheckValveBlockEntity> AIRTIGHT_CHECK_VALVE = CCB_REGISTRATE.blockEntity("airtight_check_valve", AirtightCheckValveBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_CHECK_VALVE_BLOCK).register();
    public static final BlockEntityEntry<SmartAirtightPipeBlockEntity> SMART_AIRTIGHT_PIPE = CCB_REGISTRATE.blockEntity("smart_airtight_pipe", SmartAirtightPipeBlockEntity::new).validBlock(CCBBlocks.SMART_AIRTIGHT_PIPE_BLOCK).register();
    public static final BlockEntityEntry<AirtightPumpBlockEntity> AIRTIGHT_PUMP = CCB_REGISTRATE.blockEntity("airtight_pump", AirtightPumpBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_PUMP_BLOCK).register();
    public static final BlockEntityEntry<AirtightPumpBlockEntity> SHAFT_DRIVEN_AIRTIGHT_PUMP = CCB_REGISTRATE.blockEntity("shaft_driven_airtight_pump", AirtightPumpBlockEntity::new).validBlock(CCBBlocks.SHAFT_DRIVEN_AIRTIGHT_PUMP_BLOCK).register();
    public static final BlockEntityEntry<AirtightRegulatorPumpBlockEntity> AIRTIGHT_REGULATOR_PUMP = CCB_REGISTRATE.blockEntity("airtight_regulator_pump", AirtightRegulatorPumpBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_REGULATOR_PUMP_BLOCK).register();
    public static final BlockEntityEntry<AirtightPressureReducingValveBlockEntity> AIRTIGHT_PRESSURE_REDUCING_VALVE = CCB_REGISTRATE.blockEntity("airtight_pressure_reducing_valve", AirtightPressureReducingValveBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_PRESSURE_REDUCING_VALVE_BLOCK).register();
    public static final BlockEntityEntry<AirtightValveBlockEntity> AIRTIGHT_VALVE = CCB_REGISTRATE.blockEntity("airtight_valve", AirtightValveBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_VALVE_BLOCK).register();

    public static final BlockEntityEntry<AirtightTankBlockEntity> AIRTIGHT_TANK = CCB_REGISTRATE.blockEntity("airtight_tank", AirtightTankBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_TANK_BLOCK).register();
    public static final BlockEntityEntry<AirtightFractionationTowerBlockEntity> AIRTIGHT_FRACTIONATION_TOWER = CCB_REGISTRATE.blockEntity("airtight_fractionation_tower", AirtightFractionationTowerBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_FRACTIONATION_TOWER_BLOCK).register();
    public static final BlockEntityEntry<HorizontalAirtightTankBlockEntity> HORIZONTAL_AIRTIGHT_TANK = CCB_REGISTRATE.blockEntity("horizontal_airtight_tank", HorizontalAirtightTankBlockEntity::new).validBlock(CCBBlocks.HORIZONTAL_AIRTIGHT_TANK_BLOCK).register();
    public static final BlockEntityEntry<CreativeAirtightTankBlockEntity> CREATIVE_AIRTIGHT_TANK = CCB_REGISTRATE.blockEntity("creative_airtight_tank", CreativeAirtightTankBlockEntity::new).validBlock(CCBBlocks.CREATIVE_AIRTIGHT_TANK_BLOCK).register();

    public static final BlockEntityEntry<AirtightHatchBlockEntity> AIRTIGHT_HATCH = CCB_REGISTRATE.blockEntity("airtight_hatch", AirtightHatchBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_HATCH_BLOCK).register();
    public static final BlockEntityEntry<AirtightBasinBlockEntity> AIRTIGHT_BASIN = CCB_REGISTRATE.blockEntity("airtight_basin", AirtightBasinBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_BASIN_BLOCK).register();
    public static final BlockEntityEntry<GasExchangeChamberBlockEntity> GAS_EXCHANGE_CHAMBER = CCB_REGISTRATE.blockEntity("gas_exchange_chamber", GasExchangeChamberBlockEntity::new).validBlock(CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK).register();
    public static final BlockEntityEntry<PortableGasInterfaceBlockEntity> PORTABLE_GAS_INTERFACE = CCB_REGISTRATE.blockEntity("portable_gas_interface", PortableGasInterfaceBlockEntity::new).validBlock(CCBBlocks.PORTABLE_GAS_INTERFACE_BLOCK).register();

    public static final BlockEntityEntry<BreezeCoolerBlockEntity> BREEZE_COOLER = CCB_REGISTRATE.blockEntity("breeze_cooler", BreezeCoolerBlockEntity::new).validBlock(CCBBlocks.BREEZE_COOLER_BLOCK).register();
    public static final BlockEntityEntry<BreezeChamberBlockEntity> BREEZE_CHAMBER = CCB_REGISTRATE.blockEntity("breeze_chamber", BreezeChamberBlockEntity::new).validBlock(CCBBlocks.BREEZE_CHAMBER_BLOCK).register();
    public static final BlockEntityEntry<MagmaCubeBurnerBlockEntity> MAGMA_CUBE_BURNER = CCB_REGISTRATE.blockEntity("magma_cube_burner", MagmaCubeBurnerBlockEntity::new).validBlock(CCBBlocks.MAGMA_CUBE_BURNER).register();

    public static final BlockEntityEntry<AirtightEngineBlockEntity> AIRTIGHT_ENGINE = CCB_REGISTRATE.blockEntity("airtight_engine", AirtightEngineBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_ENGINE_BLOCK).register();
    public static final BlockEntityEntry<TankSteamEngineBlockEntity> TANK_STEAM_ENGINE = CCB_REGISTRATE.blockEntity("tank_steam_engine", TankSteamEngineBlockEntity::new).validBlock(CCBBlocks.TANK_STEAM_ENGINE).register();
    public static final BlockEntityEntry<SteamDriveShaftBlockEntity> STEAM_DRIVE_SHAFT = CCB_REGISTRATE.blockEntity("steam_drive_shaft", SteamDriveShaftBlockEntity::new).validBlock(CCBBlocks.STEAM_DRIVE_SHAFT).register();
    public static final BlockEntityEntry<BoilerSteamOutletBlockEntity> BOILER_STEAM_OUTLET = CCB_REGISTRATE.blockEntity("boiler_steam_outlet", BoilerSteamOutletBlockEntity::new).validBlock(CCBBlocks.BOILER_STEAM_OUTLET_BLOCK).register();

    public static final BlockEntityEntry<TeslaTurbineBlockEntity> TESLA_TURBINE = CCB_REGISTRATE.blockEntity("tesla_turbine", TeslaTurbineBlockEntity::new).validBlock(CCBBlocks.TESLA_TURBINE_BLOCK).register();
    public static final BlockEntityEntry<TeslaTurbineNozzleBlockEntity> TESLA_TURBINE_NOZZLE = CCB_REGISTRATE.blockEntity("tesla_turbine_nozzle", TeslaTurbineNozzleBlockEntity::new).validBlock(CCBBlocks.TESLA_TURBINE_NOZZLE_BLOCK).register();

    public static final BlockEntityEntry<AirtightReactorKettleBlockEntity> AIRTIGHT_REACTOR_KETTLE = CCB_REGISTRATE.blockEntity("airtight_reactor_kettle", AirtightReactorKettleBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK).register();
    public static final BlockEntityEntry<AirtightReactorKettleStructuralBlockEntity> AIRTIGHT_REACTOR_KETTLE_STRUCTURAL = CCB_REGISTRATE.blockEntity("airtight_reactor_kettle_structural", AirtightReactorKettleStructuralBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_BLOCK).register();
    public static final BlockEntityEntry<AirtightReactorKettleStructuralCogBlockEntity> AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_COG = CCB_REGISTRATE.blockEntity("airtight_reactor_kettle_structural_cog", AirtightReactorKettleStructuralCogBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_COG_BLOCK).register();

    public static final BlockEntityEntry<AirtightForgingPressBlockEntity> AIRTIGHT_FORGING_PRESS = CCB_REGISTRATE.blockEntity("airtight_forging_press", AirtightForgingPressBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK).register();
    public static final BlockEntityEntry<AirtightForgingPressStructuralBlockEntity> AIRTIGHT_FORGING_PRESS_STRUCTURAL = CCB_REGISTRATE.blockEntity("airtight_forging_press_structural", AirtightForgingPressStructuralBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_FORGING_PRESS_STRUCTURAL_BLOCK).register();
    public static final BlockEntityEntry<AirtightForgingPressStructuralShaftBlockEntity> AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT = CCB_REGISTRATE.blockEntity("airtight_forging_press_structural_shaft", AirtightForgingPressStructuralShaftBlockEntity::new).validBlock(CCBBlocks.AIRTIGHT_FORGING_PRESS_STRUCTURAL_SHAFT_BLOCK).register();

    public static final BlockEntityEntry<GasPackagerBlockEntity> GAS_PACKAGER = CCB_REGISTRATE.blockEntity("gas_packager", GasPackagerBlockEntity::new).validBlock(CCBBlocks.GAS_PACKAGER_BLOCK).register();
    public static final BlockEntityEntry<GasUnpackagerBlockEntity> GAS_UNPACKAGER = CCB_REGISTRATE.blockEntity("gas_unpackager", GasUnpackagerBlockEntity::new).validBlock(CCBBlocks.GAS_UNPACKAGER_BLOCK).register();
    public static final BlockEntityEntry<GasRepackagerBlockEntity> GAS_REPACKAGER = CCB_REGISTRATE.blockEntity("gas_repackager", GasRepackagerBlockEntity::new).validBlock(CCBBlocks.GAS_REPACKAGER_BLOCK).register();

    public static final BlockEntityEntry<GasCanisterBlockEntity> GAS_CANISTER = CCB_REGISTRATE.blockEntity("gas_canister", GasCanisterBlockEntity::new).validBlock(CCBBlocks.GAS_CANISTER_BLOCK).register();
    public static final BlockEntityEntry<CreativeGasCanisterBlockEntity> CREATIVE_GAS_CANISTER = CCB_REGISTRATE.blockEntity("creative_gas_canister", CreativeGasCanisterBlockEntity::new).validBlock(CCBBlocks.CREATIVE_GAS_CANISTER_BLOCK).register();

    public static final BlockEntityEntry<AmethystCollectorPanelBlockEntity> AMETHYST_COLLECTOR_PANEL = CCB_REGISTRATE.blockEntity("amethyst_collector_panel", AmethystCollectorPanelBlockEntity::new).validBlock(CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK).register();
    public static final BlockEntityEntry<LaserEmitterBlockEntity> LASER_EMITTER = CCB_REGISTRATE.blockEntity("laser_emitter", LaserEmitterBlockEntity::new).validBlock(CCBBlocks.LASER_EMITTER_BLOCK).register();
    public static final BlockEntityEntry<AmethystMirrorBlockEntity> AMETHYST_MIRROR = CCB_REGISTRATE.blockEntity("amethyst_mirror", AmethystMirrorBlockEntity::new).validBlock(CCBBlocks.AMETHYST_MIRROR_BLOCK).register();
    public static final BlockEntityEntry<AmethystLensBlockEntity> AMETHYST_LENS = CCB_REGISTRATE.blockEntity("amethyst_lens", AmethystLensBlockEntity::new).validBlocks(CCBBlocks.AMETHYST_CONVEX_LENS_BLOCK, CCBBlocks.AMETHYST_CONCAVE_LENS_BLOCK).register();
    public static final BlockEntityEntry<PhotothermalChamberBlockEntity> PHOTOTHERMAL_CHAMBER = CCB_REGISTRATE.blockEntity("photothermal_chamber", PhotothermalChamberBlockEntity::new).validBlock(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK).register();

    public static final BlockEntityEntry<ChunkStabilizerBlockEntity> CHUNK_STABILIZER = CCB_REGISTRATE.blockEntity("chunk_stabilizer", ChunkStabilizerBlockEntity::new).validBlock(CCBBlocks.CHUNK_STABILIZER_BLOCK).register();
    public static final BlockEntityEntry<AmethystAntennaBlockEntity> AMETHYST_ANTENNA = CCB_REGISTRATE.blockEntity("amethyst_antenna", AmethystAntennaBlockEntity::new).validBlock(CCBBlocks.AMETHYST_ANTENNA_BLOCK).register();
    public static final BlockEntityEntry<AmethystCaptureCageBlockEntity> AMETHYST_CAPTURE_CAGE = CCB_REGISTRATE.blockEntity("amethyst_capture_cage", AmethystCaptureCageBlockEntity::new).validBlock(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK).register();
    public static final BlockEntityEntry<AmethystSoundSuppressorBlockEntity> AMETHYST_SOUND_SUPPRESSOR = CCB_REGISTRATE.blockEntity("amethyst_sound_suppressor", AmethystSoundSuppressorBlockEntity::new).validBlock(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK).register();

    public static final BlockEntityEntry<AndesiteCrateBlockEntity> ANDESITE_CRATE = CCB_REGISTRATE.blockEntity("andesite_crate", AndesiteCrateBlockEntity::new).validBlock(CCBBlocks.ANDESITE_CRATE_BLOCK).register();
    public static final BlockEntityEntry<BrassCrateBlockEntity> BRASS_CRATE = CCB_REGISTRATE.blockEntity("brass_crate", BrassCrateBlockEntity::new).validBlock(CCBBlocks.BRASS_CRATE_BLOCK).register();
    public static final BlockEntityEntry<SturdyCrateBlockEntity> STURDY_CRATE = CCB_REGISTRATE.blockEntity("sturdy_crate", SturdyCrateBlockEntity::new).validBlock(CCBBlocks.STURDY_CRATE_BLOCK).register();
    public static final BlockEntityEntry<CardboardCrateBlockEntity> CARDBOARD_CRATE = CCB_REGISTRATE.blockEntity("cardboard_crate", CardboardCrateBlockEntity::new).validBlock(CCBBlocks.CARDBOARD_CRATE_BLOCK).register();
    public static final BlockEntityEntry<AirVentBlockEntity> AIR_VENT = CCB_REGISTRATE.blockEntity("air_vent", AirVentBlockEntity::new).validBlock(CCBBlocks.AIR_VENT_BLOCK).register();
    public static final BlockEntityEntry<EndWarpGateBlockEntity> END_WARP_GATE = CCB_REGISTRATE.blockEntity("end_warp_gate", EndWarpGateBlockEntity::new).validBlock(CCBBlocks.END_WARP_GATE).register();

    @SuppressWarnings("EmptyMethod")
    public static void register() {
    }
}
