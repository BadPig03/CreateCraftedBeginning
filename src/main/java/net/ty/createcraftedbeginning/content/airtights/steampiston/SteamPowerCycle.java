package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.api.stress.BlockStressValues;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SteamPowerCycle {
    public static final int GAS_UNITS = 10;
    public static final int TICKS = 9;
    public static final long CREDIT_PER_GU = 2L * TICKS * (1L << 24);
    private static final int ENGINE_BASE_RPM = 16;
    private static final double ENGINE_CREDIT_PER_TICK = (double) GAS_UNITS * CREDIT_PER_GU / TICKS;

    private SteamPowerCycle() {
    }

    public static long costForCapacity(float capacity) {
        float engineCapacity = getEngineCapacity();
        if (!Float.isFinite(engineCapacity) || engineCapacity <= 0 || !Float.isFinite(capacity) || capacity <= 0) {
            return Long.MAX_VALUE;
        }

        double cost = capacity * ENGINE_CREDIT_PER_TICK / engineCapacity;
        return (long) Math.ceil(cost);
    }

    static float getEngineCapacity() {
        return ENGINE_BASE_RPM * (float) BlockStressValues.getCapacity(CCBBlocks.TANK_STEAM_ENGINE.get());
    }
}
