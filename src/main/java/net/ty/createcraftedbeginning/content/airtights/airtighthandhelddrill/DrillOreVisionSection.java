package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.OreVisionUpgrade;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.BitSet;
import java.util.function.IntPredicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class DrillOreVisionSection {
    static final int CELL_Y_SHIFT = 2 * SectionPos.SECTION_BITS;

    private final int x;
    private final int y;
    private final int z;
    private final DrillOreVisionLines lines;
    private final BitSet pending = new BitSet(LevelChunkSection.SECTION_SIZE);
    private final BitSet matches = new BitSet(LevelChunkSection.SECTION_SIZE);
    private BitSet covered = new BitSet(LevelChunkSection.SECTION_SIZE);
    private BitSet next = new BitSet(LevelChunkSection.SECTION_SIZE);

    DrillOreVisionSection(int x, int y, int z, DrillOreVisionLines lines) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.lines = lines;
    }

    void move(int centerX, int centerY, int centerZ) {
        next.clear();
        for (int row = 0; row < LevelChunkSection.SECTION_SIZE; row += SectionPos.SECTION_SIZE) {
            int dy = y + (row >> CELL_Y_SHIFT) - centerY;
            int dz = z + (row >> SectionPos.SECTION_BITS & SectionPos.SECTION_MASK) - centerZ;
            int square = OreVisionUpgrade.RADIUS * OreVisionUpgrade.RADIUS - dy * dy - dz * dz;
            if (square < 0) {
                continue;
            }

            int width = (int) Math.sqrt(square);
            int start = Math.max(0, centerX - x - width);
            int end = Math.min(SectionPos.SECTION_SIZE, centerX - x + width + 1);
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
        int cell = (blockY & SectionPos.SECTION_MASK) << CELL_Y_SHIFT | (blockZ & SectionPos.SECTION_MASK) << SectionPos.SECTION_BITS | blockX & SectionPos.SECTION_MASK;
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
        lines.toggle(x + (cell & SectionPos.SECTION_MASK), y + (cell >> CELL_Y_SHIFT), z + (cell >> SectionPos.SECTION_BITS & SectionPos.SECTION_MASK));
    }
}
