package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class LaserReceiverInputs<I, L> {
    private final L dark;
    private final Map<BlockPos, Receiver> receivers = new HashMap<>();
    private final Map<BlockPos, Map<BlockPos, I>> published = new HashMap<>();
    private final Map<BlockPos, Map<BlockPos, I>> pending = new HashMap<>();

    protected LaserReceiverInputs(L dark) {
        this.dark = dark;
    }

    public final L at(BlockPos pos) {
        Receiver receiver = receivers.get(pos);
        if (receiver == null) {
            return dark;
        }

        if (receiver.light == null) {
            receiver.light = sum(receiver.sources.values());
        }
        return receiver.light;
    }

    public final void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        if (previous != null && (published.containsKey(previous.emitter()) || pending.containsKey(previous.emitter()))) {
            pending.put(previous.emitter(), Map.of());
        }
        if (next == null) {
            return;
        }

        List<StraightLaserHit> hits = next.hit().receivers();
        Map<BlockPos, I> inputs = Map.of();
        for (StraightLaserHit hit : hits) {
            BlockPos target = hit.obstacle();
            if (target == null) {
                continue;
            }

            I input = measure(next, hit, target, inputs.get(target));
            if (input == null) {
                continue;
            }

            if (hits.size() == 1) {
                inputs = Map.of(target.immutable(), input);
                break;
            }

            if (inputs.isEmpty()) {
                inputs = new HashMap<>();
            }
            inputs.put(target.immutable(), input);
        }
        if (!inputs.isEmpty()) {
            pending.put(next.emitter(), inputs);
        }
    }

    public final void removeEmitter(BlockPos emitter) {
        pending.remove(emitter);
        update(emitter, Map.of());
    }

    public final void publish() {
        pending.forEach(this::update);
        pending.clear();
    }

    protected abstract @Nullable I measure(StraightLaserBeam beam, StraightLaserHit hit, BlockPos target, @Nullable I previous);

    protected abstract L sum(Collection<I> sources);

    private void update(BlockPos emitter, Map<BlockPos, I> inputs) {
        Map<BlockPos, I> previous = inputs.isEmpty() ? published.remove(emitter) : published.put(emitter, inputs);
        if (previous != null) {
            for (BlockPos target : previous.keySet()) {
                if (inputs.containsKey(target)) {
                    continue;
                }

                Receiver old = receivers.get(target);
                old.sources.remove(emitter);
                old.light = null;
                if (old.sources.isEmpty()) {
                    receivers.remove(target);
                }
            }
        }
        for (Entry<BlockPos, I> entry : inputs.entrySet()) {
            BlockPos target = entry.getKey();
            I input = entry.getValue();
            if (previous != null && input.equals(previous.get(target))) {
                continue;
            }

            Receiver receiver = receivers.computeIfAbsent(target, ignored -> new Receiver());
            receiver.sources.put(emitter, input);
            receiver.light = null;
        }
    }

    private final class Receiver {
        private final Map<BlockPos, I> sources = new HashMap<>();
        private @Nullable L light;
    }
}
