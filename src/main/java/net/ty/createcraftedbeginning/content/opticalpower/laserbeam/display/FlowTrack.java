package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FlowRail.Path;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class FlowTrack {
    private static final double SPACING = 0.25;
    private static final double MIN_SAMPLE_FRACTION = 0.15;
    private static final double SAMPLE_FRACTION_RANGE = 0.7;

    private final List<FlowRail> rails;
    private final List<Slot> slots = new ArrayList<>();
    private final RandomSource random = RandomSource.create(0);

    private long seed = Long.MIN_VALUE;
    private double phase;
    private long generation = Long.MIN_VALUE;
    private boolean lastReduced;

    FlowTrack(List<FlowRail> rails) {
        this.rails = List.copyOf(rails);
    }

    void draw(Sink sink, BlockPos source, long tick, boolean reduced, float partial, double exposure) {
        if (rails.isEmpty()) {
            return;
        }

        long sourceSeed = source.asLong();
        if (sourceSeed != seed) {
            seed = sourceSeed;
            random.setSeed(sourceSeed);
            phase = random.nextDouble();
            generation = Long.MIN_VALUE;
        }
        double cycle = (tick - 1 + (double) partial) / 100 + phase;
        long currentGeneration = (long) Math.floor(cycle);
        if (currentGeneration != generation || reduced != lastReduced) {
            generation = currentGeneration;
            lastReduced = reduced;
            schedule(reduced);
        }

        double offset = (cycle - currentGeneration) * SPACING;
        for (Slot slot : slots) {
            slot.path().draw(sink, slot.station() + offset, exposure);
        }
    }

    private void schedule(boolean reduced) {
        slots.clear();
        for (FlowRail rail : rails) {
            int first = Math.max(0, (int) Math.floor(rail.first() / SPACING));
            int end = (int) Math.ceil(rail.end() / SPACING);
            boolean reflected = rail.skin().reflected();
            int railLane = rail.lane();
            for (int slot = first; slot < end; slot++) {
                long identity = generation - slot;
                if (reduced && (identity & 1) != 0) {
                    continue;
                }

                random.setSeed(seed ^ identity * 0x9E3779B97F4A7C15L);
                double u = 2 * (MIN_SAMPLE_FRACTION + random.nextDouble() * SAMPLE_FRACTION_RANGE) - 1;
                double v = 2 * (MIN_SAMPLE_FRACTION + random.nextDouble() * SAMPLE_FRACTION_RANGE) - 1;
                if (reflected) {
                    v = -v;
                }
                int lane;
                if (Math.abs(u) >= Math.abs(v)) {
                    lane = u >= 0 ? 1 : 2;
                }
                else {
                    lane = v >= 0 ? 4 : 8;
                }
                if (lane != railLane) {
                    continue;
                }

                double halfSize = 0.009 + random.nextDouble() * 0.007;
                double depth = MIN_SAMPLE_FRACTION + random.nextDouble() * SAMPLE_FRACTION_RANGE;
                Path path = rail.path(u, v, halfSize, depth);
                if (path == null) {
                    continue;
                }

                slots.add(new Slot(slot * SPACING, path));
            }
        }
    }

    @FunctionalInterface
    interface Sink {
        void point(double x, double y, double z, double halfSize, int alpha);
    }

    private record Slot(double station, Path path) {
    }
}
