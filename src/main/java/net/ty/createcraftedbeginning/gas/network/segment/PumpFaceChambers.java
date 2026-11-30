package net.ty.createcraftedbeginning.gas.network.segment;

import com.mojang.logging.LogUtils;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagTypes;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.PumpChamberSection;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PumpFaceChambers implements PumpChamberSection {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String COMPOUND_KEY_PUMP_ID = "CCBChamberPumpId";
    private static final String COMPOUND_KEY_LOWER = "Lower";
    private static final String COMPOUND_KEY_AXIS = "Axis";
    private static final String COMPOUND_KEY_LOWER_ID = "LowerId";
    private static final String COMPOUND_KEY_UPPER_ID = "UpperId";
    private static final String COMPOUND_KEY_AMOUNT = "Amount";
    private static final String COMPOUND_KEY_CLOSING = "Closing";
    private static final String COMPOUND_KEY_FROZEN = "Frozen";
    private static final long LEGACY_VOLUME_LITERS = 250;
    private final Runnable markDirty;
    private final LongConsumer recordRetiredRelease;
    private final Map<Face, Chamber> chambers = new LinkedHashMap<>();
    private final ArrayDeque<Chamber> pendingRecovery = new ArrayDeque<>();
    private final ArrayDeque<Chamber> pendingClosures = new ArrayDeque<>();

    PumpFaceChambers(Runnable markDirty, LongConsumer recordRetiredRelease) {
        this.markDirty = markDirty;
        this.recordRetiredRelease = recordRetiredRelease;
    }

    private static boolean hasPumpIdMismatch(AirtightPumpBlockEntity pump, UUID expectedId) {
        CompoundTag data = pump.getPersistentData();
        return !data.hasUUID(COMPOUND_KEY_PUMP_ID) || !data.getUUID(COMPOUND_KEY_PUMP_ID).equals(expectedId);
    }

    private static void requireField(CompoundTag tag, String key, int expectedType) {
        int type = tag.getTagType(key);
        if (type != expectedType) {
            throw new IllegalArgumentException("Pump chamber field '%s' must be %s; got tag ID %d.".formatted(key, TagTypes.getType(expectedType).getPrettyName(), type));
        }
    }

    private static UUID requirePumpId(CompoundTag tag, String key, Face face) {
        if (!tag.hasUUID(key)) {
            throw new IllegalArgumentException("Pump chamber at %s toward '%s' requires a UUID in field '%s'; got tag ID %d with %d UUID integers.".formatted(face.lower, face.forward.getName(), key, tag.getTagType(key), tag.getIntArray(key).length));
        }

        return tag.getUUID(key);
    }

    private static boolean readFlag(CompoundTag tag, String key, Face face) {
        if (!tag.contains(key)) {
            return false;
        }

        requireField(tag, key, Tag.TAG_BYTE);
        byte value = tag.getByte(key);
        if (value != 0 && value != 1) {
            throw new IllegalArgumentException("Pump chamber field '%s' at %s toward '%s' must be 0 or 1; got %d.".formatted(key, face.lower, face.forward.getName(), value));
        }

        return value == 1;
    }

    @Override
    public ListTag save(Provider provider) {
        ListTag saved = new ListTag();
        for (Chamber chamber : chambers.values()) {
            CompoundTag tag = chamber.inventory.write(provider, new CompoundTag());
            tag.putLong(COMPOUND_KEY_LOWER, chamber.face.lower.asLong());
            tag.putString(COMPOUND_KEY_AXIS, chamber.face.forward.getName());
            tag.putUUID(COMPOUND_KEY_LOWER_ID, chamber.lowerId);
            tag.putUUID(COMPOUND_KEY_UPPER_ID, chamber.upperId);
            tag.putLong(COMPOUND_KEY_AMOUNT, chamber.inventory.getStoredAmount());
            tag.putBoolean(COMPOUND_KEY_CLOSING, chamber.state == State.CLOSING);
            tag.putBoolean(COMPOUND_KEY_FROZEN, chamber.state == State.FROZEN);
            saved.add(tag);
        }

        return saved;
    }

    @Override
    public void load(CompoundTag tag, Provider provider) {
        requireField(tag, COMPOUND_KEY_LOWER, Tag.TAG_LONG);
        requireField(tag, COMPOUND_KEY_AXIS, Tag.TAG_STRING);
        requireField(tag, COMPOUND_KEY_AMOUNT, Tag.TAG_LONG);
        BlockPos lower = BlockPos.of(tag.getLong(COMPOUND_KEY_LOWER));
        String axis = tag.getString(COMPOUND_KEY_AXIS);
        Direction forward = Direction.byName(axis);
        if (forward == null || forward.getAxisDirection() != AxisDirection.POSITIVE) {
            throw new IllegalArgumentException("Pump chamber field '%s' at %s must name a positive direction; got '%s'.".formatted(COMPOUND_KEY_AXIS, lower, axis));
        }

        Face face = new Face(lower, forward);
        UUID lowerId = requirePumpId(tag, COMPOUND_KEY_LOWER_ID, face);
        UUID upperId = requirePumpId(tag, COMPOUND_KEY_UPPER_ID, face);
        boolean closing = readFlag(tag, COMPOUND_KEY_CLOSING, face);
        boolean frozen = readFlag(tag, COMPOUND_KEY_FROZEN, face);
        if (closing && frozen) {
            throw new IllegalArgumentException("Pump chamber at %s toward '%s' cannot have both '%s' and '%s' set.".formatted(lower, axis, COMPOUND_KEY_CLOSING, COMPOUND_KEY_FROZEN));
        }

        State state = State.OPEN;
        if (closing) {
            state = State.CLOSING;
        }
        else if (frozen) {
            state = State.FROZEN;
        }

        Chamber chamber = new Chamber(face, lowerId, upperId, state);
        GasTank tank = chamber.inventory;
        tank.read(provider, tag).requireAccepted();
        long restored = tank.getStoredAmount();
        long amount = tag.getLong(COMPOUND_KEY_AMOUNT);
        if (restored != amount) {
            throw new IllegalArgumentException("Pump chamber at %s toward '%s' must restore %d GU from '%s'; got %d GU.".formatted(lower, axis, amount, COMPOUND_KEY_AMOUNT, restored));
        }

        if (chambers.putIfAbsent(face, chamber) != null) {
            throw new IllegalArgumentException("Duplicate saved pump chamber at %s toward '%s'.".formatted(lower, axis));
        }

        if (state == State.CLOSING) {
            pendingClosures.addLast(chamber);
        }
        else if (state == State.OPEN) {
            pendingRecovery.addLast(chamber);
        }
    }

    void recover(ServerLevel level, int budget, Recovery receiver) {
        int count = Math.min(budget, pendingRecovery.size());
        for (int i = 0; i < count; i++) {
            Chamber chamber = pendingRecovery.removeFirst();
            if (!chamber.isAvailable()) {
                continue;
            }

            Face face = chamber.face;
            Direction axis = face.forward;
            BlockPos lower = face.lower;
            BlockPos upper = lower.relative(axis);
            if (!GasNetworkChunks.isLoaded(level, lower) || !GasNetworkChunks.isLoaded(level, upper)) {
                pendingRecovery.addLast(chamber);
                continue;
            }

            if (!(level.getBlockEntity(lower) instanceof AirtightPumpBlockEntity first) || !(level.getBlockEntity(upper) instanceof AirtightPumpBlockEntity second) || hasPumpIdMismatch(first, chamber.lowerId) || hasPumpIdMismatch(second, chamber.upperId)) {
                chamber.setState(State.FROZEN);
                LOGGER.error("Froze legacy pump gas at {} toward '{}' because the saved pump identities do not match.", lower, axis.getName());
                continue;
            }

            try {
                if (!chamber.inventory.isEmpty()) {
                    receiver.recover(upper.relative(axis), axis.getOpposite(), chamber.inventory);
                }

                if (!chamber.inventory.isEmpty()) {
                    receiver.recover(lower.relative(axis.getOpposite()), axis, chamber.inventory);
                }
            }
            finally {
                if (chamber.inventory.isEmpty()) {
                    chambers.remove(face);
                    markDirty.run();
                }
                else {
                    pendingRecovery.addLast(chamber);
                }
            }
        }
    }

    void beginClose(AirtightPumpBlockEntity pump, Direction side) {
        BlockPos pumpPos = pump.getBlockPos();
        Face face = Face.of(pumpPos, side);
        Chamber chamber = chambers.get(face);
        if (chamber == null || !chamber.isAvailable()) {
            return;
        }

        UUID expectedId = pumpPos.equals(face.lower) ? chamber.lowerId : chamber.upperId;
        if (hasPumpIdMismatch(pump, expectedId)) {
            chamber.setState(State.FROZEN);
            LOGGER.error("Froze the pump chamber at {} toward '{}' because the removed pump does not match its saved identity.", face.lower, face.forward.getName());
            return;
        }

        chamber.setState(State.CLOSING);
        pendingClosures.addLast(chamber);
    }

    void settleClosures(int budget, Consumer<BlockPos> changed) {
        for (int i = 0; i < budget && !pendingClosures.isEmpty(); i++) {
            Chamber chamber = pendingClosures.getFirst();
            recordRetiredRelease.accept(chamber.inventory.getStoredAmount());
            chambers.remove(chamber.face);
            pendingClosures.removeFirst();
            chamber.notifyEnds(changed);
        }
    }

    private record Face(BlockPos lower, Direction forward) {
        private static Face of(BlockPos pos, Direction side) {
            if (side.getAxisDirection() == AxisDirection.NEGATIVE) {
                return new Face(pos.relative(side), side.getOpposite());
            }

            return new Face(pos.immutable(), side);
        }
    }

    private enum State {
        OPEN, CLOSING, FROZEN
    }

    @FunctionalInterface
    interface Recovery {
        void recover(BlockPos pos, Direction side, GasTank legacy);
    }

    private final class Chamber {
        private final GasTank inventory;
        private final Face face;
        private final UUID lowerId;
        private final UUID upperId;
        private State state;

        private Chamber(Face face, UUID lowerId, UUID upperId, State state) {
            this.face = face;
            this.lowerId = lowerId;
            this.upperId = upperId;
            this.state = state;
            inventory = new GasTank(LEGACY_VOLUME_LITERS, GasPressureLimits.SAFE_PRESSURE_PA) {
                @Override
                protected void onStateChanged() {
                    markDirty.run();
                }
            };
        }

        boolean isAvailable() {
            return state == State.OPEN;
        }

        void notifyEnds(Consumer<BlockPos> listener) {
            BlockPos upper = face.lower.relative(face.forward);
            try {
                listener.accept(face.lower);
            }
            catch (RuntimeException | Error first) {
                try {
                    listener.accept(upper);
                }
                catch (RuntimeException | Error second) {
                    if (first != second) {
                        first.addSuppressed(second);
                    }
                }

                throw first;
            }

            listener.accept(upper);
        }

        private void setState(State state) {
            this.state = state;
            markDirty.run();
        }
    }
}
