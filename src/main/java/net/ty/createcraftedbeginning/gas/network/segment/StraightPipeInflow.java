package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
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

        observation.discard(start, page.storage.direction.getAxis(), 1);
    }

    private static int coordinate(Axis axis, BlockPos pos) {
        return axis.choose(pos.getX(), pos.getY(), pos.getZ());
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
        TickReadings frame = latest.tick == tick ? latest : previous;
        if (frame.tick != tick || frame.inventories.isEmpty()) {
            return false;
        }

        LocalGasNode node = run.boundNode();
        if (node == null) {
            return false;
        }

        Span span = node.span();
        Reading reading = frame.inventories.get(span == null ? node : span);
        return reading != null && reading.hasInflow(cell, filter);
    }

    void discard(BlockPos origin, Axis axis, int cells) {
        latest.discard(origin, axis, cells);
        previous.discard(origin, axis, cells);
    }

    private void recordEnd(Object inventory, BlockPos origin, Axis axis, int cells, long now, boolean low, GasStack gas, long signedGu) {
        if (cells <= 1) {
            return;
        }

        if (latest.tick != now) {
            TickReadings reusable = previous;
            previous = latest;
            latest = reusable;
            latest.tick = now;
            latest.inventories.clear();
        }

        Reading reading = latest.inventories.computeIfAbsent(inventory, ignored -> new Reading(origin, axis, cells));
        reading.deliveries.add(new EndDelivery(gas.copyWithAmount(1), low, signedGu));
    }

    record PipeEnd(BlockPos cell, Direction face) {
    }

    private static final class TickReadings {
        private long tick = Long.MIN_VALUE;
        private final Map<Object, Reading> inventories = new IdentityHashMap<>();

        private void discard(BlockPos origin, Axis axis, int cells) {
            if (inventories.isEmpty()) {
                return;
            }

            int first = coordinate(axis, origin);
            inventories.values().removeIf(reading -> reading.overlaps(origin, axis, first, cells));
        }
    }

    private static final class Reading {
        private final BlockPos origin;
        private final Axis axis;
        private final int cells;
        private final List<EndDelivery> deliveries = new ArrayList<>();

        private Reading(BlockPos origin, Axis axis, int cells) {
            this.origin = origin;
            this.axis = axis;
            this.cells = cells;
        }

        private static @Nullable NetFlow findFlow(List<NetFlow> flows, GasStack gas) {
            for (NetFlow flow : flows) {
                if (GasStack.isSameGasSameComponents(flow.gas, gas)) {
                    return flow;
                }
            }

            return null;
        }

        private boolean overlaps(BlockPos otherOrigin, Axis otherAxis, int otherFirst, int otherCells) {
            if (axis != otherAxis || isOnDifferentLine(axis, origin, otherOrigin)) {
                return false;
            }

            int first = coordinate(axis, origin);
            return first < otherFirst + otherCells && otherFirst < first + cells;
        }

        private boolean hasInflow(BlockPos cell, Predicate<GasStack> filter) {
            int offset = coordinate(axis, cell) - coordinate(axis, origin);
            if (offset < 0 || offset >= cells || isOnDifferentLine(axis, origin, cell)) {
                return false;
            }

            List<NetFlow> flows = new ArrayList<>();
            for (EndDelivery delivery : deliveries) {
                NetFlow flow = findFlow(flows, delivery.gas);
                if (flow == null) {
                    flow = new NetFlow(delivery.gas);
                    flows.add(flow);
                }

                if (delivery.low) {
                    flow.low += delivery.signedGu;
                }
                else {
                    flow.high += delivery.signedGu;
                }
            }

            int next = offset + 1;
            for (NetFlow flow : flows) {
                long left = (cells - offset) * flow.low + offset * flow.high;
                long right = (cells - next) * flow.low + next * flow.high;
                if ((offset > 0 && left > 0 || next < cells && right < 0) && filter.test(flow.gas.copy())) {
                    return true;
                }
            }

            return false;
        }
    }

    private record EndDelivery(GasStack gas, boolean low, long signedGu) {
    }

    private static final class NetFlow {
        private final GasStack gas;
        private long low;
        private long high;

        private NetFlow(GasStack gas) {
            this.gas = gas;
        }
    }
}
