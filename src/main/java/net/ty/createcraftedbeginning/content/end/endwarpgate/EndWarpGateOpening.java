package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record EndWarpGateOpening(double horizontal, double vertical, float radius, long startTick) {
    static final int DURATION_TICKS = 20;

    static void play(ServerLevel level, BlockPos lowerCorner, int width, int height, Vec3 hit) {
        Axis axis = level.getBlockState(lowerCorner).getValue(EndWarpGateBlock.AXIS);
        int left = lowerCorner.get(axis);
        int bottom = lowerCorner.getY();
        double horizontal = hit.get(axis);
        double vertical = hit.y;
        double farWidth = Math.max(horizontal - left, left + width - horizontal);
        double farHeight = Math.max(vertical - bottom, bottom + height - vertical);
        EndWarpGateOpening opening = new EndWarpGateOpening(horizontal, vertical, (float) Math.max(farWidth, farHeight), level.getGameTime());
        int x = 0;
        while (x < width) {
            int span = Math.min(width - x, SectionPos.SECTION_SIZE - SectionPos.sectionRelative(left + x));
            int y = 0;
            while (y < height) {
                BlockPos first = lowerCorner.relative(axis, x).above(y);
                int rows = Math.min(height - y, SectionPos.SECTION_SIZE - SectionPos.sectionRelative(bottom + y));
                y += rows;
                if (!(level.getBlockEntity(first) instanceof EndWarpGateBlockEntity gate)) {
                    continue;
                }

                gate.beginOpening(opening, first.relative(axis, span - 1).above(rows - 1));
            }
            x += span;
        }
    }
}
