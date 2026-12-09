package net.ty.createcraftedbeginning.content.airtights.steampiston;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TankSteamEngineFuel {
    private static final int RESTART_STEAM = 5 * SteamPowerCycle.GAS_UNITS;
    private static final String COMPOUND_KEY_STEAM_CREDIT = "SteamCredit";
    private static final String COMPOUND_KEY_WAITING_FOR_STEAM = "WaitingForSteam";

    private final Runnable markDirty;
    private int steamCredit;
    private boolean waitingForSteam;

    TankSteamEngineFuel(Runnable markDirty) {
        this.markDirty = markDirty;
    }

    boolean consumeForTick(GasTank inventory, boolean wasDriving) {
        GasStack gas = inventory.getGasInTank(0);
        int required = Mth.positiveCeilDiv(SteamPowerCycle.GAS_UNITS - steamCredit, SteamPowerCycle.TICKS);
        long stored = gas.getAmount();
        if (!gas.is(CCBGases.STEAM) || stored < required) {
            if (wasDriving && !waitingForSteam) {
                waitingForSteam = true;
                markDirty.run();
            }

            return false;
        }

        if (waitingForSteam && stored < RESTART_STEAM) {
            return false;
        }

        GasStack drained = inventory.drain(gas.copyWithAmount(required), GasAction.EXECUTE);
        if (drained.getAmount() != required) {
            return false;
        }

        steamCredit += required * SteamPowerCycle.TICKS - SteamPowerCycle.GAS_UNITS;
        waitingForSteam = false;
        markDirty.run();
        return true;
    }

    void write(CompoundTag compoundTag) {
        compoundTag.putInt(COMPOUND_KEY_STEAM_CREDIT, steamCredit);
        compoundTag.putBoolean(COMPOUND_KEY_WAITING_FOR_STEAM, waitingForSteam);
    }

    void read(CompoundTag compoundTag) {
        steamCredit = Mth.clamp(compoundTag.getInt(COMPOUND_KEY_STEAM_CREDIT), 0, SteamPowerCycle.TICKS - 1);
        waitingForSteam = compoundTag.getBoolean(COMPOUND_KEY_WAITING_FOR_STEAM);
    }
}
