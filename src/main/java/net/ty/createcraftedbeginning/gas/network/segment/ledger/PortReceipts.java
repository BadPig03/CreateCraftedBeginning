package net.ty.createcraftedbeginning.gas.network.segment.ledger;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class PortReceipts {
    private static final String COMPOUND_KEY_POSITION = "Position";
    private static final String COMPOUND_KEY_SEQUENCE = "Sequence";
    private static final String COMPOUND_KEY_PORT_RECEIPT = "CCBPortReceipt";
    private static final String COMPOUND_KEY_PERSISTENT_DATA = "NeoForgeData";

    private final Map<BlockPos, Long> sequences = new HashMap<>();
    private final Runnable markDirty;

    PortReceipts(Runnable markDirty) {
        this.markDirty = markDirty;
    }

    public void record(BlockEntity owner) {
        BlockPos pos = owner.getBlockPos();
        long sequence = Math.incrementExact(expectedSequence(pos));
        sequences.put(pos.immutable(), sequence);
        owner.getPersistentData().putLong(COMPOUND_KEY_PORT_RECEIPT, sequence);
        owner.setChanged();
        markDirty.run();
    }

    public void forgetReceipt(BlockPos pos) {
        if (sequences.remove(pos) == null) {
            return;
        }

        markDirty.run();
    }

    public void clearCapturedReceipt(BlockPos pos, CompoundTag capturedData) {
        long expected = expectedSequence(pos);
        if (expected == 0 || !capturedData.contains(COMPOUND_KEY_PERSISTENT_DATA, Tag.TAG_COMPOUND)) {
            return;
        }

        CompoundTag persistent = capturedData.getCompound(COMPOUND_KEY_PERSISTENT_DATA);
        if (!persistent.contains(COMPOUND_KEY_PORT_RECEIPT, Tag.TAG_LONG) || persistent.getLong(COMPOUND_KEY_PORT_RECEIPT) != expected) {
            return;
        }

        persistent.remove(COMPOUND_KEY_PORT_RECEIPT);
    }

    ListTag save() {
        ListTag saved = new ListTag();
        sequences.forEach((pos, sequence) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong(COMPOUND_KEY_POSITION, pos.asLong());
            entry.putLong(COMPOUND_KEY_SEQUENCE, sequence);
            saved.add(entry);
        });
        return saved;
    }

    void load(CompoundTag entry) {
        if (!entry.contains(COMPOUND_KEY_POSITION, Tag.TAG_LONG) || !entry.contains(COMPOUND_KEY_SEQUENCE, Tag.TAG_LONG)) {
            throw new IllegalArgumentException("Invalid finite gas port receipt.");
        }

        BlockPos pos = BlockPos.of(entry.getLong(COMPOUND_KEY_POSITION));
        long sequence = entry.getLong(COMPOUND_KEY_SEQUENCE);
        if (sequence <= 0 || sequences.putIfAbsent(pos, sequence) != null) {
            throw new IllegalArgumentException("Invalid finite gas port receipt.");
        }
    }

    private long expectedSequence(BlockPos pos) {
        return sequences.getOrDefault(pos, 0L);
    }
}
