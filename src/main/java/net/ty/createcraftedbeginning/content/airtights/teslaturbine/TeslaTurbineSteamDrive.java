package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.airtights.steampiston.SteamPowerCycle;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TeslaTurbineSteamDrive {
    private static final int SHIFT_DELAY = 10;

    private long credit;
    private int paidLevel;
    private int pressureLevel;
    private long nextUpshift;

    static long costForLevel(int level) {
        int rpm = TeslaTurbineBlock.BASE_ROTATION_SPEED * level;
        return SteamPowerCycle.costForCapacity(TeslaTurbineBlockEntity.calculateStressCapacity(rpm) * rpm);
    }

    long getCredit() {
        return credit;
    }

    void loadCredit(long savedCredit) {
        credit = savedCredit >= 0 && savedCredit < SteamPowerCycle.CREDIT_PER_GU ? savedCredit : 0;
        reset();
    }

    void reset() {
        paidLevel = 0;
        pressureLevel = 0;
        nextUpshift = 0;
    }

    int getPaidLevel() {
        return paidLevel;
    }

    int getPressureLevel() {
        return pressureLevel;
    }

    int limit(int pressure, int rotorLevel, long now) {
        pressureLevel = pressure;
        int limit = Math.min(pressure, rotorLevel);
        if (now < nextUpshift) {
            return Math.min(limit, paidLevel);
        }

        return limit;
    }

    long requiredGas(long cost) {
        return Math.ceilDiv(cost - credit, SteamPowerCycle.CREDIT_PER_GU);
    }

    void settle(int level, long cost, long drained, long now) {
        long balance = credit + drained * SteamPowerCycle.CREDIT_PER_GU;
        if (balance < cost) {
            stop(now);
            return;
        }

        credit = balance - cost;
        changeLevel(level, now);
    }

    void stop(long now) {
        changeLevel(0, now);
        pressureLevel = 0;
    }

    private void changeLevel(int level, long now) {
        if (paidLevel == level) {
            return;
        }

        int delay = paidLevel == 0 || level == 0 ? SHIFT_DELAY / 2 : SHIFT_DELAY;
        nextUpshift = Math.max(now, nextUpshift) + delay;
        paidLevel = level;
    }
}
