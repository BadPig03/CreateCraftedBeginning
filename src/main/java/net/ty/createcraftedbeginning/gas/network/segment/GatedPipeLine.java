package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.AxisDirection;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeOutletFairness.Service;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GatedPipeLine {
    private final List<Section> sections = new ArrayList<>();
    private final Set<PipePageRuntime> pages = new LinkedHashSet<>();
    private final boolean positive;
    private final PipeTank combined;
    private final GasPressureTransferEndpoint endpoint;
    private final boolean active;

    private boolean allowsIntake = true;
    private boolean allowsOutput = true;
    private long units;
    private long previous;
    private @Nullable Service inletService;

    private GatedPipeLine(LocalGasNode first, boolean positive) {
        this.positive = positive;
        long ceiling = GasPressureLimits.SAFE_PRESSURE_PA;
        double highestPressure = 0;
        GasStack kind = GasStack.EMPTY;
        LocalGasNode node = first;
        while (true) {
            Span span = node.span();
            GasTank part = span == null ? node.pageTank() : span.tank();
            GasStack stored = part.getGasStack();
            highestPressure = Math.max(highestPressure, GasPressure.pressureExact(stored.getAmount(), part.getVolume()));
            if (highestPressure > ceiling) {
                break;
            }

            if (kind.isEmpty()) {
                kind = stored;
            }
            else if (!stored.isEmpty() && !GasStack.isSameGasSameComponents(kind, stored)) {
                break;
            }

            pages.add(Objects.requireNonNull(node.owner));
            if (span != null) {
                pages.add(Objects.requireNonNull(span.first().owner));
                pages.add(Objects.requireNonNull(span.last().owner));
            }

            units += part.getVolume() / LocalGasExchange.HALF_PIPE_LITERS;
            previous += part.getStoredAmount();
            LocalGasNode far = farEnd(node, positive);
            GasTransferEdge edge = passage(far, positive);
            sections.add(new Section(part, units, previous, far));
            if (edge == null || !edge.passageAvailable()) {
                break;
            }

            LocalGasNode next = Objects.requireNonNull(edge.other(far));
            if (next.smartGate() != null && next.spans == null) {
                break;
            }

            if (edge.directional()) {
                long limit = edge.passageCeilingPa();
                if (limit != Long.MAX_VALUE && (highestPressure >= limit || next.pressure() >= limit)) {
                    break;
                }

                boolean intake = edge.permitsPassageFrom(far);
                if (intake ? !allowsIntake : !allowsOutput) {
                    break;
                }

                ceiling = Math.min(ceiling, limit);
                allowsIntake = intake;
                allowsOutput = !intake;
            }

            node = next;
        }

        combined = new PipeTank(units * LocalGasExchange.HALF_PIPE_LITERS, ceiling, this::distribute);
        combined.tryReplaceContents(kind.copyWithAmount(previous)).requireAccepted();
        endpoint = GasPressureTransferEndpoint.compartment(combined);
        active = true;
    }

    static @Nullable GatedPipeLine find(LocalGasNode node, @Nullable PipeEnd end) {
        if (node.owner == null || end == null || node.owner.storage.junction()) {
            return null;
        }

        boolean positive = end.face().getAxisDirection() == AxisDirection.NEGATIVE;
        LocalGasNode far = farEnd(node, positive);
        if (passage(far, positive) == null || far.smartGate() != null && far.spans == null) {
            return null;
        }

        GatedPipeLine line = new GatedPipeLine(node, positive);
        if (line.sections.size() < 2 || !line.canBalance()) {
            return null;
        }

        return line;
    }

    static @Nullable GasTransferEdge passage(LocalGasNode node, boolean positive) {
        if (positive) {
            return node.positivePassage;
        }

        return node.negativePassage;
    }

    static LocalGasNode farEnd(LocalGasNode node, boolean positive) {
        Span span = node.span();
        if (span == null) {
            return node;
        }

        if (positive) {
            return span.last();
        }

        return span.first();
    }

    static boolean opposesLocalPressure(boolean filling, double pressure, double local) {
        return filling && pressure < local || !filling && pressure > local;
    }

    boolean accepts(boolean input, GasStack gas) {
        if ((input ? !allowsIntake : !allowsOutput) || gas.isEmpty() || !combined.isEmpty() && !combined.matchesGas(gas)) {
            return false;
        }

        for (Section section : sections) {
            if (!section.far.accepts(gas)) {
                return false;
            }
        }

        return true;
    }

    double pressure() {
        return GasPressure.pressureExact(previous, combined.getVolume());
    }

    GasPressureTransferEndpoint endpoint() {
        return endpoint;
    }

    Set<PipePageRuntime> pages() {
        return pages;
    }

    boolean isBalanced() {
        for (Section section : sections) {
            if (section.before != prefix(previous, section.through)) {
                return false;
            }
        }

        return true;
    }

    boolean awaitsConnection() {
        LocalGasNode last = sections.getLast().far;
        PipePageRuntime page = last.owner;
        return page != null && (!page.storage.valve() || last.upperHalf == positive) && LocalGasExchange.portsUsed(last.edges, last) == 1 && page.awaitingNeighbor(positive);
    }

    boolean reaches(LocalGasNode node) {
        return node.contents() == sections.getLast().tank;
    }

    OutletWatch watchOutlet(GasTransferEdge outlet) {
        OutletWatch watch = new OutletWatch(outlet);
        for (int i = 1; i < sections.size(); i++) {
            sections.get(i).far.watchOutlet(positive, watch);
        }

        return watch;
    }

    long inletAllowance(long now, GasStack gas, long amount) {
        inletService = null;
        Section near = sections.get(sections.size() - 2);
        long crossing = amount + prefix(previous - amount, near.through) - near.before;
        if (crossing <= 0) {
            return amount;
        }

        LocalGasNode target = near.far;
        GasTransferEdge edge = Objects.requireNonNull(passage(target, positive));
        LocalGasNode source = Objects.requireNonNull(edge.other(target));
        Service service = edge.workQueue().inletService(source, target, gas);
        if (service == null || !edge.isFairOutlet(source)) {
            return amount;
        }

        inletService = service;
        long allowed = service.allowance(target.inventory.getCompartmentIdentity(), now, crossing);
        return Math.max(0, amount - (crossing - allowed));
    }

    void confirm(long now, GasStack gas, long nearAmount, boolean filling) {
        previous = combined.getStoredAmount();
        Section last = sections.getLast();
        long crossed = 0;
        long total = 0;
        for (Section section : sections) {
            total += section.tank.getStoredAmount();
            long delta = total - section.before;
            section.before = total;
            if (section == last) {
                if (nearAmount > 0 && delta != 0 && crossed == 0) {
                    last.wakeEndpoint();
                }

                return;
            }

            LocalGasNode far = section.far;
            GasTransferEdge edge = Objects.requireNonNull(passage(far, positive));
            crossed = (filling ? nearAmount : -nearAmount) - delta;
            LocalGasNode outlet = crossed > 0 ? Objects.requireNonNull(edge.other(far)) : far;
            if (!filling && crossed < 0 && inletService != null && section == sections.get(sections.size() - 2)) {
                inletService.confirm(far.inventory.getCompartmentIdentity(), now, -crossed, false);
            }

            edge.recordDelivery(now, outlet, gas, Math.abs(crossed));
        }
    }

    private boolean canBalance() {
        for (Section section : sections) {
            GasTransferEdge edge = passage(section.far, positive);
            if (edge == null || !edge.directional() || section == sections.getLast()) {
                continue;
            }

            long balanced = prefix(previous, section.through);
            if (allowsIntake && section.before < balanced || allowsOutput && section.before > balanced) {
                return false;
            }
        }

        return true;
    }

    private long prefix(long amount, long through) {
        long totalUnits = units;
        if (positive) {
            return StraightPipeSpans.proportionalPrefix(amount, through, totalUnits);
        }

        return amount - StraightPipeSpans.proportionalPrefix(amount, totalUnits - through, totalUnits);
    }

    private void distribute() {
        if (!active) {
            return;
        }

        GasStack gas = combined.getGasStack();
        long amount = gas.getAmount();
        long last = 0;
        for (Section section : sections) {
            long next = amount == previous ? section.before : prefix(amount, section.through);
            section.tank.tryReplaceContents(gas.copyWithAmount(next - last)).requireAccepted();
            last = next;
        }
    }

    static final class OutletWatch {
        private @Nullable GasTransferEdge outlet;

        private OutletWatch(GasTransferEdge outlet) {
            this.outlet = outlet;
        }

        void cancel() {
            outlet = null;
        }

        void wake() {
            GasTransferEdge edge = outlet;
            if (edge == null) {
                return;
            }

            outlet = null;
            edge.wake();
        }
    }

    private static final class Section {
        private final GasTank tank;
        private final long through;
        private final LocalGasNode far;
        private long before;

        private Section(GasTank tank, long through, long before, LocalGasNode far) {
            this.tank = tank;
            this.through = through;
            this.before = before;
            this.far = far;
        }

        private void wakeEndpoint() {
            for (ScheduledEdge edge : far.edges) {
                boolean supportsLine = edge instanceof GasTransferEdge transfer && (transfer.supportsJointLine() || transfer.supportsBendLine())
                    || edge instanceof GasBoundaryEdge boundary && boundary.isOpenPipeMouth();
                if (!supportsLine) {
                    continue;
                }

                edge.wake();
            }
        }
    }
}
