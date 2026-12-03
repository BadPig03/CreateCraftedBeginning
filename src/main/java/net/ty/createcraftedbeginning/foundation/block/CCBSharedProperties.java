package net.ty.createcraftedbeginning.foundation.block;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBSharedProperties {
    @SuppressWarnings("SameReturnValue")
    public static Block stone() {
        return Blocks.ANDESITE;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block cardboard() {
        return Blocks.MUSHROOM_STEM;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block softMetal() {
        return Blocks.GOLD_BLOCK;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block hardMetal() {
        return Blocks.IRON_BLOCK;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block obsidian() {
        return Blocks.OBSIDIAN;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block cryingObsidian() {
        return Blocks.CRYING_OBSIDIAN;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block airtightMetal() {
        return Blocks.HEAVY_CORE;
    }

    @SuppressWarnings("SameReturnValue")
    public static Block copperMetal() {
        return Blocks.COPPER_BLOCK;
    }
}
