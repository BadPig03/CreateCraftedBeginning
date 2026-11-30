package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BellowsStroke {
    static final float EXHALE_START = 0.125F;
    static final float EXHALE_END = 0.5F;

    private static final String COMPOUND_KEY_POSITION = "BellowsStrokePosition";
    private static final String COMPOUND_KEY_RATE = "BellowsStrokeRate";
    private static final String COMPOUND_KEY_END = "BellowsStrokeEnd";
    private static final String COMPOUND_KEY_LEGACY_STROKES = "BellowsStrokes";

    private double position;
    private double rate;
    private double end;

    static boolean isExhaling(double before, double after) {
        int stroke = Mth.floor(before);
        if (before >= stroke + EXHALE_END) {
            stroke++;
        }

        return after > before && after > stroke + EXHALE_START;
    }

    double position() {
        return position;
    }

    void advance(int remainingTicks, boolean retime) {
        if (remainingTicks == 0) {
            return;
        }

        if (retime) {
            end = openEnd(Math.round(position + (double) remainingTicks / 20));
            if (position == 0 && rate == 0) {
                end = Math.max(1, end);
                rate = end / remainingTicks;
            }
        }

        double distance = end - position;
        if (remainingTicks == 1) {
            rate = distance;
            position = end;
            return;
        }

        double blend = Math.max(0.25, 2.0 / (remainingTicks + 1));
        rate = Math.min(distance, Mth.lerp(blend, rate, distance / remainingTicks));
        position += rate;
    }

    void reset() {
        position = 0;
        rate = 0;
        end = 0;
    }

    boolean startedExhalingSince(double previousPosition) {
        double nextStart = Mth.ceil(previousPosition - EXHALE_START) + EXHALE_START;
        return position > nextStart;
    }

    void write(CompoundTag compoundTag) {
        compoundTag.putDouble(COMPOUND_KEY_POSITION, position);
        compoundTag.putDouble(COMPOUND_KEY_RATE, rate);
        compoundTag.putDouble(COMPOUND_KEY_END, end);
    }

    void read(CompoundTag compoundTag, int progress) {
        if (!compoundTag.contains(COMPOUND_KEY_POSITION) && compoundTag.contains(COMPOUND_KEY_LEGACY_STROKES)) {
            end = compoundTag.getInt(COMPOUND_KEY_LEGACY_STROKES);
            position = Math.min(progress, PressingBehaviour.CYCLE) * end / PressingBehaviour.CYCLE;
            rate = 0;
            return;
        }

        position = compoundTag.getDouble(COMPOUND_KEY_POSITION);
        rate = compoundTag.getDouble(COMPOUND_KEY_RATE);
        end = compoundTag.getDouble(COMPOUND_KEY_END);
    }

    void syncEnd(CompoundTag compoundTag) {
        end = openEnd(compoundTag.getDouble(COMPOUND_KEY_END));
    }

    void syncPause(CompoundTag compoundTag, int progress) {
        if (compoundTag.getDouble(COMPOUND_KEY_POSITION) >= position) {
            read(compoundTag, progress);
        }
        else {
            syncEnd(compoundTag);
        }
    }

    private double openEnd(double target) {
        if (target >= position) {
            return target;
        }

        if (position - Math.floor(position) <= EXHALE_START) {
            return position;
        }

        return Math.ceil(position);
    }
}
