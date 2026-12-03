package net.ty.createcraftedbeginning.content.opticalpower.network;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerNetwork.DynamicSourceFailure;
import net.ty.createcraftedbeginning.content.opticalpower.network.OpticalPowerSource.Source;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpticalPowerSourceRetries {
    static final int RETRY_DELAY_TICKS = 20;

    private final Map<BlockPos, Retry> byContact = new HashMap<>();
    private final Long2ObjectOpenHashMap<Set<BlockPos>> contactsByConsumer = new Long2ObjectOpenHashMap<>();
    private boolean needsPruning;

    @Nullable Retry find(BlockPos pos, Block provider) {
        Retry retry = byContact.get(pos);
        if (retry == null || retry.provider() != provider) {
            return null;
        }

        return retry;
    }

    @Nullable Retry match(BlockPos contact, Block provider, Source source, @Nullable Retry direct) {
        if (byContact.isEmpty()) {
            return null;
        }

        if (!source.topologyValid()) {
            if (direct == null) {
                return null;
            }

            return new Retry(provider, direct.tick(), direct.verifyDynamic(), Set.of(contact));
        }

        long tick = Long.MIN_VALUE;
        boolean verifyDynamic = false;
        if (direct != null) {
            tick = direct.tick();
            verifyDynamic = direct.verifyDynamic();
        }
        Retry logical = find(source.key(), provider);
        if (logical != null) {
            tick = Math.max(tick, logical.tick());
            verifyDynamic |= logical.verifyDynamic();
        }
        for (BlockPos dependency : source.dependencies()) {
            Retry retry = find(dependency, provider);
            if (retry == null) {
                continue;
            }

            tick = Math.max(tick, retry.tick());
            verifyDynamic |= retry.verifyDynamic();
        }
        if (tick == Long.MIN_VALUE) {
            return null;
        }

        return new Retry(provider, tick, verifyDynamic, Retry.contacts(contact, source));
    }

    Retry defer(Level level, BlockPos pos, Block provider, @Nullable Source source, RuntimeException failure) {
        Retry previous = find(pos, provider);
        if (previous == null) {
            CCBAPI.LOGGER.warn("Failed to read the optical source at {} in dimension '{}'; retrying its network after {} ticks.", pos, level.dimension().location(), RETRY_DELAY_TICKS, failure);
        }
        Set<BlockPos> contacts = source == null ? Set.of(pos.immutable()) : Retry.contacts(pos, source);
        Retry retry = new Retry(provider, level.getGameTime() + RETRY_DELAY_TICKS, source != null || previous != null && previous.verifyDynamic(), contacts);
        remember(retry);
        return retry;
    }

    Retry defer(Level level, DynamicSourceFailure failure) {
        return defer(level, failure.contact, failure.provider, failure.source, failure);
    }

    void remember(Retry retry) {
        for (BlockPos contact : retry.contacts()) {
            byContact.put(contact, retry);
        }
        needsPruning = true;
    }

    void recover(Retry retry) {
        for (BlockPos contact : retry.contacts()) {
            if (find(contact, retry.provider()) == null) {
                continue;
            }

            byContact.remove(contact);
        }
    }

    void invalidateAt(Level level, BlockPos pos) {
        Retry retry = byContact.get(pos);
        if (retry == null || !level.isLoaded(pos) || level.getBlockState(pos).getBlock() == retry.provider()) {
            return;
        }

        byContact.remove(pos);
    }

    void await(long consumer, Set<BlockPos> contacts) {
        if (contacts.isEmpty()) {
            return;
        }

        Set<BlockPos> previous = contactsByConsumer.get(consumer);
        if (previous != null && !contacts.containsAll(previous)) {
            Set<BlockPos> unresolved = new HashSet<>(contacts);
            for (BlockPos contact : previous) {
                Retry retry = byContact.get(contact);
                if (retry == null || !retry.verifyDynamic()) {
                    continue;
                }

                unresolved.add(contact);
            }
            contacts = Set.copyOf(unresolved);
        }
        contactsByConsumer.put(consumer, contacts);
        needsPruning = true;
    }

    void release(long consumer) {
        if (contactsByConsumer.remove(consumer) == null) {
            return;
        }

        needsPruning = true;
    }

    void pruneUnobserved() {
        if (!needsPruning) {
            return;
        }

        needsPruning = false;
        if (byContact.isEmpty()) {
            return;
        }

        Set<Set<BlockPos>> groups = Collections.newSetFromMap(new IdentityHashMap<>());
        groups.addAll(contactsByConsumer.values());
        Set<BlockPos> observed = new HashSet<>();
        for (Set<BlockPos> contacts : groups) {
            observed.addAll(contacts);
        }
        byContact.keySet().retainAll(observed);
    }

    record Retry(Block provider, long tick, boolean verifyDynamic, Set<BlockPos> contacts) {
        private static Set<BlockPos> contacts(BlockPos contact, Source source) {
            Set<BlockPos> positions = new HashSet<>(source.dependencies());
            positions.add(source.key());
            positions.add(contact.immutable());
            return Set.copyOf(positions);
        }
    }
}
