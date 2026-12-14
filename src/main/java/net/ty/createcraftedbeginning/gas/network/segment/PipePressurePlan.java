package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.math.BigInteger;
import java.util.List;
import java.util.function.DoubleToLongFunction;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePressurePlan {
    private static final long HARD_LIMIT = GasPressureLimits.HARD_PRESSURE_PA;
    private final Stock source;
    private final Stock target;
    private final List<Contact> contacts;
    private final DoubleToLongFunction sinkLimit;
    private final boolean[] assisted;
    private final Pressure[] before;
    private final Pressure[] first;
    private final long[] minimum;
    private final boolean[] limited;
    private boolean relay;

    PipePressurePlan(Stock source, Stock target, List<Contact> contacts, DoubleToLongFunction sinkLimit) {
        this.source = source;
        this.target = target;
        this.contacts = contacts;
        this.sinkLimit = sinkLimit;
        int count = contacts.size();
        assisted = new boolean[count];
        before = new Pressure[count + 1];
        first = new Pressure[count + 1];
        minimum = new long[count + 1];
        limited = new boolean[count + 1];
    }

    @Nullable Quote quote() {
        if (source.available() <= 0 || source.fixed() && source.maximumPa <= 0) {
            return null;
        }

        before[0] = source.pressure(0);
        first[0] = source.pressure(-1);
        minimum[0] = source.fixed() ? source.maximumPa : 0;
        limited[0] = !source.fixed() || !target.fixed();
        int next = 0;
        Quote best = null;
        while (next >= 0) {
            if (next == contacts.size()) {
                if (!target.fixed() && target.canRelay(first[next].boost(0, target.maximumPa))) {
                    relay = true;
                }

                Quote candidate = evaluate();
                if (candidate != null && (best == null || candidate.amount > best.amount)) {
                    best = candidate;
                }
            }
            else {
                Contact link = contacts.get(next);
                boolean powered = assisted[next] || !link.natural;
                long rise = powered ? link.rise : 0;
                Stock pipe = link.pipe;
                long ceiling = link.limit();
                Pressure supplied = before[next].boost(rise, ceiling);
                Pressure remaining = first[next].boost(rise, ceiling);
                if (pipe == null || pipe.canRelay(remaining)) {
                    before[next + 1] = supplied;
                    first[next + 1] = remaining;
                    minimum[next + 1] = Math.min(ceiling, minimum[next] + rise);
                    limited[next + 1] = limited[next] || powered && link.rated < Long.MAX_VALUE;
                    next++;
                    continue;
                }
            }

            while (next >= 0) {
                if (next < contacts.size()) {
                    Contact link = contacts.get(next);
                    if (!assisted[next] && link.natural && link.rise > 0 && (minimum[next] < link.limit() || !limited[next])) {
                        assisted[next] = true;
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

    private @Nullable Quote evaluate() {
        if (target.room() <= 0) {
            return null;
        }

        int count = contacts.size();
        Pressure delivery = before[count];
        if (delivery.compareTo(target.pressure(0)) <= 0 && !exceedsHardBackpressure()) {
            return null;
        }

        Pressure demand = target.pressure(1);
        if (first[count].compareTo(demand) < 0 || !target.accepts(demand)) {
            return null;
        }

        long limit = sinkLimit.applyAsLong(delivery.asDouble());
        long rated = Long.MAX_VALUE;
        long remaining = Long.MAX_VALUE;
        int reserve = -1;
        for (int i = count - 1; i >= 0; i--) {
            Contact contact = contacts.get(i);
            Stock pipe = contact.pipe;
            if (pipe != null && pipe.pressure(0).compareTo(demand) < 0 && pipe.pressure(1).compareTo(before[i + 1]) <= 0) {
                reserve = i;
            }

            if (contact.natural && !assisted[i]) {
                continue;
            }

            rated = Math.min(rated, contact.rated);
            remaining = Math.min(remaining, contact.remaining);
            demand = demand.subtract(contact.rise);
        }

        if (limit <= 0 || source.fixed() && target.fixed() && rated == Long.MAX_VALUE && limit == Long.MAX_VALUE) {
            return null;
        }

        if (reserve >= 0) {
            Quote joint = quoteWithReserve(reserve, delivery.whole, remaining);
            if (joint != null) {
                return joint;
            }
        }

        long high = Math.min(Math.min(source.available(), target.room()), Math.min(limit, remaining));
        long low = Math.min(1, high);
        while (low < high) {
            long amount = high - (high - low) / 2;
            if (supports(amount, -1)) {
                low = amount;
            }
            else {
                high = amount - 1;
            }
        }

        return new Quote(low, delivery.whole, -1, 0);
    }

    private boolean exceedsHardBackpressure() {
        int last = contacts.size() - 1;
        Contact exhaust = contacts.getLast();
        if (source.fixed() || !target.fixed() || target.maximumPa != HARD_LIMIT || !exhaust.natural || !assisted[last]) {
            return false;
        }

        for (int i = 0; i < last; i++) {
            if (!contacts.get(i).natural || assisted[i]) {
                return false;
            }
        }

        Pressure inlet = before[last];
        long threshold = HARD_LIMIT - Math.min(exhaust.rise, HARD_LIMIT);
        return inlet.whole > threshold || inlet.whole == threshold && inlet.fraction > 0;
    }

    private @Nullable Quote quoteWithReserve(int reserve, long pressurePa, long remaining) {
        if (source.available() < 2) {
            return null;
        }

        long amount = remaining > 0 ? 1 : 0;
        for (int i = 0; i <= reserve; i++) {
            Contact contact = contacts.get(i);
            if (contact.natural && !assisted[i]) {
                continue;
            }

            if (contact.rated < 2) {
                return null;
            }

            if (contact.remaining >= 2) {
                continue;
            }

            amount = 0;
        }

        if (!supports(1, reserve)) {
            return null;
        }

        return new Quote(amount, pressurePa, reserve, before[reserve + 1].whole);
    }

    private boolean supports(long amount, int reserve) {
        Pressure pressure = source.pressure(reserve < 0 ? -amount : -2);
        for (int i = 0; i < contacts.size(); i++) {
            Contact link = contacts.get(i);
            Stock pipe = link.pipe;
            pressure = pressure.boost(assisted[i] || !link.natural ? link.rise : 0, link.limit());
            if (pipe != null && (i == reserve || pipe.amount > 0) && pipe.pressure(i == reserve ? 0 : -1).compareTo(pressure) >= 0) {
                return false;
            }
        }

        Pressure demand = target.pressure(amount);
        return target.accepts(demand) && pressure.compareTo(demand) >= 0;
    }

    record Quote(long amount, long pressurePa, int reserve, long reservePressurePa) {
    }

    record Contact(long rise, long ceiling, long rated, long remaining, boolean natural, @Nullable Stock pipe) {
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
