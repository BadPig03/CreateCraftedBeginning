package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasTransferRollback;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StraightPipeSpans {
    private final Map<Line, NavigableMap<Integer, Span>> lines = new HashMap<>();
    private final LinkedHashSet<SeamCut> pendingCuts = new LinkedHashSet<>();

    private static long share(long amount, int cells, int offset, int length) {
        return amount / cells * length + Math.clamp(amount % cells - offset, 0, length);
    }

    private static Span createSpan(Line line, LocalGasNode first, LocalGasNode last, int firstStart, GasStack gas) {
        int lastNodeStart = line.coordinate(last);
        int cells = lastNodeStart - firstStart + last.cells();
        PipePageStorage storage = requirePageStorage(first);
        GasTank tank = new GasTank((long) cells * LocalGasExchange.LITERS_PER_PIPE, GasPressureLimits.SAFE_PRESSURE_PA) {
            @Override
            protected void onStateChanged() {
                storage.markLedgerDirty();
            }
        };
        tank.tryReplaceContents(gas).requireAccepted();
        return new Span(first, last, cells, lastNodeStart, tank, GasPressureTransferEndpoint.compartment(tank));
    }

    private static void replacePageInventories(@Nullable GasTank first, GasStack firstGas, @Nullable GasTank second, GasStack secondGas) {
        GasTransferSnapshot firstBefore = first == null ? null : first.captureTransferSnapshot();
        GasTransferSnapshot secondBefore = second == null ? null : second.captureTransferSnapshot();
        boolean writingSecond = false;
        try {
            if (first != null) {
                first.tryReplaceContents(firstGas).requireAccepted();
            }

            if (second != null) {
                writingSecond = true;
                second.tryReplaceContents(secondGas).requireAccepted();
            }
        }
        catch (RuntimeException | Error failure) {
            if (writingSecond) {
                GasTransferRollback.restore(secondBefore, failure);
            }

            GasTransferRollback.restore(firstBefore, failure);
            throw failure;
        }
    }

    private static void wakeEndpoints(LocalGasNode first, LocalGasNode last) {
        LocalGasExchange.wake(first.edges);
        if (last == first) {
            return;
        }

        LocalGasExchange.wake(last.edges);
    }

    private static @Nullable Span findContainingSpan(@Nullable NavigableMap<Integer, Span> spans, int coordinate) {
        if (spans == null) {
            return null;
        }

        Entry<Integer, Span> previous = spans.floorEntry(coordinate);
        if (previous == null) {
            return null;
        }

        Span span = previous.getValue();
        if (coordinate > span.lastNodeStart) {
            return null;
        }

        return span;
    }

    private static PipePageStorage requirePageStorage(LocalGasNode node) {
        return Objects.requireNonNull(node.owner, "A straight pipe span node must have an owning pipe page.").storage;
    }

    boolean join(LocalGasNode low, LocalGasNode high, Runnable beforeMerge) {
        GasStack lower = low.contents().getGasStack();
        GasStack upper = high.contents().getGasStack();
        boolean lowerEmpty = lower.isEmpty();
        if (!lowerEmpty && !upper.isEmpty() && !GasStack.isSameGasSameComponents(lower, upper)) {
            return false;
        }

        Line line = Line.of(low);
        NavigableMap<Integer, Span> spans = lines.get(line);
        Span left = findContainingSpan(spans, line.coordinate(low));
        Span right = findContainingSpan(spans, line.coordinate(high));
        if (left != null && left == right) {
            throw new IllegalStateException("Duplicate straight storage seam.");
        }

        GasStack kind = lowerEmpty ? upper : lower;
        GasStack joined = kind.copyWithAmount(Math.addExact(lower.getAmount(), upper.getAmount()));
        LocalGasNode first = left == null ? low : left.first;
        LocalGasNode last = right == null ? high : right.last;
        int firstStart = line.coordinate(first);
        int rightStart = line.coordinate(right == null ? high : right.first);
        Span merged = createSpan(line, first, last, firstStart, joined);
        beforeMerge.run();
        replacePageInventories(left == null ? low.pageTank() : null, GasStack.EMPTY, right == null ? high.pageTank() : null, GasStack.EMPTY);
        if (spans == null) {
            spans = new TreeMap<>();
            lines.put(line, spans);
        }
        if (right != null) {
            spans.remove(rightStart);
        }

        spans.put(firstStart, merged);
        low.spans = this;
        high.spans = this;
        wakeEndpoints(first, last);
        return true;
    }

    void cutSeam(LocalGasNode low, LocalGasNode high) {
        Span original;
        try {
            original = cutInventory(low, high);
        }
        catch (RuntimeException | Error failure) {
            pendingCuts.add(new SeamCut(low, high));
            throw failure;
        }

        wakeEndpoints(original.first, low);
        wakeEndpoints(high, original.last);
    }

    boolean hasPendingCuts() {
        return !pendingCuts.isEmpty();
    }

    void settlePendingCuts() {
        while (!pendingCuts.isEmpty()) {
            SeamCut seam = pendingCuts.getFirst();
            Span original = cutInventory(seam.low, seam.high);
            pendingCuts.removeFirst();
            wakeEndpoints(original.first, seam.low);
            wakeEndpoints(seam.high, original.last);
        }
    }

    GasStack shareForSave(LocalGasNode node) {
        Span span = requireSpan(node);
        Line line = Line.of(node);
        GasTank tank = span.tank;
        long amount = share(tank.getStoredAmount(), span.cells, line.coordinate(node) - line.coordinate(span.first), node.cells());
        return tank.getGasStack().copyWithAmount(amount);
    }

    Span requireSpan(LocalGasNode node) {
        Line line = Line.of(node);
        Span span = findContainingSpan(lines.get(line), line.coordinate(node));
        if (span == null) {
            throw new IllegalStateException("Missing connected straight inventory.");
        }

        return span;
    }

    private Span cutInventory(LocalGasNode low, LocalGasNode high) {
        Line line = Line.of(low);
        NavigableMap<Integer, Span> spans = lines.get(line);
        int highStart = line.coordinate(high);
        Span span = findContainingSpan(spans, line.coordinate(low));
        if (spans == null || span == null || findContainingSpan(spans, highStart) != span) {
            throw new IllegalStateException("A straight inventory cut requires both nodes in the same span.");
        }

        int start = line.coordinate(span.first);
        int through = highStart - start;
        GasStack contents = span.tank.getGasStack();
        long amount = contents.getAmount();
        long left = share(amount, span.cells, 0, through);
        GasStack leftContents = contents.copyWithAmount(left);
        GasStack rightContents = contents.copyWithAmount(amount - left);
        Span lower = span.first == low ? null : createSpan(line, span.first, low, start, leftContents);
        Span upper = high == span.last ? null : createSpan(line, high, span.last, highStart, rightContents);
        replacePageInventories(lower == null ? low.pageTank() : null, leftContents, upper == null ? high.pageTank() : null, rightContents);
        if (lower == null) {
            low.spans = null;
            spans.remove(start);
        }
        else {
            spans.put(start, lower);
        }

        if (upper == null) {
            high.spans = null;
        }
        else {
            spans.put(highStart, upper);
        }

        if (spans.isEmpty()) {
            lines.remove(line);
        }

        return span;
    }

    record Span(LocalGasNode first, LocalGasNode last, int cells, int lastNodeStart, GasTank tank, GasPressureTransferEndpoint endpoint) {
    }

    private record SeamCut(LocalGasNode low, LocalGasNode high) {
    }

    private record Line(Axis axis, int transverse, int normal) {
        private static Line of(LocalGasNode node) {
            BlockPos pos = requireStart(node);
            return switch (requirePageStorage(node).direction.getAxis()) {
                case X -> new Line(Axis.X, pos.getY(), pos.getZ());
                case Y -> new Line(Axis.Y, pos.getX(), pos.getZ());
                case Z -> new Line(Axis.Z, pos.getX(), pos.getY());
            };
        }

        private static BlockPos requireStart(LocalGasNode node) {
            return Objects.requireNonNull(node.start, "A straight pipe span node must have a start position.");
        }

        private int coordinate(LocalGasNode node) {
            BlockPos pos = requireStart(node);
            return axis.choose(pos.getX(), pos.getY(), pos.getZ());
        }
    }
}
