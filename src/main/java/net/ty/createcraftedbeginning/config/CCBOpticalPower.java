package net.ty.createcraftedbeginning.config;

import net.createmod.catnip.config.ConfigBase;
import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBOpticalPower extends ConfigBase {
    public final ChunkStabilizer chunkStabilizer = nested(0, ChunkStabilizer::new, "Chunk Stabilizer");
    public final AmethystCollectorPanel amethystCollectorPanel = nested(0, AmethystCollectorPanel::new, "Amethyst Collector Panel");
    public final AmethystCaptureCage amethystCaptureCage = nested(0, AmethystCaptureCage::new, "Amethyst Capture Cage");

    @Override
    public String getName() {
        return "optical_power";
    }

    public static final class ChunkStabilizer extends ConfigBase {
        public final ConfigBool enableChunkLoading = b(true, "enable_chunk_loading", "Allow Chunk Stabilizers to keep their own current chunk ticking without power or nearby players, including Create contraptions, trains and Sable structures. Sable also retains its native physics loading around the structure. Disabling releases stabilizer tickets, including their Sable structure tickets. After re-enabling, trains resume automatically; other unloaded devices or structures resume when loaded again.");

        @Override
        public String getName() {
            return "chunk_stabilizer";
        }
    }

    public static final class AmethystCollectorPanel extends ConfigBase {
        public final ConfigFloat rainOutputMultiplier = f(1, 0, 2, "rain_output_multiplier", "[Unit: multiplier relative to standard behavior; 1 = standard]", "Scales the standard rainy-weather output of 50% of clear-weather output. A value of 0 disables output in rain; 1 preserves the standard reduction; 2 restores clear-weather output.");

        @Override
        public String getName() {
            return "amethyst_collector_panel";
        }
    }

    public static final class AmethystCaptureCage extends ConfigBase {
        public final ConfigBool enableAutomaticPolishingRecipes = b(true, "enable_automatic_polishing_recipes", "Allow the laser to use automatable sandpaper polishing recipes when no laser processing recipe matches.");

        @Override
        public String getName() {
            return "amethyst_capture_cage";
        }
    }
}
