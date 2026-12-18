package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.OreVisionUpgrade;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.BitSet;
import java.util.function.IntPredicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class DrillOreVisionSection {
    private static final int RADIUS = OreVisionUpgrade.RADIUS;
    private static final int VOLUME = 4096;

    private final int x;
    private final int y;
    private final int z;
    private final DrillOreVisionLines lines;
    private final BitSet pending = new BitSet(VOLUME);
    private final BitSet matches = new BitSet(VOLUME);
    private BitSet covered = new BitSet(VOLUME);
    private BitSet next = new BitSet(VOLUME);

    DrillOreVisionSection(int x, int y, int z, DrillOreVisionLines lines) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.lines = lines;
    }

    void move(int centerX, int centerY, int centerZ) {
        next.clear();
        for (int row = 0; row < VOLUME; row += 16) {
            int dy = y + (row >> 8) - centerY;
            int dz = z + (row >> 4 & 15) - centerZ;
            int square = RADIUS * RADIUS - dy * dy - dz * dz;
            if (square < 0) {
                continue;
            }

            int width = (int) Math.sqrt(square);
            int start = Math.max(0, centerX - x - width);
            int end = Math.min(16, centerX - x + width + 1);
            if (start >= end) {
                continue;
            }

            next.set(row + start, row + end);
        }

        covered.xor(next);
        pending.or(covered);
        pending.and(next);
        covered.and(matches);
        remove(covered);
        BitSet scratch = covered;
        covered = next;
        next = scratch;
    }

    void invalidate(int blockX, int blockY, int blockZ) {
        int cell = (blockY & 15) << 8 | (blockZ & 15) << 4 | blockX & 15;
        if (!covered.get(cell)) {
            return;
        }

        pending.set(cell);
    }

    void discard() {
        remove(matches);
        pending.clear();
    }

    boolean hasWork() {
        return !pending.isEmpty();
    }

    int scan(int budget, IntPredicate test) {
        int remaining = budget;
        for (int cell = pending.nextSetBit(0); cell >= 0 && remaining > 0; cell = pending.nextSetBit(cell + 1)) {
            if (matches.get(cell) != test.test(cell)) {
                matches.flip(cell);
                toggle(cell);
            }
            pending.clear(cell);
            remaining--;
        }
        return remaining;
    }

    private void remove(BitSet cells) {
        for (int cell = cells.nextSetBit(0); cell >= 0; cell = cells.nextSetBit(cell + 1)) {
            toggle(cell);
        }
        matches.andNot(cells);
    }

    private void toggle(int cell) {
        lines.toggle(x + (cell & 15), y + (cell >> 8), z + (cell >> 4 & 15));
    }
}
