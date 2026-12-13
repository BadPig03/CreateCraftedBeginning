package net.ty.createcraftedbeginning.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import com.tterrag.registrate.util.entry.RegistryEntry;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBPonderTags {
    public static final ResourceLocation CRATES_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "crates");
    public static final ResourceLocation GAS_PIPES_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "gas_pipes");
    public static final ResourceLocation GAS_CONTAINERS_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "gas_containers");
    public static final ResourceLocation GAS_MANIPULATORS_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "gas_manipulators");
    public static final ResourceLocation GAS_EXTRACTORS_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "gas_extractors");
    public static final ResourceLocation BREEZES_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "breezes");
    public static final ResourceLocation OPTICAL_POWER_TAG_ID = ResourceLocation.fromNamespaceAndPath(CCBAPI.MOD_ID, "optical_power");

    public static void register(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(CRATES_TAG_ID).addToIndex().item(CCBBlocks.ANDESITE_CRATE_BLOCK.get()).register();
        helper.registerTag(GAS_PIPES_TAG_ID).addToIndex().item(CCBBlocks.AIRTIGHT_PIPE_BLOCK.get()).register();
        helper.registerTag(GAS_CONTAINERS_TAG_ID).addToIndex().item(CCBBlocks.AIRTIGHT_TANK_BLOCK.get()).register();
        helper.registerTag(GAS_MANIPULATORS_TAG_ID).addToIndex().item(CCBBlocks.AIRTIGHT_ENGINE_BLOCK.get()).register();
        helper.registerTag(GAS_EXTRACTORS_TAG_ID).addToIndex().item(CCBItems.GAS_VIRTUAL_ITEM, true, false).register();
        helper.registerTag(BREEZES_TAG_ID).addToIndex().item(CCBBlocks.BREEZE_COOLER_BLOCK.get()).register();
        helper.registerTag(OPTICAL_POWER_TAG_ID).addToIndex().item(CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK.get()).register();

        PonderTagRegistrationHelper<RegistryEntry<?, ?>> entryHelper = helper.withKeyFunction(RegistryEntry::getId);
        entryHelper.addToTag(AllCreatePonderTags.CREATIVE).add(CCBBlocks.CREATIVE_AIRTIGHT_TANK_BLOCK);
        entryHelper.addToTag(AllCreatePonderTags.KINETIC_SOURCES).add(CCBBlocks.AIRTIGHT_ENGINE_BLOCK).add(CCBBlocks.TESLA_TURBINE_BLOCK);
        entryHelper.addToTag(AllCreatePonderTags.KINETIC_APPLIANCES).add(CCBBlocks.BELLOWS_BLOCK);
        entryHelper.addToTag(AllCreatePonderTags.HIGH_LOGISTICS).add(CCBBlocks.GAS_PACKAGER_BLOCK).add(CCBBlocks.GAS_UNPACKAGER_BLOCK).add(CCBBlocks.GAS_REPACKAGER_BLOCK).add(CCBItems.GAS_FACTORY_GAUGE);
        entryHelper.addToTag(AllCreatePonderTags.DISPLAY_SOURCES).add(CCBBlocks.AIRTIGHT_FLOWMETER_BLOCK).add(CCBBlocks.AIRTIGHT_MANOMETER_BLOCK);

        entryHelper.addToTag(CRATES_TAG_ID).add(CCBBlocks.ANDESITE_CRATE_BLOCK).add(CCBBlocks.BRASS_CRATE_BLOCK).add(CCBBlocks.STURDY_CRATE_BLOCK).add(CCBBlocks.CARDBOARD_CRATE_BLOCK);
        entryHelper.addToTag(GAS_PIPES_TAG_ID).add(CCBBlocks.AIRTIGHT_PIPE_BLOCK).add(CCBBlocks.AIRTIGHT_CHECK_VALVE_BLOCK).add(CCBBlocks.AIRTIGHT_VALVE_BLOCK).add(CCBBlocks.SMART_AIRTIGHT_PIPE_BLOCK).add(CCBBlocks.AIRTIGHT_PUMP_BLOCK).add(CCBBlocks.SHAFT_DRIVEN_AIRTIGHT_PUMP_BLOCK).add(CCBBlocks.AIRTIGHT_REGULATOR_PUMP_BLOCK).add(CCBBlocks.AIRTIGHT_PRESSURE_REDUCING_VALVE_BLOCK).add(CCBBlocks.AIRTIGHT_MANOMETER_BLOCK).add(CCBBlocks.AIRTIGHT_FLOWMETER_BLOCK);
        entryHelper.addToTag(GAS_CONTAINERS_TAG_ID).add(CCBBlocks.AIRTIGHT_TANK_BLOCK).add(CCBBlocks.HORIZONTAL_AIRTIGHT_TANK_BLOCK).add(CCBBlocks.CREATIVE_AIRTIGHT_TANK_BLOCK).add(CCBItems.GAS_CANISTER).add(CCBItems.GAS_CANISTER_PACK);
        entryHelper.addToTag(GAS_MANIPULATORS_TAG_ID).add(CCBBlocks.AIRTIGHT_BASIN_BLOCK).add(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL).add(CCBBlocks.AIRTIGHT_ENGINE_BLOCK).add(CCBBlocks.BOILER_STEAM_OUTLET_BLOCK).add(AllBlocks.STEAM_ENGINE).add(CCBBlocks.TESLA_TURBINE_BLOCK).add(CCBBlocks.TESLA_TURBINE_NOZZLE_BLOCK).add(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK).add(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK).add(CCBBlocks.PORTABLE_GAS_INTERFACE_BLOCK).add(CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK).add(CCBBlocks.AIRTIGHT_HATCH_BLOCK).add(CCBBlocks.GAS_PACKAGER_BLOCK).add(CCBBlocks.GAS_UNPACKAGER_BLOCK).add(CCBBlocks.GAS_REPACKAGER_BLOCK);
        entryHelper.addToTag(GAS_EXTRACTORS_TAG_ID).add(CCBBlocks.AIRTIGHT_PIPE_BLOCK).add(CCBBlocks.AIRTIGHT_CHECK_VALVE_BLOCK).add(CCBBlocks.AIRTIGHT_VALVE_BLOCK).add(CCBBlocks.SMART_AIRTIGHT_PIPE_BLOCK).add(CCBBlocks.AIRTIGHT_PUMP_BLOCK).add(CCBBlocks.SHAFT_DRIVEN_AIRTIGHT_PUMP_BLOCK).add(CCBBlocks.AIRTIGHT_REGULATOR_PUMP_BLOCK).add(CCBBlocks.AIRTIGHT_PRESSURE_REDUCING_VALVE_BLOCK).add(CCBBlocks.AIRTIGHT_FLOWMETER_BLOCK).add(CCBBlocks.AIRTIGHT_MANOMETER_BLOCK);
        entryHelper.addToTag(BREEZES_TAG_ID).add(CCBBlocks.EMPTY_BREEZE_COOLER_BLOCK).add(CCBBlocks.BREEZE_COOLER_BLOCK).add(CCBBlocks.BREEZE_CHAMBER_BLOCK);
        entryHelper.addToTag(OPTICAL_POWER_TAG_ID).add(CCBBlocks.OPTICAL_FIBER_BLOCK).add(CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK).add(CCBBlocks.LASER_EMITTER_BLOCK).add(CCBBlocks.AMETHYST_CONVEX_LENS_BLOCK).add(CCBBlocks.AMETHYST_CONCAVE_LENS_BLOCK).add(CCBBlocks.CHUNK_STABILIZER_BLOCK).add(CCBBlocks.AMETHYST_ANTENNA_BLOCK).add(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK).add(CCBBlocks.AMETHYST_MIRROR_BLOCK).add(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK);
    }
}
