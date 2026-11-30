package net.ty.createcraftedbeginning.gas.network.segment.ledger;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagTypes;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.LedgerPage;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.PumpChamberSection;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.zip.GZIPInputStream;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class SegmentGasLedgerReader {
    private static final String COMPOUND_KEY_DATA = "data";
    private static final long MAX_ENTRY_BYTES = 16777216;
    private static final List<String> REQUIRED_FIELDS = List.of(SegmentGasLedger.COMPOUND_KEY_VERSION, SegmentGasLedger.COMPOUND_KEY_LINES, SegmentGasLedger.COMPOUND_KEY_PUMP_CHAMBERS, SegmentGasLedger.COMPOUND_KEY_PORT_RECEIPTS);

    private SegmentGasLedgerReader() {
    }

    public static <P extends LedgerPage, C extends PumpChamberSection> SegmentGasLedger<P, C> readOrCreate(Path path, Provider registries, Supplier<SegmentGasLedger<P, C>> createLedger, BiFunction<CompoundTag, Provider, P> readPage) {
        try {
            InputStream opened;
            try {
                opened = Files.newInputStream(path);
            }
            catch (NoSuchFileException ignored) {
                return createLedger.get();
            }

            try (BufferedInputStream file = new BufferedInputStream(opened)) {
                file.mark(2);
                boolean gzip = file.read() == 0x1f && file.read() == 0x8b;
                file.reset();
                InputStream content = gzip ? new BufferedInputStream(new GZIPInputStream(file)) : file;
                try (DataInputStream in = new DataInputStream(content)) {
                    return readRoot(in, registries, createLedger, readPage);
                }
            }
        }
        catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Failed to read the segment gas ledger at " + path + '.', exception);
        }
    }

    private static <P extends LedgerPage, C extends PumpChamberSection> SegmentGasLedger<P, C> readRoot(DataInputStream in, Provider registries, Supplier<SegmentGasLedger<P, C>> createLedger, BiFunction<CompoundTag, Provider, P> readPage) throws IOException {
        int rootType = in.readUnsignedByte();
        if (rootType != Tag.TAG_COMPOUND) {
            throw new IOException("SavedData root must be a compound tag; got tag ID " + rootType + '.');
        }

        in.readUTF();
        SegmentGasLedger<P, C> ledger = null;
        int type;
        while ((type = in.readUnsignedByte()) != Tag.TAG_END) {
            String name = in.readUTF();
            if (!COMPOUND_KEY_DATA.equals(name)) {
                TagTypes.getType(type).skip(in, entryBudget());
                continue;
            }

            if (type != Tag.TAG_COMPOUND) {
                throw new IOException("SavedData field '%s' must be a compound tag; got tag ID %d.".formatted(name, type));
            }

            if (ledger != null) {
                throw new IOException("Duplicate SavedData field '" + name + "'.");
            }

            ledger = readLedger(in, registries, createLedger, readPage);
        }

        if (ledger == null) {
            throw new IOException("Missing required SavedData field '" + COMPOUND_KEY_DATA + "'.");
        }

        if (in.read() != -1) {
            throw new IOException("Unexpected bytes after the segment gas ledger root.");
        }

        ledger.setDirty(false);
        return ledger;
    }

    private static <P extends LedgerPage, C extends PumpChamberSection> SegmentGasLedger<P, C> readLedger(DataInputStream in, Provider registries, Supplier<SegmentGasLedger<P, C>> createLedger, BiFunction<CompoundTag, Provider, P> readPage) throws IOException {
        SegmentGasLedger<P, C> ledger = createLedger.get();
        Set<String> seen = new HashSet<>();
        int type;
        while ((type = in.readUnsignedByte()) != Tag.TAG_END) {
            String key = in.readUTF();
            switch (key) {
                case SegmentGasLedger.COMPOUND_KEY_LINES, SegmentGasLedger.COMPOUND_KEY_PUMP_CHAMBERS, SegmentGasLedger.COMPOUND_KEY_PORT_RECEIPTS -> {
                    requireField(seen, key, type, Tag.TAG_LIST);
                    int entryType = in.readUnsignedByte();
                    int count = in.readInt();
                    if (count < 0) {
                        throw new IOException("Gas ledger field '%s' entry count must be non-negative; got %d.".formatted(key, count));
                    }

                    if (entryType != Tag.TAG_COMPOUND && (count != 0 || entryType != Tag.TAG_END)) {
                        throw new IOException("Gas ledger field '%s' must use compound tags as elements or TAG_End for an empty list; got element tag ID %d and entry count %d.".formatted(key, entryType, count));
                    }

                    for (int i = 0; i < count; i++) {
                        CompoundTag entry = CompoundTag.TYPE.load(in, entryBudget());
                        switch (key) {
                            case SegmentGasLedger.COMPOUND_KEY_LINES -> ledger.addPage(readPage.apply(entry, registries));
                            case SegmentGasLedger.COMPOUND_KEY_PUMP_CHAMBERS -> ledger.pumpChambers().load(entry, registries);
                            case SegmentGasLedger.COMPOUND_KEY_PORT_RECEIPTS -> ledger.portReceipts().load(entry);
                        }
                    }
                }
                case SegmentGasLedger.COMPOUND_KEY_VERSION -> {
                    requireField(seen, key, type, Tag.TAG_INT);
                    int version = in.readInt();
                    if (version != SegmentGasLedger.FORMAT_VERSION) {
                        throw new IOException("Gas ledger version must be %d; got %d.".formatted(SegmentGasLedger.FORMAT_VERSION, version));
                    }
                }
                case SegmentGasLedger.COMPOUND_KEY_RETIRED_RELEASED -> {
                    requireField(seen, key, type, Tag.TAG_LONG);
                    ledger.recordRetiredRelease(in.readLong());
                }
                default -> TagTypes.getType(type).skip(in, entryBudget());
            }
        }

        if (!seen.containsAll(REQUIRED_FIELDS)) {
            List<String> missing = REQUIRED_FIELDS.stream().filter(key -> !seen.contains(key)).toList();
            throw new IOException("Missing required gas ledger fields: " + missing + '.');
        }

        return ledger;
    }

    private static NbtAccounter entryBudget() {
        Runtime runtime = Runtime.getRuntime();
        long available = runtime.maxMemory() - runtime.totalMemory() + runtime.freeMemory();
        return NbtAccounter.create(Math.min(MAX_ENTRY_BYTES, available / 4));
    }

    private static void requireField(Set<String> seen, String key, int type, int expected) throws IOException {
        if (type != expected) {
            throw new IOException("Gas ledger field '%s' must be %s; got tag ID %d.".formatted(key, TagTypes.getType(expected).getPrettyName(), type));
        }

        if (!seen.add(key)) {
            throw new IOException("Duplicate gas ledger field '" + key + "'.");
        }
    }
}
