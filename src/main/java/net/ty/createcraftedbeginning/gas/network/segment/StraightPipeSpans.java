package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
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
import java.util.NavigableSet;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StraightPipeSpans {
    private final Map<Line, NavigableMap<Integer, Span>> lines = new HashMap<>();
    private final Map<Line, NavigableSet<Integer>> valveSeams = new HashMap<>();
    private final LinkedHashSet<SeamCut> pendingCuts = new LinkedHashSet<>();

    static long proportionalPrefix(long amount, long through, long halfCells) {
        return amount / halfCells * through + (amount % halfCells * through + halfCells / 2) / halfCells;
    }

    static void wakeEndpoints(LocalGasNode first, LocalGasNode last) {
        LocalGasExchange.wake(first.edges);
        if (last != first) {
            LocalGasExchange.wake(last.edges);
        }

        LocalGasNode.wakeJointOutlets(first, last);
    }

    private static Span createSpan(Line line, LocalGasNode first, LocalGasNode last, int firstStart, GasStack gas) {
        int lastNodeStart = line.halfCoordinate(last);
        int halfCells = lastNodeStart - firstStart + last.halfCells();
        GasTank tank = requirePageStorage(first).createTankForVolume(halfCells * LocalGasExchange.HALF_PIPE_LITERS, gas);
        return new Span(first, last, halfCells, lastNodeStart, tank, GasPressureTransferEndpoint.compartment(tank));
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
        Span left = findContainingSpan(spans, line.halfCoordinate(low));
        Span right = findContainingSpan(spans, line.halfCoordinate(high));
        if (left != null && left == right) {
            throw new IllegalStateException("Duplicate straight storage seam.");
        }

        GasStack kind = lowerEmpty ? upper : lower;
        GasStack joined = kind.copyWithAmount(Math.addExact(lower.getAmount(), upper.getAmount()));
        LocalGasNode first = left == null ? low : left.first;
        LocalGasNode last = right == null ? high : right.last;
        int firstStart = line.halfCoordinate(first);
        int rightStart = line.halfCoordinate(right == null ? high : right.first);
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
        if (high.upperHalf) {
            valveSeams.computeIfAbsent(line, ignored -> new TreeSet<>()).add(rightStart);
        }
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
        int start = line.halfCoordinate(span.first);
        long amount = share(line, span, start, line.halfCoordinate(node) - start, node.halfCells());
        return tank.getGasStack().copyWithAmount(amount);
    }

    Span requireSpan(LocalGasNode node) {
        Line line = Line.of(node);
        Span span = findContainingSpan(lines.get(line), line.halfCoordinate(node));
        if (span == null) {
            throw new IllegalStateException("Missing connected straight inventory.");
        }

        return span;
    }

    private long share(Line line, Span span, int start, int offset, int length) {
        NavigableSet<Integer> valves = valveSeams.get(line);
        Integer nextValve = valves == null ? null : valves.ceiling(start);
        long amount = span.tank.getStoredAmount();
        if (span.first.upperHalf || span.halfCells % 2 != 0 || nextValve != null && nextValve <= span.lastNodeStart) {
            return proportionalPrefix(amount, offset + length, span.halfCells) - proportionalPrefix(amount, offset, span.halfCells);
        }

        int cells = span.cells();
        int count = length / 2;
        return amount / cells * count + Math.clamp(amount % cells - offset / 2, 0, count);
    }

    private Span cutInventory(LocalGasNode low, LocalGasNode high) {
        Line line = Line.of(low);
        NavigableMap<Integer, Span> spans = lines.get(line);
        int highStart = line.halfCoordinate(high);
        Span span = findContainingSpan(spans, line.halfCoordinate(low));
        if (spans == null || span == null || findContainingSpan(spans, highStart) != span) {
            throw new IllegalStateException("A straight inventory cut requires both nodes in the same span.");
        }

        int start = line.halfCoordinate(span.first);
        int through = highStart - start;
        GasStack contents = span.tank.getGasStack();
        long amount = contents.getAmount();
        long left = share(line, span, start, 0, through);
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

        if (high.upperHalf) {
            NavigableSet<Integer> valves = valveSeams.get(line);
            valves.remove(highStart);
            if (valves.isEmpty()) {
                valveSeams.remove(line);
            }
        }
        if (spans.isEmpty()) {
            lines.remove(line);
        }

        return span;
    }

    record Span(LocalGasNode first, LocalGasNode last, int halfCells, int lastNodeStart, GasTank tank, GasPressureTransferEndpoint endpoint) {
        int cells() {
            return Math.ceilDiv(halfCells + first.firstHalf(), 2);
        }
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

        private int halfCoordinate(LocalGasNode node) {
            BlockPos pos = requireStart(node);
            return 2 * axis.choose(pos.getX(), pos.getY(), pos.getZ()) + node.firstHalf();
        }
    }
}
