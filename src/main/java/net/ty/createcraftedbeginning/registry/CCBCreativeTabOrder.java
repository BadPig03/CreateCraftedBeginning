package net.ty.createcraftedbeginning.registry;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.palettes.AllPaletteBlocks;
import com.tterrag.registrate.util.entry.ItemProviderEntry;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.ty.createcraftedbeginning.registry.CCBCreativeTabLayout.CCBCreativeTabSection;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.SequencedSet;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CCBCreativeTabOrder {
    private CCBCreativeTabOrder() {
    }

    static List<Item> arrange(CCBCreativeTabSection section, SequencedSet<Item> remaining, List<ItemProviderEntry<?, ?>> sectionTail) {
        List<Item> ordered = new ArrayList<>(remaining.size());
        List<Item> tail = new ArrayList<>();
        switch (section) {
            case AIRTIGHTS -> {
                take(remaining, ordered, CCBBlocks.AIRTIGHT_PIPE_BLOCK, CCBBlocks.SMART_AIRTIGHT_PIPE_BLOCK, CCBItems.GAS_FILTER);
                take(remaining, ordered, CCBBlocks.AIRTIGHT_PUMP_BLOCK, CCBBlocks.SHAFT_DRIVEN_AIRTIGHT_PUMP_BLOCK, CCBBlocks.AIRTIGHT_REGULATOR_PUMP_BLOCK);
                take(remaining, ordered, CCBBlocks.AIRTIGHT_VALVE_BLOCK, CCBBlocks.AIRTIGHT_CHECK_VALVE_BLOCK, CCBBlocks.AIRTIGHT_PRESSURE_REDUCING_VALVE_BLOCK);
                take(remaining, ordered, CCBItems.AIRTIGHT_METER, CCBBlocks.AIRTIGHT_FLOWMETER_BLOCK, CCBBlocks.AIRTIGHT_MANOMETER_BLOCK);
                take(remaining, ordered, CCBItems.AIRTIGHT_SHEET, CCBBlocks.AIRTIGHT_SHEET_BLOCK, CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL, CCBBlocks.AIRTIGHT_TANK_BLOCK, CCBBlocks.HORIZONTAL_AIRTIGHT_TANK_BLOCK, CCBBlocks.CREATIVE_AIRTIGHT_TANK_BLOCK);
                take(remaining, ordered, CCBBlocks.AIRTIGHT_HATCH_BLOCK, CCBBlocks.AIRTIGHT_BASIN_BLOCK, CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK);
                take(remaining, ordered, CCBBlocks.EMPTY_BREEZE_COOLER_BLOCK, CCBBlocks.BREEZE_COOLER_BLOCK, CCBBlocks.BREEZE_CHAMBER_BLOCK, CCBItems.BREEZE_CORE);
                take(remaining, ordered, CCBBlocks.AIRTIGHT_ENGINE_BLOCK, CCBBlocks.BOILER_STEAM_OUTLET_BLOCK, CCBItems.TESLA_TURBINE_ROTOR, CCBBlocks.TESLA_TURBINE_BLOCK, CCBBlocks.TESLA_TURBINE_NOZZLE_BLOCK);
                take(remaining, ordered, CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK, CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK);
                take(remaining, ordered, CCBItems.AIRTIGHT_CANNON, CCBItems.AIRTIGHT_EXTEND_ARM, CCBItems.AIRTIGHT_HANDHELD_DRILL);
                take(remaining, ordered, CCBItems.AIRTIGHT_HELMET, CCBItems.AIRTIGHT_CHESTPLATE, CCBItems.AIRTIGHT_LEGGINGS, CCBItems.AIRTIGHT_BOOTS);
                take(remaining, ordered, CCBItems.UNFILLED_WEATHER_FLARE, CCBItems.SUNNY_FLARE, CCBItems.RAIN_FLARE, CCBItems.THUNDERSTORM_FLARE, CCBItems.ANCHOR_FLARE);
                take(remaining, tail, CCBBlocks.PORTABLE_GAS_INTERFACE_BLOCK, CCBBlocks.GAS_PACKAGER_BLOCK, CCBBlocks.GAS_UNPACKAGER_BLOCK, CCBBlocks.GAS_REPACKAGER_BLOCK, CCBItems.GAS_FACTORY_GAUGE);
                take(remaining, tail, CCBItems.BALLOON_10X8, CCBItems.BALLOON_10X12, CCBItems.BALLOON_12X10, CCBItems.BALLOON_12X12);
            }
            case OPTICAL_POWER -> {
                take(remaining, ordered, CCBItems.POWDERED_AMETHYST, CCBBlocks.POWDERED_AMETHYST_BLOCK, CCBFluids.AMETHYST_SUSPENSION.getBucket().orElseThrow(), CCBItems.AMETHYST_CRYSTAL_SHEET);
                take(remaining, ordered, CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK, CCBBlocks.OPTICAL_FIBER_BLOCK, CCBBlocks.LASER_EMITTER_BLOCK, CCBItems.MIRROR, CCBBlocks.AMETHYST_MIRROR_BLOCK, CCBBlocks.AMETHYST_CONCAVE_LENS_BLOCK, CCBBlocks.AMETHYST_CONVEX_LENS_BLOCK, CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK);
                take(remaining, ordered, CCBBlocks.CHUNK_STABILIZER_BLOCK, CCBBlocks.AMETHYST_ANTENNA_BLOCK, CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK);
                take(remaining, ordered, CCBBlocks.SMALL_EXPERIENCE_BUD, CCBBlocks.MEDIUM_EXPERIENCE_BUD, CCBBlocks.LARGE_EXPERIENCE_BUD, CCBBlocks.EXPERIENCE_CLUSTER, CCBItems.AMETHYST_CAPTURE_CAGE);
            }
            case ENDS -> take(remaining, ordered, CCBItems.END_ALLOY, CCBBlocks.END_ALLOY_BLOCK, CCBBlocks.END_WARP_GATE_FRAME);
            case DECORATIONS -> {
                ordered.add(AllBlocks.INDUSTRIAL_IRON_BLOCK.asItem());
                take(remaining, ordered, CCBBlocks.INDUSTRIAL_IRON_BRICKS, CCBBlocks.SMOOTH_INDUSTRIAL_IRON_BLOCK, CCBBlocks.CHISELED_INDUSTRIAL_IRON_BLOCK, CCBBlocks.INDUSTRIAL_IRON_PILLAR, CCBBlocks.INDUSTRIAL_IRON_DOOR, CCBBlocks.INDUSTRIAL_IRON_TRAPDOOR);
                ordered.add(AllPaletteBlocks.INDUSTRIAL_IRON_WINDOW.asItem());
                ordered.add(AllPaletteBlocks.INDUSTRIAL_IRON_WINDOW_PANE.asItem());

                take(remaining, ordered, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_BLOCK, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_BRICKS, CCBBlocks.EXPOSED_SMOOTH_INDUSTRIAL_IRON_BLOCK, CCBBlocks.EXPOSED_CHISELED_INDUSTRIAL_IRON_BLOCK, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_PILLAR);
                take(remaining, ordered, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_DOOR, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_TRAPDOOR, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_WINDOW, CCBBlocks.EXPOSED_INDUSTRIAL_IRON_WINDOW_PANE);

                ordered.add(AllBlocks.WEATHERED_IRON_BLOCK.asItem());
                take(remaining, ordered, CCBBlocks.WEATHERED_INDUSTRIAL_IRON_BRICKS, CCBBlocks.WEATHERED_SMOOTH_INDUSTRIAL_IRON_BLOCK, CCBBlocks.WEATHERED_CHISELED_INDUSTRIAL_IRON_BLOCK, CCBBlocks.WEATHERED_INDUSTRIAL_IRON_PILLAR, CCBBlocks.WEATHERED_INDUSTRIAL_IRON_DOOR, CCBBlocks.WEATHERED_INDUSTRIAL_IRON_TRAPDOOR);
                ordered.add(AllPaletteBlocks.WEATHERED_IRON_WINDOW.asItem());
                ordered.add(AllPaletteBlocks.WEATHERED_IRON_WINDOW_PANE.asItem());

                take(remaining, ordered, CCBBlocks.CRACKED_INDUSTRIAL_IRON_BRICKS, CCBBlocks.MOSSY_INDUSTRIAL_IRON_BRICKS, CCBBlocks.CONNECTED_INDUSTRIAL_IRON_BLOCK, CCBBlocks.INDUSTRIAL_IRON_BLOCK_SCAFFOLDING);
                take(remaining, ordered, CCBBlocks.AEROGEL_BLOCK);
                take(remaining, ordered, CCBItems.OBSIDIAN_CHUNK, CCBItems.OBSIDIAN_BRICK, CCBBlocks.OBSIDIAN_BRICKS, CCBBlocks.OBSIDIAN_BRICKS_SLAB, CCBBlocks.OBSIDIAN_BRICKS_STAIRS, CCBBlocks.OBSIDIAN_BRICKS_WALL, CCBBlocks.CHISELED_OBSIDIAN_BRICKS, CCBBlocks.SMOOTH_OBSIDIAN_BRICKS, CCBBlocks.SMOOTH_OBSIDIAN_BRICKS_SLAB, CCBBlocks.SMOOTH_OBSIDIAN_BRICKS_STAIRS, CCBBlocks.SMOOTH_OBSIDIAN_BRICKS_WALL, CCBBlocks.OBSIDIAN_BRICKS_CONCAVE, CCBBlocks.OBSIDIAN_BRICKS_CONVEX);
                take(remaining, ordered, CCBItems.CRYING_OBSIDIAN_CHUNK, CCBItems.CRYING_OBSIDIAN_BRICK, CCBItems.POWDERED_CRYING_OBSIDIAN, CCBBlocks.CRYING_OBSIDIAN_BRICKS, CCBBlocks.CRYING_OBSIDIAN_BRICKS_SLAB, CCBBlocks.CRYING_OBSIDIAN_BRICKS_STAIRS, CCBBlocks.CRYING_OBSIDIAN_BRICKS_WALL, CCBBlocks.CHISELED_CRYING_OBSIDIAN_BRICKS, CCBBlocks.SMOOTH_CRYING_OBSIDIAN_BRICKS, CCBBlocks.SMOOTH_CRYING_OBSIDIAN_BRICKS_SLAB, CCBBlocks.SMOOTH_CRYING_OBSIDIAN_BRICKS_STAIRS, CCBBlocks.SMOOTH_CRYING_OBSIDIAN_BRICKS_WALL, CCBBlocks.CRYING_OBSIDIAN_BRICKS_CONCAVE, CCBBlocks.CRYING_OBSIDIAN_BRICKS_CONVEX);
                take(remaining, tail, CCBBlocks.OBSIDIAN_BRICKS_A, CCBBlocks.OBSIDIAN_BRICKS_B, CCBBlocks.OBSIDIAN_BRICKS_C, CCBBlocks.OBSIDIAN_BRICKS_D, CCBBlocks.OBSIDIAN_BRICKS_E, CCBBlocks.OBSIDIAN_BRICKS_F, CCBBlocks.OBSIDIAN_BRICKS_G, CCBBlocks.OBSIDIAN_BRICKS_H, CCBBlocks.OBSIDIAN_BRICKS_I, CCBBlocks.OBSIDIAN_BRICKS_J, CCBBlocks.OBSIDIAN_BRICKS_K, CCBBlocks.OBSIDIAN_BRICKS_L, CCBBlocks.OBSIDIAN_BRICKS_M, CCBBlocks.OBSIDIAN_BRICKS_N, CCBBlocks.OBSIDIAN_BRICKS_O, CCBBlocks.OBSIDIAN_BRICKS_P, CCBBlocks.OBSIDIAN_BRICKS_Q, CCBBlocks.OBSIDIAN_BRICKS_R, CCBBlocks.OBSIDIAN_BRICKS_S, CCBBlocks.OBSIDIAN_BRICKS_T, CCBBlocks.OBSIDIAN_BRICKS_U, CCBBlocks.OBSIDIAN_BRICKS_V, CCBBlocks.OBSIDIAN_BRICKS_W, CCBBlocks.OBSIDIAN_BRICKS_X, CCBBlocks.OBSIDIAN_BRICKS_Y, CCBBlocks.OBSIDIAN_BRICKS_Z);
                take(remaining, tail, CCBBlocks.CRYING_OBSIDIAN_BRICKS_A, CCBBlocks.CRYING_OBSIDIAN_BRICKS_B, CCBBlocks.CRYING_OBSIDIAN_BRICKS_C, CCBBlocks.CRYING_OBSIDIAN_BRICKS_D, CCBBlocks.CRYING_OBSIDIAN_BRICKS_E, CCBBlocks.CRYING_OBSIDIAN_BRICKS_F, CCBBlocks.CRYING_OBSIDIAN_BRICKS_G, CCBBlocks.CRYING_OBSIDIAN_BRICKS_H, CCBBlocks.CRYING_OBSIDIAN_BRICKS_I, CCBBlocks.CRYING_OBSIDIAN_BRICKS_J, CCBBlocks.CRYING_OBSIDIAN_BRICKS_K, CCBBlocks.CRYING_OBSIDIAN_BRICKS_L, CCBBlocks.CRYING_OBSIDIAN_BRICKS_M, CCBBlocks.CRYING_OBSIDIAN_BRICKS_N, CCBBlocks.CRYING_OBSIDIAN_BRICKS_O, CCBBlocks.CRYING_OBSIDIAN_BRICKS_P, CCBBlocks.CRYING_OBSIDIAN_BRICKS_Q, CCBBlocks.CRYING_OBSIDIAN_BRICKS_R, CCBBlocks.CRYING_OBSIDIAN_BRICKS_S, CCBBlocks.CRYING_OBSIDIAN_BRICKS_T, CCBBlocks.CRYING_OBSIDIAN_BRICKS_U, CCBBlocks.CRYING_OBSIDIAN_BRICKS_V, CCBBlocks.CRYING_OBSIDIAN_BRICKS_W, CCBBlocks.CRYING_OBSIDIAN_BRICKS_X, CCBBlocks.CRYING_OBSIDIAN_BRICKS_Y, CCBBlocks.CRYING_OBSIDIAN_BRICKS_Z);
            }
            case MISCELLANEOUS -> {
                take(remaining, ordered, CCBBlocks.ANDESITE_CRATE_BLOCK, CCBBlocks.BRASS_CRATE_BLOCK, CCBBlocks.STURDY_CRATE_BLOCK, CCBBlocks.CARDBOARD_CRATE_BLOCK);
                take(remaining, ordered, CCBItems.FILTER_MESH, CCBBlocks.BELLOWS_BLOCK, CCBItems.TEST_PAPER);
                take(remaining, ordered, CCBItems.ICE_CREAM_CONE, CCBItems.ICE_CREAM, CCBItems.MILK_ICE_CREAM, CCBItems.BUILDERS_TEA_ICE_CREAM, CCBItems.AMETHYST_ICE_CREAM, CCBItems.HONEY_ICE_CREAM, CCBItems.CHOCOLATE_ICE_CREAM, CCBItems.GOLDEN_ICE_CREAM, CCBItems.CREATIVE_ICE_CREAM);
                take(remaining, ordered, CCBBlocks.AIR_VENT_BLOCK);
                take(remaining, ordered, CCBBlocks.EMPTY_MAGMA_CUBE_BURNER, CCBBlocks.MAGMA_CUBE_BURNER, CCBItems.ANCIENT_CONCENTRATE, CCBFluids.BRIMSTONE.getBucket().orElseThrow());
            }
        }

        ordered.addAll(remaining);
        ordered.addAll(tail);
        for (ItemProviderEntry<?, ?> entry : sectionTail) {
            Item item = entry.asItem();
            if (!ordered.remove(item)) {
                continue;
            }

            ordered.add(item);
        }

        return ordered;
    }

    private static void take(Set<Item> remaining, List<Item> destination, ItemLike... entries) {
        for (ItemLike entry : entries) {
            Item item = entry.asItem();
            if (!remaining.remove(item)) {
                continue;
            }

            destination.add(item);
        }
    }
}
