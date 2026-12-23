package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleToLongFunction;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePressurePlan {
    private static final long HARD_LIMIT = GasPressureLimits.HARD_PRESSURE_PA;
    private final Stock source;
    private final Stock target;
    private final List<Contact> contacts;
    private final OutletBudget budget;
    private final boolean[] assisted;
    private final Prefix[] prefixes;
    private boolean relay;

    PipePressurePlan(Stock source, Stock target, List<Contact> contacts, OutletBudget budget) {
        this.source = source;
        this.target = target;
        this.contacts = contacts;
        this.budget = budget;
        int count = contacts.size();
        assisted = new boolean[count];
        prefixes = new Prefix[count + 1];
    }

    @Nullable Quote quote() {
        long available = source.available();
        if (available <= 0 || source.fixed() && source.maximumPa <= 0) {
            return null;
        }

        int count = contacts.size();
        long limit = Math.min(available, target.room());
        boolean bounded = !source.fixed() || !target.fixed();
        prefixes[0] = new Prefix(0, source.pressure(0), source.pressure(-1), source.fixed() ? source.maximumPa : 0, null, Long.MAX_VALUE, Long.MAX_VALUE, -1, 0);
        List<Reserve> history = new ArrayList<>();
        Set<Prefix> visited = null;
        Quote best = null;
        int next = 0;
        while (next >= 0) {
            Prefix prefix = prefixes[next];
            if (next == count) {
                if (!target.fixed() && target.canRelay(prefix.first.boost(0, target.maximumPa))) {
                    relay = true;
                    if (limit <= 0) {
                        return null;
                    }
                }

                if (limit > 0) {
                    Quote candidate = evaluate(prefix, limit, history);
                    if (candidate != null && (best == null || candidate.amount > best.amount)) {
                        best = candidate;
                    }
                }
            }
            else {
                Contact link = contacts.get(next);
                Prefix step = prefix.advance(link, assisted[next] || !link.natural, history);
                if (step != null && (step.depth == count || visited == null || visited.add(step))) {
                    next++;
                    prefixes[next] = step;
                    continue;
                }
            }

            while (next >= 0) {
                if (next < count) {
                    Contact link = contacts.get(next);
                    boolean terminal = next + 1 == count;
                    if (!assisted[next] && prefixes[next].canBoost(link, terminal, bounded)) {
                        assisted[next] = true;
                        if (visited == null && !terminal) {
                            visited = new HashSet<>();
                        }

                        break;
                    }

                    assisted[next] = false;
                }

                next--;
            }
        }

        return best;
    }

    boolean canRelay() {
        return relay;
    }

    private @Nullable Quote evaluate(Prefix prefix, long limit, List<Reserve> history) {
        Pressure delivery = prefix.before;
        if (drivingPressure(delivery).compareTo(target.pressure(0)) <= 0) {
            return null;
        }

        Pressure demand = target.pressure(1);
        if (prefix.first.compareTo(demand) < 0 || !target.accepts(demand)) {
            return null;
        }

        long capacity = budget.capacity.applyAsLong(delivery.asDouble());
        long rated = Math.min(capacity, prefix.rated);
        long remaining = Math.min(prefix.remaining, Math.max(0, capacity - budget.charged));
        if (rated <= 0 || source.fixed() && target.fixed() && rated == Long.MAX_VALUE) {
            return null;
        }

        Reserve reserve = prefix.reserveFor(demand, history);
        if (reserve != null && source.available() >= 2) {
            Prefix inlet = prefixes[reserve.index + 1];
            Pressure afterTwo = source.pressure(-2);
            if (inlet.rated >= 2 && prefix.supports(afterTwo, demand) && afterTwo.boost(inlet.minimum, HARD_LIMIT).compareTo(reserve.pressure) > 0) {
                long amount = remaining > 0 && inlet.remaining >= 2 ? 1 : 0;
                return new Quote(amount, delivery.whole, reserve.index, inlet.before.whole);
            }
        }

        long high = Math.min(limit, remaining);
        long low = Math.min(1, high);
        while (low < high) {
            long amount = high - (high - low) / 2;
            Pressure required = target.pressure(amount);
            if (target.accepts(required) && prefix.supports(source.pressure(-amount), required)) {
                low = amount;
            }
            else {
                high = amount - 1;
            }
        }

        return new Quote(low, delivery.whole, -1, 0);
    }

    private Pressure drivingPressure(Pressure delivery) {
        int last = contacts.size() - 1;
        if (!target.fixed() || delivery.whole < HARD_LIMIT) {
            return delivery;
        }

        for (Contact contact : contacts) {
            if (!contact.natural && !contact.pump) {
                return delivery;
            }
        }

        while (last > 0 && contacts.get(last).rise == 0 && contacts.get(last - 1).pipe == null) {
            last--;
        }

        Contact stage = contacts.get(last);
        if (stage.pump || !source.fixed() && assisted[last]) {
            return prefixes[last].before.boost(stage.rise, Long.MAX_VALUE);
        }

        return delivery;
    }

    record OutletBudget(DoubleToLongFunction capacity, long charged) {
    }

    record Quote(long amount, long pressurePa, int reserve, long reservePressurePa) {
    }

    record Contact(long rise, long ceiling, long rated, long remaining, boolean natural, @Nullable Stock pipe, boolean pump) {
        Contact(long rise, long ceiling, long rated, long remaining, boolean natural, @Nullable Stock pipe) {
            this(rise, ceiling, rated, remaining, natural, pipe, false);
        }

        private long limit() {
            if (pipe == null) {
                return ceiling;
            }

            return Math.min(pipe.maximumPa, ceiling);
        }
    }

    record Stock(long amount, long volume, long capacity, long maximumPa) {
        static boolean canRelay(long amount, long volume, long pressurePa) {
            long floor = GasPressure.amount(volume, pressurePa);
            return amount == floor || amount > floor && amount == GasPressure.minimumAmountForPressure(volume, pressurePa);
        }

        boolean fixed() {
            return volume == 0;
        }

        long available() {
            if (fixed()) {
                return Long.MAX_VALUE;
            }

            return amount;
        }

        long room() {
            if (fixed()) {
                return Long.MAX_VALUE;
            }

            return capacity - amount;
        }

        private boolean accepts(Pressure demand) {
            return demand.whole < maximumPa || demand.whole == maximumPa && demand.fraction == 0;
        }

        private boolean canRelay(Pressure supplied) {
            if (supplied.fraction == 0) {
                return canRelay(amount, volume, supplied.whole);
            }

            return (amount == 0 || pressure(-1).compareTo(supplied) < 0)
                && (amount == Long.MAX_VALUE || pressure(1).compareTo(supplied) > 0);
        }

        private Pressure pressure(long change) {
            if (fixed()) {
                return new Pressure(maximumPa, 0, 1);
            }

            long units = amount + change;
            long reference = GasPressure.REFERENCE_PRESSURE_PA;
            if (units <= Long.MAX_VALUE / reference) {
                long scaled = units * reference;
                return new Pressure(scaled / volume, scaled % volume, volume);
            }

            BigInteger[] ratio = BigInteger.valueOf(units).multiply(BigInteger.valueOf(reference)).divideAndRemainder(BigInteger.valueOf(volume));
            return new Pressure(ratio[0].min(BigInteger.valueOf(HARD_LIMIT + 1)).longValueExact(), ratio[1].longValueExact(), volume);
        }
    }

    private record Prefix(int depth, Pressure before, Pressure first, long minimum, @Nullable Pressure sourceFloor, long rated, long remaining,
                          int lastReserve, long downstreamRise) {
        private boolean canBoost(Contact link, boolean terminal, boolean bounded) {
            if (!link.natural || link.rise <= 0) {
                return false;
            }

            if (!bounded && rated == Long.MAX_VALUE) {
                return true;
            }

            long ceiling = link.limit();
            return minimum < ceiling && (terminal || lastReserve >= 0 || before.whole < ceiling || sourceFloor == null || sourceFloor.whole < ceiling - minimum);
        }

        private @Nullable Prefix advance(Contact link, boolean powered, List<Reserve> history) {
            long rise = powered ? link.rise : 0;
            long ceiling = link.limit();
            Pressure afterOne = first.boost(rise, ceiling);
            Stock pipe = link.pipe;
            if (pipe != null && !pipe.canRelay(afterOne)) {
                return null;
            }

            Pressure supplied = before.boost(rise, ceiling);
            long base = Math.min(ceiling, minimum + rise);
            Pressure required = sourceFloor;
            if (pipe != null && pipe.amount > 0) {
                Pressure threshold = pipe.pressure(-1);
                if (threshold.whole >= base) {
                    Pressure bound = threshold.subtract(base);
                    if (required == null || bound.compareTo(required) > 0) {
                        required = bound;
                    }
                }
            }

            int pending = lastReserve;
            long added = pending < 0 ? 0 : downstreamRise + rise;
            if (added >= HARD_LIMIT) {
                pending = -1;
                added = 0;
            }

            if (pipe != null && supplied.compareTo(afterOne) > 0 && pipe.pressure(1).compareTo(supplied) <= 0) {
                history.add(new Reserve(depth, pipe.pressure(0), pending, added));
                pending = history.size() - 1;
                added = 0;
            }

            long rate = powered ? Math.min(rated, link.rated) : rated;
            long available = powered ? Math.min(remaining, link.remaining) : remaining;
            return new Prefix(depth + 1, supplied, afterOne, base, required, rate, available, pending, added);
        }

        private boolean supports(Pressure sourcePressure, Pressure demand) {
            return (sourceFloor == null || sourcePressure.compareTo(sourceFloor) > 0) && before.compareTo(demand) >= 0 && sourcePressure.boost(minimum, HARD_LIMIT).compareTo(demand) >= 0;
        }

        private @Nullable Reserve reserveFor(Pressure demand, List<Reserve> history) {
            Reserve result = null;
            long rise = downstreamRise;
            int current = lastReserve;
            while (current >= 0) {
                Reserve candidate = history.get(current);
                current = candidate.previous;
                demand = demand.subtract(rise);
                rise = candidate.previousRise;
                if (candidate.pressure.compareTo(demand) >= 0) {
                    continue;
                }

                result = candidate;
            }

            return result;
        }
    }

    private record Reserve(int index, Pressure pressure, int previous, long previousRise) {
    }

    private record Pressure(long whole, long fraction, long scale) implements Comparable<Pressure> {
        @Override
        public int compareTo(Pressure other) {
            int order = Long.compare(whole, other.whole);
            if (order != 0) {
                return order;
            }

            long high = Math.multiplyHigh(fraction, other.scale);
            long otherHigh = Math.multiplyHigh(other.fraction, scale);
            if (high != otherHigh) {
                return Long.compare(high, otherHigh);
            }

            return Long.compareUnsigned(fraction * other.scale, other.fraction * scale);
        }

        private double asDouble() {
            return whole + (double) fraction / scale;
        }

        private Pressure boost(long rise, long ceiling) {
            if (whole >= ceiling - rise) {
                return new Pressure(ceiling, 0, 1);
            }

            if (rise == 0) {
                return this;
            }

            return new Pressure(whole + rise, fraction, scale);
        }

        private Pressure subtract(long rise) {
            if (whole < rise) {
                return new Pressure(0, 0, 1);
            }

            return new Pressure(whole - rise, fraction, scale);
        }
    }
}
