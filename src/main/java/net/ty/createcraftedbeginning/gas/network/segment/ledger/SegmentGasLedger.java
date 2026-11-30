package net.ty.createcraftedbeginning.gas.network.segment.ledger;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.LedgerPage;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.PumpChamberSection;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.LongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class SegmentGasLedger<P extends LedgerPage, C extends PumpChamberSection> extends SavedData {
    static final String COMPOUND_KEY_VERSION = "Version";
    static final String COMPOUND_KEY_LINES = "Lines";
    static final String COMPOUND_KEY_PUMP_CHAMBERS = "PumpChambers";
    static final String COMPOUND_KEY_PORT_RECEIPTS = "PortReceipts";
    static final String COMPOUND_KEY_RETIRED_RELEASED = "RetiredReleased";
    static final int FORMAT_VERSION = 1;

    private final Runnable markDirty = this::setDirty;
    private final PortReceipts portReceipts = new PortReceipts(markDirty);
    private final PipePageClaims<P> claims;
    private final C pumpChambers;
    private final Map<BlockPos, P> pages = new LinkedHashMap<>();
    private long retiredReleased;

    public SegmentGasLedger(IntFunction<P[]> createCells, BiFunction<Runnable, LongConsumer, C> createPumpChambers) {
        claims = new PipePageClaims<>(createCells);
        pumpChambers = createPumpChambers.apply(markDirty, this::recordRetiredRelease);
    }

    @Override
    public CompoundTag save(CompoundTag tag, Provider provider) {
        ListTag saved = new ListTag();
        for (P page : pages.values()) {
            saved.add(page.save(new CompoundTag(), provider));
        }

        tag.putInt(COMPOUND_KEY_VERSION, FORMAT_VERSION);
        tag.put(COMPOUND_KEY_PORT_RECEIPTS, portReceipts.save());
        tag.put(COMPOUND_KEY_PUMP_CHAMBERS, pumpChambers.save(provider));
        tag.put(COMPOUND_KEY_LINES, saved);
        tag.putLong(COMPOUND_KEY_RETIRED_RELEASED, retiredReleased);
        return tag;
    }

    public PortReceipts portReceipts() {
        return portReceipts;
    }

    public C pumpChambers() {
        return pumpChambers;
    }

    public void forEachPage(Consumer<P> action) {
        pages.values().forEach(action);
    }

    public @Nullable P findPageAt(BlockPos pos) {
        return claims.findPageAt(pos);
    }

    public void addPage(P page) {
        BlockPos origin = page.origin();
        if (pages.containsKey(origin)) {
            throw new IllegalStateException("A gas ledger page already starts at " + origin + '.');
        }

        claims.claimPage(page);
        pages.put(origin, page);
        page.trackChanges(markDirty);
        setDirty();
    }

    public void removePage(P page) {
        BlockPos origin = page.origin();
        if (pages.get(origin) != page) {
            throw new IllegalStateException("Failed to remove the gas ledger page at " + origin + ": the supplied page is not the registered instance.");
        }

        claims.clearPageClaims(page);
        pages.remove(origin);
        setDirty();
    }

    public void recordRetiredRelease(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Gas ledger field '%s' must be non-negative; got %d GU.".formatted(COMPOUND_KEY_RETIRED_RELEASED, amount));
        }

        retiredReleased = Math.addExact(retiredReleased, amount);
        setDirty();
    }

    public interface LedgerPage {
        static boolean isUnencodableCell(BlockPos pos) {
            long packed = pos.asLong();
            return BlockPos.getX(packed) != pos.getX() || BlockPos.getY(packed) != pos.getY() || BlockPos.getZ(packed) != pos.getZ();
        }

        BlockPos origin();

        Direction direction();

        int length();

        CompoundTag save(CompoundTag tag, Provider provider);

        void trackChanges(Runnable markDirty);
    }

    public interface PumpChamberSection {
        ListTag save(Provider provider);

        void load(CompoundTag tag, Provider provider);
    }
}
