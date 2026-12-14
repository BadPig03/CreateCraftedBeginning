package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.turbinehandlers.AirtightTurbineHandlers;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry.NozzlePort;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TeslaTurbineNozzleBank {
    private final TeslaTurbineSteamDrive steam = new TeslaTurbineSteamDrive();
    private final boolean clockwise;
    private final List<TeslaTurbineNozzleBlockEntity> nozzles = new ArrayList<>();
    private final List<Jet> jets = new ArrayList<>();

    TeslaTurbineNozzleBank(boolean clockwise) {
        this.clockwise = clockwise;
    }

    int scan(Level level, TeslaTurbineBlockEntity turbine, Axis axis) {
        nozzles.clear();
        for (NozzlePort port : TeslaTurbineGeometry.getNozzlePorts(clockwise)) {
            BlockPos pos = port.getWorldPosition(turbine.getBlockPos(), axis);
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof TeslaTurbineNozzleBlockEntity nozzle) || !nozzle.isMountedOn(turbine, clockwise)) {
                continue;
            }

            nozzles.add(nozzle);
        }
        return nozzles.size();
    }

    TeslaTurbineSteamDrive getSteam() {
        return steam;
    }

    void clear() {
        steam.reset();
        nozzles.clear();
        jets.clear();
    }

    void spray(TeslaTurbineBlockEntity turbine, TeslaTurbineFlowMeter meter, int rotorLevel, long outsidePressurePa, long now) {
        jets.clear();
        long available = 0;
        double weightedLevel = 0;
        int steamPressure = 0;
        for (TeslaTurbineNozzleBlockEntity nozzle : nozzles) {
            GasTank chamber = nozzle.getChamber();
            long excess = GasPressure.amountAbovePressureFloor(chamber.getStoredAmount(), chamber.getVolume(), outsidePressurePa);
            long amount = Math.min(excess, nozzle.remainingJetCapacity(now));
            if (amount == 0 || nozzle.isRemoved() || !nozzle.isMountedOn(turbine, clockwise)) {
                continue;
            }

            GasStack gas = chamber.getGasStack();
            float typeLevel = AirtightTurbineHandlers.resolve(gas).getLevel(chamber.getPressurePa());
            if (typeLevel <= 0) {
                continue;
            }

            jets.add(new Jet(nozzle, gas, amount, typeLevel));
            available += amount;
            weightedLevel += amount * (double) typeLevel;
            if (!gas.is(CCBGases.STEAM)) {
                continue;
            }

            steamPressure = Math.max(steamPressure, (int) typeLevel);
        }
        if (steamPressure > 0) {
            spraySteam(meter, rotorLevel, steamPressure, now);
            return;
        }

        steam.stop(now);
        if (available == 0) {
            return;
        }

        int usefulLevel = Math.min(rotorLevel, (int) (weightedLevel / available));
        long budget = Math.min(available, (long) usefulLevel * TeslaTurbineFlowMeter.FLOW_PER_SUPPLY_LEVEL);
        distribute(meter, budget, available, now);
    }

    private void spraySteam(TeslaTurbineFlowMeter meter, int rotorLevel, int pressure, long now) {
        GasStack first = jets.getFirst().gas;
        for (Jet jet : jets) {
            if (GasStack.isSameGasSameComponents(jet.gas, first)) {
                continue;
            }

            meter.flagMixedGases();
            steam.stop(now);
            return;
        }

        for (int level = steam.limit(pressure, rotorLevel, now); level > 0; level--) {
            long cost = TeslaTurbineSteamDrive.costForLevel(level);
            long required = steam.requiredGas(cost);
            long available = 0;
            for (Jet jet : jets) {
                if (jet.typeLevel >= level) {
                    available += jet.amount;
                }
            }
            if (required > available) {
                continue;
            }

            if (!meter.beginSteam(first)) {
                steam.stop(now);
                return;
            }

            for (int index = jets.size() - 1; index >= 0; index--) {
                if (jets.get(index).typeLevel >= level) {
                    continue;
                }

                jets.remove(index);
            }

            long drained = distribute(meter, required, available, now);
            steam.settle(level, cost, drained, now);
            return;
        }

        steam.stop(now);
    }

    private long distribute(TeslaTurbineFlowMeter meter, long budget, long available, long now) {
        long extras = budget;
        for (Jet jet : jets) {
            extras -= budget * jet.amount / available;
        }
        if (extras > 0) {
            prioritizeRemainders(budget, available, (int) extras, now);
        }

        long drained = 0;
        for (int i = 0; i < jets.size(); i++) {
            Jet jet = jets.get(i);
            long share = budget * jet.amount / available;
            if (i < extras) {
                share++;
            }
            if (share == 0) {
                continue;
            }

            long accepted = meter.fill(jet.gas.copyWithAmount(share), jet.typeLevel, GasAction.SIMULATE, clockwise);
            GasStack sprayed = jet.nozzle.spray(accepted, now);
            drained += meter.fill(sprayed, jet.typeLevel, GasAction.EXECUTE, clockwise);
        }
        return drained;
    }

    private void prioritizeRemainders(long budget, long available, int extras, long now) {
        Comparator<Jet> priority = Comparator.comparingLong((Jet jet) -> budget * jet.amount % available).thenComparingDouble(Jet::typeLevel).reversed();
        jets.sort(priority);
        Jet cutoff = jets.get(extras - 1);
        int end = extras;
        while (end < jets.size() && priority.compare(jets.get(end), cutoff) == 0) {
            end++;
        }
        if (end == extras) {
            return;
        }

        int start = extras - 1;
        while (start > 0 && priority.compare(jets.get(start - 1), cutoff) == 0) {
            start--;
        }
        Collections.rotate(jets.subList(start, end), Math.floorMod(now, end - start));
    }

    private record Jet(TeslaTurbineNozzleBlockEntity nozzle, GasStack gas, long amount, float typeLevel) {
    }
}
