package net.ty.createcraftedbeginning.gas.network.segment.ledger;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.LedgerPage;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntFunction;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageClaims<P extends LedgerPage> {
    private static final int STRIP_LENGTH = 16;
    private final Map<Axis, Map<Long, P[]>> stripsByAxis = new EnumMap<>(Axis.class);
    private final Function<Long, P[]> createStrip;

    PipePageClaims(IntFunction<P[]> createCells) {
        createStrip = ignored -> createCells.apply(STRIP_LENGTH);
        for (Axis axis : Iterate.axes) {
            stripsByAxis.put(axis, new HashMap<>());
        }
    }

    private static int stripOffset(BlockPos pos, Axis axis) {
        return axis.choose(pos.getX(), pos.getY(), pos.getZ()) & STRIP_LENGTH - 1;
    }

    private static long stripKey(BlockPos pos, Axis axis) {
        int mask = -STRIP_LENGTH;
        return switch (axis) {
            case X -> BlockPos.asLong(pos.getX() & mask, pos.getY(), pos.getZ());
            case Y -> BlockPos.asLong(pos.getX(), pos.getY() & mask, pos.getZ());
            case Z -> BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ() & mask);
        };
    }

    private static int cellsInStrip(int offset, int remainingCells) {
        return Math.min(STRIP_LENGTH - offset, remainingCells);
    }

    private static <P extends LedgerPage> void requirePageClaims(P page, Axis axis, Map<Long, P[]> axisStrips) {
        BlockPos origin = page.origin();
        Direction direction = page.direction();
        int length = page.length();
        int i = 0;
        while (i < length) {
            BlockPos start = origin.relative(direction, i);
            P[] strip = axisStrips.get(stripKey(start, axis));
            if (strip == null) {
                throw new IllegalStateException("Missing gas ledger claim strip at %s for the page at %s.".formatted(start, origin));
            }

            int offset = stripOffset(start, axis);
            int cells = cellsInStrip(offset, length - i);
            for (int cell = 0; cell < cells; cell++) {
                if (strip[offset + cell] == page) {
                    continue;
                }

                BlockPos pos = start.relative(direction, cell);
                throw new IllegalStateException("The gas ledger page at %s does not own the claimed cell at %s.".formatted(origin, pos));
            }

            i += cells;
        }
    }

    @Nullable P findPageAt(BlockPos pos) {
        if (LedgerPage.isUnencodableCell(pos)) {
            return null;
        }

        return findEncodablePageAt(pos);
    }

    void claimPage(P page) {
        BlockPos origin = page.origin();
        Direction direction = page.direction();
        int length = page.length();
        for (int i = 0; i < length; i++) {
            BlockPos pos = origin.relative(direction, i);
            P existing = findEncodablePageAt(pos);
            if (existing == null) {
                continue;
            }

            throw new IllegalStateException("Gas ledger page at %s overlaps the page at %s at cell %s.".formatted(origin, existing.origin(), pos));
        }

        Axis axis = direction.getAxis();
        Map<Long, P[]> axisStrips = stripsOn(axis);
        int i = 0;
        while (i < length) {
            BlockPos start = origin.relative(direction, i);
            P[] strip = axisStrips.computeIfAbsent(stripKey(start, axis), createStrip);
            int offset = stripOffset(start, axis);
            int cells = cellsInStrip(offset, length - i);
            Arrays.fill(strip, offset, offset + cells, page);
            i += cells;
        }
    }

    void clearPageClaims(P page) {
        BlockPos origin = page.origin();
        Direction direction = page.direction();
        int length = page.length();
        Axis axis = direction.getAxis();
        Map<Long, P[]> axisStrips = stripsOn(axis);
        requirePageClaims(page, axis, axisStrips);
        int i = 0;
        Strips:
        while (i < length) {
            BlockPos start = origin.relative(direction, i);
            long key = stripKey(start, axis);
            P[] strip = Objects.requireNonNull(axisStrips.get(key), "Missing prevalidated gas ledger claim strip.");
            int offset = stripOffset(start, axis);
            int cells = cellsInStrip(offset, length - i);
            Arrays.fill(strip, offset, offset + cells, null);
            i += cells;
            for (P claimed : strip) {
                if (claimed != null) {
                    continue Strips;
                }
            }

            axisStrips.remove(key);
        }
    }

    private @Nullable P findEncodablePageAt(BlockPos pos) {
        for (Axis axis : Iterate.axes) {
            P[] strip = stripsOn(axis).get(stripKey(pos, axis));
            if (strip == null) {
                continue;
            }

            P page = strip[stripOffset(pos, axis)];
            if (page == null) {
                continue;
            }

            return page;
        }

        return null;
    }

    private Map<Long, P[]> stripsOn(Axis axis) {
        return Objects.requireNonNull(stripsByAxis.get(axis), "The gas ledger must have an initialized claim strip map for the requested axis.");
    }
}
