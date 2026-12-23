package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Port;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.TreeSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeOutletFairness {
    private static final long BASE_GRACE_TICKS = 16;
    private static final long GRACE_TICKS_PER_COMPARTMENT = 4;

    final boolean passive;
    private final Region region;
    private final LinkedHashMap<GasStack, Service> services = new LinkedHashMap<>(4, 0.75f, true);
    private final long graceTicks;
    private @Nullable GasStack recentGas;
    private @Nullable Service recentService;

    PipeOutletFairness(Region region, boolean passive) {
        this.region = region;
        this.passive = passive;
        graceTicks = BASE_GRACE_TICKS + GRACE_TICKS_PER_COMPARTMENT * region.compartments();
    }

    Service service(GasStack gas, Seeds seeds, long now) {
        GasStack sample = recentGas;
        Service service = recentService;
        if (sample == null || service == null || !GasStack.isSameGasSameComponents(sample, gas)) {
            sample = gas.copyWithAmount(1);
            Service known = services.get(sample);
            if (known == null) {
                known = new Service();
                services.put(sample, known);
                seeds.pending.addLast(new Enrollment(known, sample));
            }

            service = known;
            recentGas = sample;
            recentService = service;
        }

        service.lastUse = now;
        Entry<GasStack, Service> oldest = services.firstEntry();
        if (oldest != null && oldest.getValue().isExpired(now)) {
            services.pollFirstEntry();
        }

        return service;
    }

    void withdraw(Object identity, GasStack gas) {
        if (gas.isEmpty()) {
            return;
        }

        Service service = findService(gas);
        if (service == null) {
            return;
        }

        service.withdraw(identity);
    }

    boolean hasLead(Object identity, GasStack gas) {
        if (passive) {
            return false;
        }

        Service service = findService(gas);
        return service != null && service.hasLead(identity);
    }

    @Nullable Service findService(GasStack gas) {
        GasStack sample = recentGas;
        if (sample != null && GasStack.isSameGasSameComponents(sample, gas)) {
            return recentService;
        }

        return services.get(gas.copyWithAmount(1));
    }

    static final class Seeds {
        private final ArrayDeque<Enrollment> pending = new ArrayDeque<>();

        int tick(int limit, long now) {
            int checked = 0;
            while (checked < limit && !pending.isEmpty()) {
                Enrollment enrollment = pending.removeFirst();
                checked++;
                if (!enrollment.advance(now)) {
                    continue;
                }

                pending.addLast(enrollment);
            }

            return checked;
        }
    }

    final class Service {
        private static final int WAIT_TICKS = 8;
        private static final int RECENT_RECEIPT_TICKS = 2;
        private static final int MAX_YIELD_TICKS = 12;
        private static final int EXPIRY_GRACE_MULTIPLIER = 2;

        private final Map<Object, Receiver> byIdentity = new IdentityHashMap<>();
        private final NavigableSet<Receiver> active;
        private long nextOrder;
        private long emptyWatermark;
        private long lastUse;

        private Service() {
            Comparator<Receiver> priority = passive ? Comparator.comparingLong(receiver -> receiver.lastReceipt) : Comparator.comparingLong(receiver -> receiver.confirmed);
            active = new TreeSet<>(priority.thenComparingLong(receiver -> receiver.order));
        }

        void enroll(Object identity, long now) {
            if (byIdentity.containsKey(identity)) {
                return;
            }

            long initial = passive ? 0 : watermark();
            Receiver receiver = new Receiver(identity, nextOrder++, initial, now);
            byIdentity.put(identity, receiver);
            active.add(receiver);
        }

        void withdraw(Object identity) {
            Receiver receiver = byIdentity.remove(identity);
            if (receiver == null) {
                return;
            }

            if (!passive) {
                emptyWatermark = watermark();
            }

            active.remove(receiver);
        }

        long allowance(Object identity, long now, long possible) {
            if (possible <= 0) {
                return 0;
            }

            enroll(identity, now);
            Receiver receiver = Objects.requireNonNull(byIdentity.get(identity), "A participating outlet must be registered.");
            Receiver waiting = active.getFirst();
            if (waiting == receiver) {
                return possible;
            }

            long idle = now - waiting.lastReceipt;
            if (idle > graceTicks) {
                withdraw(waiting.identity);
                if (passive) {
                    return possible;
                }
            }

            if (!passive) {
                long lead = receiver.confirmed - watermark();
                return Math.max(0, possible - lead);
            }

            if (idle < WAIT_TICKS) {
                return possible;
            }

            if (waiting.yieldUntil == 0 && receiver.received && now - receiver.lastReceipt <= RECENT_RECEIPT_TICKS) {
                waiting.yieldUntil = now + MAX_YIELD_TICKS;
            }

            if (now >= waiting.yieldUntil) {
                return possible;
            }

            return Math.max(0, possible - idle);
        }

        void confirm(Object identity, long now, long amount, boolean receiverSatisfied) {
            Receiver receiver = byIdentity.get(identity);
            if (receiver == null || amount <= 0) {
                return;
            }

            active.remove(receiver);
            if (passive) {
                receiver.received = true;
                receiver.yieldUntil = 0;
            }
            else {
                receiver.confirmed = Math.addExact(receiver.confirmed, amount);
            }

            receiver.lastReceipt = now;
            active.add(receiver);
            if (!receiverSatisfied) {
                return;
            }

            withdraw(identity);
        }

        private boolean isExpired(long now) {
            return now - lastUse > graceTicks * EXPIRY_GRACE_MULTIPLIER;
        }

        private boolean hasLead(Object identity) {
            Receiver receiver = byIdentity.get(identity);
            return receiver != null && receiver.confirmed > watermark();
        }

        private long watermark() {
            if (active.isEmpty()) {
                return emptyWatermark;
            }

            return active.getFirst().confirmed;
        }

        private static final class Receiver {
            private final Object identity;
            private final long order;
            private long confirmed;
            private long lastReceipt;
            private long yieldUntil;
            private boolean received;

            private Receiver(Object identity, long order, long confirmed, long now) {
                this.identity = identity;
                this.order = order;
                this.confirmed = confirmed;
                lastReceipt = now;
            }
        }
    }

    private final class Enrollment {
        private final Service service;
        private final GasStack gas;
        private int next;

        private Enrollment(Service service, GasStack gas) {
            this.service = service;
            this.gas = gas;
        }

        private boolean advance(long now) {
            if (!region.valid() || region.fairness != PipeOutletFairness.this || service.isExpired(now)) {
                return false;
            }

            List<Port> ports = region.ports();
            if (next >= ports.size()) {
                return false;
            }

            Port port = ports.get(next++);
            Object identity = port.edge().fairDemand(region, port.pipe(), gas);
            if (identity != null) {
                service.enroll(identity, now);
            }

            return next < ports.size();
        }
    }
}
