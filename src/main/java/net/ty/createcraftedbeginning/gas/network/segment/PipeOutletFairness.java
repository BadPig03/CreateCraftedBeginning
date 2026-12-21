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

    private final Region region;
    private final LinkedHashMap<GasStack, Service> services = new LinkedHashMap<>(4, 0.75f, true);
    private final long graceTicks;
    private @Nullable GasStack recentGas;
    private @Nullable Service recentService;

    PipeOutletFairness(Region region) {
        this.region = region;
        graceTicks = BASE_GRACE_TICKS + GRACE_TICKS_PER_COMPARTMENT * region.compartments();
    }

    Service service(GasStack gas, Seeds seeds, long now) {
        GasStack sample = recentGas;
        Service service = recentService;
        if (sample == null || service == null || !GasStack.isSameGasSameComponents(sample, gas)) {
            sample = gas.copyWithAmount(1);
            Service known = services.get(sample);
            if (known == null) {
                known = new Service(graceTicks);
                services.put(sample, known);
                seeds.pending.addLast(new Enrollment(region, known, sample));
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
        Service service = findService(gas);
        return service != null && service.hasLead(identity);
    }

    private @Nullable Service findService(GasStack gas) {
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

    static final class Service {
        private static final int EXPIRY_GRACE_MULTIPLIER = 2;

        private final long graceTicks;
        private final Map<Object, Receiver> byIdentity = new IdentityHashMap<>();
        private final NavigableSet<Receiver> active = new TreeSet<>(Comparator.comparingLong((Receiver receiver) -> receiver.confirmed).thenComparingLong(receiver -> receiver.order));
        private long nextOrder;
        private long emptyWatermark;
        private long lastUse;

        private Service(long graceTicks) {
            this.graceTicks = graceTicks;
        }

        void enroll(Object identity, long now) {
            if (byIdentity.containsKey(identity)) {
                return;
            }

            Receiver receiver = new Receiver(identity, nextOrder++, watermark(), now);
            byIdentity.put(identity, receiver);
            active.add(receiver);
        }

        void withdraw(Object identity) {
            Receiver receiver = byIdentity.remove(identity);
            if (receiver == null) {
                return;
            }

            emptyWatermark = watermark();
            active.remove(receiver);
        }

        long allowance(Object identity, long now, long possible) {
            if (possible <= 0) {
                return 0;
            }

            enroll(identity, now);
            Receiver receiver = Objects.requireNonNull(byIdentity.get(identity), "A participating outlet must be registered.");
            Receiver waiting = active.getFirst();
            if (waiting != receiver && now - waiting.lastReceipt > graceTicks) {
                withdraw(waiting.identity);
            }

            long lead = receiver.confirmed - watermark();
            return Math.max(0, possible - lead);
        }

        void confirm(Object identity, long now, long amount, boolean receiverSatisfied) {
            Receiver receiver = byIdentity.get(identity);
            if (receiver == null || amount <= 0) {
                return;
            }

            active.remove(receiver);
            receiver.confirmed = Math.addExact(receiver.confirmed, amount);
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

            private Receiver(Object identity, long order, long confirmed, long now) {
                this.identity = identity;
                this.order = order;
                this.confirmed = confirmed;
                lastReceipt = now;
            }
        }
    }

    private static final class Enrollment {
        private final Region region;
        private final Service service;
        private final GasStack gas;
        private int next;

        private Enrollment(Region region, Service service, GasStack gas) {
            this.region = region;
            this.service = service;
            this.gas = gas;
        }

        private boolean advance(long now) {
            if (!region.valid() || service.isExpired(now)) {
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
