package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.config.CCBMachines.MagmaCubeBurner;
import net.ty.createcraftedbeginning.foundation.block.AutomaticFuelLimit;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MagmaCubeBurnerTimes {
    private static final int RESIDUAL_HEAT = 5000;
    private static final String COMPOUND_KEY_NORMAL = "NormalTicks";
    private static final String COMPOUND_KEY_SUPER = "SuperTicks";
    private static final String COMPOUND_KEY_CREATIVE = "CreativeHeat";
    private int normal;
    private int superheated;
    private HeatLevel creative = HeatLevel.NONE;

    static int limit(boolean special) {
        MagmaCubeBurner config = CCBConfig.server().machines.magmaCubeBurner;
        if (special) {
            return config.maxSuperheatTicks.get();
        }

        return config.maxBurnTicks.get();
    }

    int remaining(boolean special) {
        if (special) {
            return superheated;
        }

        return normal;
    }

    boolean accepts(boolean special, long ticks, boolean automatic) {
        if (isCreative() || ticks <= 0) {
            return false;
        }

        int current = remaining(special);
        long after = current + ticks;
        int maximum = limit(special);
        if (automatic) {
            return AutomaticFuelLimit.accepts(current, after, maximum);
        }

        return after <= maximum;
    }

    void add(boolean special, int ticks) {
        if (special) {
            superheated += ticks;
            return;
        }

        normal += ticks;
    }

    boolean isCreative() {
        return creative != HeatLevel.NONE;
    }

    void cycleCreative() {
        creative = switch (creative) {
            case NONE -> HeatLevel.KINDLED;
            case KINDLED -> HeatLevel.SEETHING;
            default -> HeatLevel.NONE;
        };
    }

    HeatLevel heat() {
        if (isCreative()) {
            return creative;
        }

        if (superheated > 0) {
            return HeatLevel.SEETHING;
        }

        if (normal > 0) {
            return HeatLevel.KINDLED;
        }

        return HeatLevel.SMOULDERING;
    }

    void consume() {
        if (superheated == 0) {
            normal = Math.max(0, normal - 1);
            return;
        }

        superheated--;
        if (superheated > 0) {
            return;
        }

        normal = Math.max(normal, RESIDUAL_HEAT);
    }

    void write(CompoundTag tag) {
        tag.putInt(COMPOUND_KEY_NORMAL, normal);
        tag.putInt(COMPOUND_KEY_SUPER, superheated);
        tag.putString(COMPOUND_KEY_CREATIVE, creative.getSerializedName());
    }

    void read(CompoundTag tag) {
        normal = Math.max(0, tag.getInt(COMPOUND_KEY_NORMAL));
        superheated = Math.max(0, tag.getInt(COMPOUND_KEY_SUPER));
        creative = switch (tag.getString(COMPOUND_KEY_CREATIVE)) {
            case "kindled" -> HeatLevel.KINDLED;
            case "seething" -> HeatLevel.SEETHING;
            default -> HeatLevel.NONE;
        };
    }
}
