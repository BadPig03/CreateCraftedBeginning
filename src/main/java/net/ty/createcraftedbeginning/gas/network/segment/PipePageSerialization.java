package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagTypes;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.storage.GasTank;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageSerialization {
    private static final int FORMAT_VERSION = 1;
    private static final int VALVE_VERSION = 2;
    private static final String COMPOUND_KEY_VERSION = "Version";
    private static final String COMPOUND_KEY_ORIGIN = "Origin";
    private static final String COMPOUND_KEY_DIRECTION = "Direction";
    private static final String COMPOUND_KEY_LENGTH = "Length";
    private static final String COMPOUND_KEY_RELEASED = "Released";
    private static final String COMPOUND_KEY_RUNS = "Runs";
    private static final String COMPOUND_KEY_FIRST = "First";
    private static final String COMPOUND_KEY_LAST = "Last";
    private static final String COMPOUND_KEY_AMOUNT = "Amount";
    private static final String COMPOUND_KEY_JUNCTION = "Junction";

    private PipePageSerialization() {
    }

    static PipePageStorage load(CompoundTag tag, Provider provider) {
        requireField(tag, COMPOUND_KEY_VERSION, Tag.TAG_INT);
        int version = tag.getInt(COMPOUND_KEY_VERSION);
        boolean valve = version == VALVE_VERSION;
        if (version != FORMAT_VERSION && !valve) {
            throw new IllegalArgumentException("Unknown pipe page version " + version + '.');
        }

        requireField(tag, COMPOUND_KEY_ORIGIN, Tag.TAG_LONG);
        requireField(tag, COMPOUND_KEY_DIRECTION, Tag.TAG_STRING);
        requireField(tag, COMPOUND_KEY_LENGTH, Tag.TAG_INT);
        BlockPos origin = BlockPos.of(tag.getLong(COMPOUND_KEY_ORIGIN));
        String savedDirection = tag.getString(COMPOUND_KEY_DIRECTION);
        Direction direction = Direction.byName(savedDirection);
        if (direction == null) {
            throw new IllegalArgumentException("Invalid pipe page direction '%s' at %s.".formatted(savedDirection, origin));
        }

        if (!(tag.get(COMPOUND_KEY_RUNS) instanceof ListTag runs)) {
            throw new IllegalArgumentException("Pipe page field '%s' at %s must be a list; got tag ID %d.".formatted(COMPOUND_KEY_RUNS, origin, tag.getTagType(COMPOUND_KEY_RUNS)));
        }

        byte elementType = runs.getElementType();
        if (!runs.isEmpty() && elementType != Tag.TAG_COMPOUND) {
            throw new IllegalArgumentException("Pipe page field '%s' at %s must contain compound tags; got tag ID %d.".formatted(COMPOUND_KEY_RUNS, origin, elementType));
        }

        PipePageStorage storage = new PipePageStorage(origin, direction, tag.getInt(COMPOUND_KEY_LENGTH));
        if (tag.contains(COMPOUND_KEY_JUNCTION)) {
            requireField(tag, COMPOUND_KEY_JUNCTION, Tag.TAG_BYTE);
        }

        boolean junction = tag.getBoolean(COMPOUND_KEY_JUNCTION);
        if (junction && storage.length != 1) {
            throw new IllegalArgumentException("Saved junction at %s must have one cell; got %d.".formatted(origin, storage.length));
        }

        if (tag.contains(COMPOUND_KEY_RELEASED)) {
            requireField(tag, COMPOUND_KEY_RELEASED, Tag.TAG_LONG);
        }

        long released = tag.getLong(COMPOUND_KEY_RELEASED);
        if (released < 0) {
            throw new IllegalArgumentException("Pipe page field '%s' at %s must be non-negative; got %d GU.".formatted(COMPOUND_KEY_RELEASED, origin, released));
        }

        storage.restoreHeader(junction, released);
        if (valve) {
            if (junction || storage.length != 1 || runs.size() != 2) {
                throw new IllegalArgumentException("Valve at %s requires one straight cell and two chambers.".formatted(origin));
            }

            storage.makeValve();
        }

        int previous = -1;
        for (int i = 0; i < runs.size(); i++) {
            CompoundTag saved = runs.getCompound(i);
            requireField(saved, COMPOUND_KEY_FIRST, Tag.TAG_INT);
            requireField(saved, COMPOUND_KEY_LAST, Tag.TAG_INT);
            requireField(saved, COMPOUND_KEY_AMOUNT, Tag.TAG_LONG);
            int first = saved.getInt(COMPOUND_KEY_FIRST);
            int last = saved.getInt(COMPOUND_KEY_LAST);
            if (valve && (first != i || last != i)) {
                throw new IllegalArgumentException("Valve at %s requires ordered chambers; got [%d, %d] at index %d.".formatted(origin, first, last, i));
            }

            if (!valve && (first <= previous || last < first || last >= storage.length)) {
                throw new IllegalArgumentException("Pipe page at %s requires ordered, disjoint runs within [0, %d); got [%d, %d] after end %d.".formatted(origin, storage.length, first, last, previous));
            }

            long amount = saved.getLong(COMPOUND_KEY_AMOUNT);
            if (amount < 0) {
                throw new IllegalArgumentException("Run at cell %d in the pipe page at %s must hold a non-negative amount; got %d GU.".formatted(first, origin, amount));
            }

            Run run = valve ? storage.chamber(i == 1) : storage.createEmptyRun(first, last);
            GasTank tank = run.tank();
            tank.read(provider, saved).requireAccepted();
            long restored = tank.getStoredAmount();
            if (restored != amount) {
                throw new IllegalArgumentException("Run at cell %d in the pipe page at %s must restore %d GU; got %d GU.".formatted(first, origin, amount, restored));
            }

            previous = last;
        }

        return storage;
    }

    static CompoundTag save(PipePageStorage page, CompoundTag tag, Provider provider) {
        boolean valve = page.valve();
        tag.putInt(COMPOUND_KEY_VERSION, valve ? VALVE_VERSION : FORMAT_VERSION);
        tag.putLong(COMPOUND_KEY_ORIGIN, page.origin.asLong());
        tag.putString(COMPOUND_KEY_DIRECTION, page.direction.getName());
        tag.putInt(COMPOUND_KEY_LENGTH, page.length);
        tag.putLong(COMPOUND_KEY_RELEASED, page.released());
        if (page.junction()) {
            tag.putBoolean(COMPOUND_KEY_JUNCTION, true);
        }

        ListTag runs = new ListTag();
        int count = valve ? 2 : page.length;
        for (int i = 0; i < count; i++) {
            Run run = valve ? page.chamber(i == 1) : page.run(i);
            if (run == null || !valve && i != run.first()) {
                continue;
            }

            GasTank portion = tankForSave(run);
            CompoundTag saved = portion.write(provider, new CompoundTag());
            saved.putInt(COMPOUND_KEY_FIRST, i);
            saved.putInt(COMPOUND_KEY_LAST, valve ? i : run.last());
            saved.putLong(COMPOUND_KEY_AMOUNT, portion.getStoredAmount());
            runs.add(saved);
        }

        tag.put(COMPOUND_KEY_RUNS, runs);
        return tag;
    }

    private static void requireField(CompoundTag tag, String key, int expected) {
        int type = tag.getTagType(key);
        if (type != expected) {
            throw new IllegalArgumentException("Pipe page field '%s' must be %s; got tag ID %d.".formatted(key, TagTypes.getType(expected).getPrettyName(), type));
        }
    }

    private static GasTank tankForSave(Run run) {
        GasTank tank = run.tank();
        LocalGasNode current = run.boundNode();
        if (current == null) {
            return tank;
        }

        StraightPipeSpans spans = current.spans;
        if (spans == null) {
            return tank;
        }

        GasTank portion = new GasTank(tank.getLimits());
        portion.tryReplaceContents(spans.shareForSave(current)).requireAccepted();
        return portion;
    }
}
