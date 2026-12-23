package net.ty.createcraftedbeginning.gas.network.segment;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime.PipeOutflow;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StraightPipeInflow {
    private TickReadings latest = new TickReadings();
    private TickReadings previous = new TickReadings();

    static void discardAt(LocalGasNode node) {
        PipePageRuntime page = node.owner;
        BlockPos start = node.start;
        if (page == null || start == null) {
            return;
        }

        StraightPipeInflow observation = page.activeInflow();
        if (observation == null) {
            return;
        }

        observation.discardHalves(start, page.storage.direction.getAxis(), node.firstHalf(), node.halfCells());
    }

    private static int coordinate(Axis axis, BlockPos pos) {
        return axis.choose(pos.getX(), pos.getY(), pos.getZ());
    }

    private static long lineKey(Axis axis, BlockPos pos) {
        int transverse = axis == Axis.X ? pos.getY() : pos.getX();
        int normal = axis == Axis.Z ? pos.getY() : pos.getZ();
        return BlockPos.asLong(transverse, axis.ordinal(), normal);
    }

    private static boolean isOnDifferentLine(Axis axis, BlockPos first, BlockPos other) {
        return switch (axis) {
            case X -> first.getY() != other.getY() || first.getZ() != other.getZ();
            case Y -> first.getX() != other.getX() || first.getZ() != other.getZ();
            case Z -> first.getX() != other.getX() || first.getY() != other.getY();
        };
    }

    void record(LocalGasNode node, PipeEnd end, BlockPos start, Direction direction, long now, boolean incoming, GasStack gas, long confirmedGu) {
        Axis axis = direction.getAxis();
        if (end.face.getAxis() != axis) {
            return;
        }

        boolean low = end.face != direction;
        int nodeCells = node.cells();
        if (isOnDifferentLine(axis, start, end.cell) || coordinate(axis, end.cell) - coordinate(axis, start) != (low ? 0 : nodeCells - 1)) {
            return;
        }

        long signedGu = low == incoming ? confirmedGu : -confirmedGu;
        Span span = node.span();
        if (span == null) {
            if (nodeCells == 1 && !node.singleFlowmeter) {
                return;
            }

            recordEnd(node, start, axis, nodeCells, now, low, gas, signedGu);
            return;
        }

        LocalGasNode first = span.first();
        LocalGasNode endpoint = low ? first : span.last();
        BlockPos origin = first.start;
        if (endpoint != node || origin == null) {
            return;
        }

        recordEnd(span, origin, axis, span.cells(), now, low, gas, signedGu);
    }

    boolean hasInflow(Run run, BlockPos cell, long tick, Predicate<GasStack> filter) {
        Reading reading = readingAt(run, tick);
        return reading != null && reading.hasInflow(cell, filter);
    }

    @Nullable PipeOutflow outflowAt(Run run, BlockPos cell, long tick) {
        Reading reading = readingAt(run, tick);
        if (reading == null) {
            return null;
        }

        return reading.outflowAt(cell);
    }

    void discard(BlockPos origin, Axis axis, int cells) {
        discardHalves(origin, axis, 0, 2 * cells);
    }

    private void discardHalves(BlockPos origin, Axis axis, int offset, int halfCells) {
        long line = lineKey(axis, origin);
        int first = 2 * coordinate(axis, origin) + offset;
        int limit = first + halfCells;
        latest.discard(line, first, limit);
        previous.discard(line, first, limit);
    }

    private @Nullable Reading readingAt(Run run, long tick) {
        TickReadings frame = latest.tick == tick ? latest : previous;
        if (frame.tick != tick || frame.inventories.isEmpty()) {
            return null;
        }

        LocalGasNode node = run.boundNode();
        if (node == null) {
            return null;
        }

        Span span = node.span();
        Reading reading = frame.inventories.get(span == null ? node : span);
        if (reading == null || reading.tick != tick) {
            return null;
        }

        return reading;
    }

    private void recordEnd(Object inventory, BlockPos origin, Axis axis, int cells, long now, boolean low, GasStack gas, long signedGu) {
        if (latest.tick != now) {
            latest.retireIdleReadings();
            TickReadings reusable = previous;
            previous = latest;
            latest = reusable;
            latest.tick = now;
        }

        NetFlow flow = latest.flowFor(inventory, origin, axis, cells, gas);
        if (low) {
            flow.low += signedGu;
            flow.lowOut += Math.max(0, -signedGu);
            return;
        }

        flow.high += signedGu;
        flow.highOut += Math.max(0, signedGu);
    }

    record PipeEnd(BlockPos cell, Direction face) {
    }

    private static final class TickReadings {
        private long tick = Long.MIN_VALUE;
        private final Reference2ObjectLinkedOpenHashMap<Object, Reading> inventories = new Reference2ObjectLinkedOpenHashMap<>();
        private final Long2ObjectMap<Reading> lines = new Long2ObjectOpenHashMap<>();

        private void retireIdleReadings() {
            while (!inventories.isEmpty()) {
                Reading oldest = inventories.get(inventories.firstKey());
                if (oldest.tick == tick) {
                    return;
                }

                inventories.removeFirst();
                unlink(oldest);
            }
        }

        private NetFlow flowFor(Object inventory, BlockPos origin, Axis axis, int cells, GasStack gas) {
            Reading reading = inventories.getAndMoveToLast(inventory);
            if (reading != null) {
                if (reading.tick == tick) {
                    return reading.flowFor(gas);
                }

                if (reading.axis == axis && reading.cells == cells && reading.origin.equals(origin)) {
                    return reading.reset(tick, gas);
                }

                unlink(reading);
            }

            Reading created = new Reading(inventory, origin, axis, cells, tick, gas);
            Reading head = lines.put(lineKey(axis, origin), created);
            if (head != null) {
                head.previousOnLine = created;
                created.nextOnLine = head;
            }

            inventories.put(inventory, created);
            return created.firstFlow;
        }

        private void discard(long line, int first, int limit) {
            for (Reading reading = lines.get(line); reading != null; reading = reading.nextOnLine) {
                int start = 2 * coordinate(reading.axis, reading.origin) + reading.firstHalf;
                if (start >= limit || start + reading.halfCells <= first) {
                    continue;
                }

                inventories.remove(reading.inventory);
                unlink(reading);
            }
        }

        private void unlink(Reading reading) {
            Reading previous = reading.previousOnLine;
            Reading next = reading.nextOnLine;
            if (next != null) {
                next.previousOnLine = previous;
            }

            if (previous != null) {
                previous.nextOnLine = next;
                return;
            }

            long line = lineKey(reading.axis, reading.origin);
            if (next == null) {
                lines.remove(line);
                return;
            }

            lines.put(line, next);
        }
    }

    private static final class Reading {
        private final Object inventory;
        private final BlockPos origin;
        private final Axis axis;
        private final int cells;
        private final int firstHalf;
        private final int halfCells;
        private long tick;
        private NetFlow firstFlow;
        private @Nullable Reading previousOnLine;
        private @Nullable Reading nextOnLine;

        private Reading(Object inventory, BlockPos origin, Axis axis, int cells, long tick, GasStack gas) {
            this.inventory = inventory;
            this.origin = origin.immutable();
            this.axis = axis;
            this.cells = cells;
            if (inventory instanceof Span span) {
                firstHalf = span.first().firstHalf();
                halfCells = span.halfCells();
            }
            else {
                firstHalf = 0;
                halfCells = 2 * cells;
            }
            this.tick = tick;
            firstFlow = new NetFlow(gas);
        }

        private NetFlow reset(long now, GasStack gas) {
            tick = now;
            if (!GasStack.isSameGasSameComponents(firstFlow.gas, gas)) {
                firstFlow = new NetFlow(gas);
                return firstFlow;
            }

            firstFlow.low = 0;
            firstFlow.high = 0;
            firstFlow.lowOut = 0;
            firstFlow.highOut = 0;
            firstFlow.next = null;
            return firstFlow;
        }

        private NetFlow flowFor(GasStack gas) {
            NetFlow flow = firstFlow;
            while (!GasStack.isSameGasSameComponents(flow.gas, gas)) {
                NetFlow next = flow.next;
                if (next == null) {
                    NetFlow created = new NetFlow(gas);
                    flow.next = created;
                    return created;
                }

                flow = next;
            }

            return flow;
        }

        private int offsetOf(BlockPos cell) {
            if (isOnDifferentLine(axis, origin, cell)) {
                return -1;
            }

            return coordinate(axis, cell) - coordinate(axis, origin);
        }

        private @Nullable PipeOutflow outflowAt(BlockPos cell) {
            int offset = offsetOf(cell);
            if (offset < 0 || offset >= cells) {
                return null;
            }

            long lowIn = 0;
            long highIn = 0;
            long lowOut = 0;
            long highOut = 0;
            for (NetFlow flow = firstFlow; flow != null; flow = flow.next) {
                lowIn += flow.low + flow.lowOut;
                highIn += flow.highOut - flow.high;
                lowOut += flow.lowOut;
                highOut += flow.highOut;
            }

            return new PipeOutflow(axis, offset, cells, lowIn, highOut, highIn, lowOut, 2 * offset - firstHalf, halfCells);
        }

        private boolean hasInflow(BlockPos cell, Predicate<GasStack> filter) {
            int offset = offsetOf(cell);
            if (offset < 0 || offset >= cells) {
                return false;
            }

            int begin = 2 * offset - firstHalf;
            int end = begin + 2;
            for (NetFlow flow = firstFlow; flow != null; flow = flow.next) {
                long left = (halfCells - begin) * flow.low + begin * flow.high;
                long right = (halfCells - end) * flow.low + end * flow.high;
                if ((begin > 0 && left > 0 || end < halfCells && right < 0) && filter.test(flow.gas.copy())) {
                    return true;
                }
            }

            return false;
        }
    }

    private static final class NetFlow {
        private final GasStack gas;
        private long low;
        private long high;
        private long lowOut;
        private long highOut;
        private @Nullable NetFlow next;

        private NetFlow(GasStack gas) {
            this.gas = gas.copyWithAmount(1);
        }
    }
}
