package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingBendRoute.Leg;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BendFlow {
    private final List<Leg> legs;
    private final int outlet;
    private final long[] amount;
    private final long[] capacity;
    private final int[] ready;
    private final boolean[] queued;
    private final boolean[] pending;
    private final boolean[] stalled;
    private final int[] order;
    private int size;
    private GasStack gas = GasStack.EMPTY;

    BendFlow(List<Leg> legs, long ceiling) {
        this.legs = legs;
        outlet = legs.size();
        amount = new long[outlet];
        capacity = new long[outlet];
        ready = new int[outlet + 1];
        queued = new boolean[outlet + 1];
        pending = new boolean[outlet + 1];
        stalled = new boolean[outlet + 1];
        order = new int[outlet + 1];
        for (int i = 0; i < outlet; i++) {
            capacity[i] = GasPressure.amount(legs.get(i).volume(), ceiling);
        }
    }

    private static long equalize(long supply, long left, long stored, long right) {
        long remaining = BoundedMath.saturatedMultiplyDivideCeilNonNegative(BoundedMath.saturatedAdd(supply, stored), left, left + right);
        return Math.max(0, supply - remaining);
    }

    void reset() {
        gas = GasStack.EMPTY;
    }

    int[] order() {
        return order;
    }

    long advance(GasStack kind, GasPressureTransferEndpoint target, double pressure) {
        boolean fixed = target.getPressureModel() == PressureModel.FIXED;
        if (gas.isEmpty() || !GasStack.isSameGasSameComponents(gas, kind)) {
            gas = kind;
            size = 0;
            Arrays.fill(queued, false);
            Arrays.fill(pending, false);
            long stored = fixed ? 0 : target.getStoredAmount();
            long liters = fixed ? 0 : target.getVolume();
            for (int i = 0; i < outlet; i++) {
                long volume = legs.get(i).volume();
                amount[i] = fixed ? (long) GasPressure.amount(volume, pressure) : BoundedMath.saturatedMultiplyDivideNonNegative(stored, volume, liters);
            }

            wake(0);
        }

        int active = prepare();
        long delivery = 0;
        for (int i = 0; i < active; i++) {
            int edge = order[i];
            pending[edge] = false;
            long moved;
            if (edge == 0) {
                moved = capacity[0] - amount[0];
            }
            else if (edge == outlet) {
                long volume = legs.getLast().volume();
                moved = fixed ? Math.max(0, amount[edge - 1] - (long) Math.ceil(GasPressure.amount(volume, pressure)))
                    : equalize(amount[edge - 1], volume, target.getStoredAmount(), target.getVolume());
            }
            else {
                moved = between(edge);
            }

            if (moved == 0) {
                stalled[edge] = true;
                continue;
            }

            if (edge > 0) {
                amount[edge - 1] -= moved;
            }

            if (edge < outlet) {
                amount[edge] += moved;
            }
            else {
                delivery = moved;
            }

            if (edge < outlet && legs.get(edge).elbow()) {
                wake(edge);
                wake(edge - 1);
            }
            else {
                wake(edge - 1);
                wake(edge);
            }
        }

        for (int i = 0; i < outlet; i++) {
            if (amount[i] == capacity[i]) {
                continue;
            }

            if (i > 0 && stalled[i] && between(i) == 0) {
                amount[i]++;
                wake(i);
                wake(i - 1);
            }

            return delivery;
        }

        if (!fixed && stalled[outlet]) {
            offer(outlet);
            return 1;
        }

        return delivery;
    }

    boolean hasWork() {
        return size > 0;
    }

    void unfilled(long missing) {
        amount[outlet - 1] = Math.min(capacity[outlet - 1], amount[outlet - 1] + missing);
        wake(outlet - 1);
    }

    private long between(int edge) {
        return equalize(amount[edge - 1], legs.get(edge - 1).volume(), amount[edge], legs.get(edge).volume());
    }

    private int prepare() {
        Arrays.fill(stalled, false);
        int count = 0;
        for (int i = 0; i < size; i++) {
            int edge = ready[i];
            if (pending[edge]) {
                continue;
            }

            pending[edge] = true;
            order[count++] = edge;
            if (edge == 0 || edge == outlet) {
                continue;
            }

            int bend = legs.get(edge).elbow() ? edge : edge - 1;
            int peer = edge == bend ? edge + 1 : edge - 1;
            if (peer <= 0 || peer >= outlet || !queued[peer] || pending[peer] || peer != bend && legs.get(peer).elbow()) {
                continue;
            }

            pending[peer] = true;
            order[count++] = peer;
        }

        int active = count;
        for (int i = 0; i <= outlet; i++) {
            if (pending[i]) {
                continue;
            }

            order[count++] = i;
        }

        size = 0;
        Arrays.fill(queued, false);
        return active;
    }

    private void wake(int leg) {
        if (leg < 0 || leg >= outlet) {
            return;
        }

        if (legs.get(leg).elbow() || leg == outlet - 1) {
            offer(leg + 1);
            offer(leg);
            return;
        }

        offer(leg);
        offer(leg + 1);
    }

    private void offer(int edge) {
        if (pending[edge] || queued[edge]) {
            return;
        }

        queued[edge] = true;
        ready[size++] = edge;
    }
}
