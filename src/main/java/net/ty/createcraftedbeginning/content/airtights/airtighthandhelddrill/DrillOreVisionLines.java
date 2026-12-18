package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.BitSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class DrillOreVisionLines {
    private final Plane xLines = new Plane();
    private final Plane yLines = new Plane();
    private final Plane zLines = new Plane();

    void toggle(int x, int y, int z) {
        xLines.toggle(x, y, z);
        yLines.toggle(y, z, x);
        zLines.toggle(z, x, y);
    }

    void rebuild() {
        xLines.rebuild();
        yLines.rebuild();
        zLines.rebuild();
    }

    boolean isEmpty() {
        return xLines.visible.isEmpty() && yLines.visible.isEmpty() && zLines.visible.isEmpty();
    }

    void visit(int minX, int minY, int minZ, SegmentConsumer alongX, SegmentConsumer alongY, SegmentConsumer alongZ) {
        xLines.visit(minX, minY, minZ, alongX);
        yLines.visit(minY, minZ, minX, (start, z, x, length) -> alongY.accept(x, start, z, length));
        zLines.visit(minZ, minX, minY, (start, x, y, length) -> alongZ.accept(x, y, start, length));
    }

    @FunctionalInterface
    interface SegmentConsumer {
        void accept(int x, int y, int z, int length);
    }

    private static final class Plane {
        private static final int MASK = Long.SIZE - 1;
        private static final int ROWS = Long.SIZE * Long.SIZE;

        private final long[] blocks = new long[ROWS];
        private final long[] edges = new long[ROWS];
        private final BitSet dirty = new BitSet(ROWS);
        private final BitSet visible = new BitSet(ROWS);

        private static int row(int u, int v) {
            return (u & MASK) * Long.SIZE + (v & MASK);
        }

        private void toggle(int coordinate, int u, int v) {
            int index = row(u, v);
            blocks[index] ^= 1L << (coordinate & MASK);
            dirty.set(index);
            dirty.set(row(u + 1, v));
            dirty.set(row(u, v + 1));
            dirty.set(row(u + 1, v + 1));
        }

        private void rebuild() {
            for (int index = dirty.nextSetBit(0); index >= 0; index = dirty.nextSetBit(index + 1)) {
                int u = index / Long.SIZE;
                int v = index & MASK;
                long a = blocks[index];
                long b = blocks[row(u - 1, v)];
                long c = blocks[row(u, v - 1)];
                long d = blocks[row(u - 1, v - 1)];
                long corners = (a ^ b | c ^ d) & (a ^ c | b ^ d);
                edges[index] = corners;
                visible.set(index, corners != 0);
            }
            dirty.clear();
        }

        private void visit(int min, int minU, int minV, SegmentConsumer consumer) {
            for (int index = visible.nextSetBit(0); index >= 0; index = visible.nextSetBit(index + 1)) {
                int u = index / Long.SIZE - minU & MASK;
                int v = index - minV & MASK;
                long remaining = Long.rotateRight(edges[index], min);
                while (remaining != 0) {
                    int start = Long.numberOfTrailingZeros(remaining);
                    int length = Long.numberOfTrailingZeros(~(remaining >>> start));
                    consumer.accept(start, u, v, length);
                    remaining &= remaining + (1L << start);
                }
            }
        }
    }
}
