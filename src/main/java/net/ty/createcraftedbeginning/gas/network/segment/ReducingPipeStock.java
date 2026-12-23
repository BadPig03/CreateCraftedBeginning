package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ReducingPipeStock {
    private final List<Section> sections = new ArrayList<>();
    private final boolean positive;
    private final int start;
    private long volume;
    private long stored;

    ReducingPipeStock(boolean positive) {
        this(positive, 0);
    }

    ReducingPipeStock(boolean positive, int start) {
        this.positive = positive;
        this.start = start;
    }

    boolean include(GasTank tank, long ceiling, GasStack gas) {
        long amount = tank.getStoredAmount();
        long liters = tank.getVolume();
        long capacity = GasPressure.amount(liters, ceiling);
        if (amount > capacity || !tank.isEmpty() && !GasStack.isSameGasSameComponents(tank.getGasStack(), gas)) {
            return false;
        }

        volume += liters;
        stored += amount;
        sections.add(new Section(tank, ceiling, capacity, volume, stored));
        return true;
    }

    long workingAmount() {
        return GasPressure.amount(volume, sections.getLast().ceiling);
    }

    boolean outletFull() {
        Section last = sections.getLast();
        return last.tank.getStoredAmount() == last.capacity && stored >= workingAmount();
    }

    long amount() {
        return stored;
    }

    long intake(GasPressureTransferEndpoint source, double pressure) {
        if (source.getPressureModel() == PressureModel.FIXED) {
            long capacity = 0;
            for (int count = sections.size(), i = 0; i < count; i++) {
                Section section = sections.get(i);
                capacity += GasPressure.amount(section.tank.getVolume(), GasPressure.floor(Math.min(pressure, section.ceiling)));
            }

            return Math.max(0, capacity - stored);
        }

        return intake(source.getStoredAmount(), source.getVolume());
    }

    long intake(long available, long sourceVolume) {
        long remaining = BoundedMath.saturatedAdd(available, stored);
        long totalVolume = sourceVolume + volume;
        for (int i = sections.size() - 1; i >= 0; i--) {
            Section section = sections.get(i);
            if (GasPressure.pressureExact(remaining, totalVolume) < section.ceiling) {
                break;
            }

            remaining -= section.capacity;
            totalVolume -= section.tank.getVolume();
        }

        long keep = BoundedMath.saturatedMultiplyDivideCeilNonNegative(remaining, sourceVolume, totalVolume);
        return Math.max(0, available - keep);
    }

    boolean forward(long change) {
        distribute(stored + change);
        long supplied = Math.max(0, change);
        for (int count = sections.size(), i = 0; i < count; i++) {
            Section section = sections.get(i);
            if (section.after > section.before + supplied) {
                return false;
            }
        }

        return true;
    }

    GasPressureTransferEndpoint endpoint(GasStack gas, long visible) {
        return new Exchange(gas, visible).port;
    }

    void publish(List<Link> links, long now, GasStack gas, long change) {
        stored += change;
        long supplied = Math.max(0, change);
        Throwable failure = null;
        for (int i = 0; i < sections.size(); i++) {
            Section section = sections.get(i);
            long crossed = supplied + section.before - section.after;
            section.before = section.after;
            if (crossed <= 0 || i + 1 == sections.size()) {
                continue;
            }

            Link link = links.get(start + i + 1);
            try {
                ((GasTransferEdge) link.edge()).recordDelivery(now, Objects.requireNonNull(link.to()), gas, crossed);
            }
            catch (RuntimeException | Error problem) {
                failure = ScheduledEdge.retainFailure(failure, problem);
            }
        }

        ScheduledEdge.throwIfFailed(failure);
    }

    private void distribute(long amount) {
        long free = volume;
        int count = sections.size();
        while (count > 0) {
            Section last = sections.get(count - 1);
            if (GasPressure.pressureExact(amount, free) < last.ceiling) {
                break;
            }

            last.after = amount;
            amount -= last.capacity;
            free -= last.tank.getVolume();
            count--;
        }

        for (int i = 0; i < count; i++) {
            Section section = sections.get(i);
            long through = positive ? section.through : free - section.through;
            long prefix = StraightPipeSpans.proportionalPrefix(amount, through / LocalGasExchange.HALF_PIPE_LITERS, free / LocalGasExchange.HALF_PIPE_LITERS);
            section.after = positive ? prefix : amount - prefix;
        }
    }

    private final class Exchange {
        private final GasStack gas;
        private final long visible;
        private final PipeTank tank = new PipeTank(volume, this::update);
        private final GasPressureTransferEndpoint port;
        private final boolean active;

        private Exchange(GasStack gas, long visible) {
            this.gas = gas;
            this.visible = visible;
            tank.tryReplaceContents(gas.copyWithAmount(visible)).requireAccepted();
            port = GasPressureTransferEndpoint.compartment(tank);
            active = true;
        }

        private void update() {
            if (!active) {
                return;
            }

            long change = tank.getStoredAmount() - visible;
            if (change == 0) {
                for (Section section : sections) {
                    section.after = section.before;
                }
            }
            else {
                distribute(stored + change);
            }

            long previous = 0;
            for (Section section : sections) {
                long amount = section.after - previous;
                previous = section.after;
                if (section.tank.getStoredAmount() == amount) {
                    continue;
                }

                section.tank.tryReplaceContents(gas.copyWithAmount(amount)).requireAccepted();
            }
        }
    }

    private static final class Section {
        private final GasTank tank;
        private final long ceiling;
        private final long capacity;
        private final long through;
        private long before;
        private long after;

        private Section(GasTank tank, long ceiling, long capacity, long through, long before) {
            this.tank = tank;
            this.ceiling = ceiling;
            this.capacity = capacity;
            this.through = through;
            this.before = before;
        }
    }
}
