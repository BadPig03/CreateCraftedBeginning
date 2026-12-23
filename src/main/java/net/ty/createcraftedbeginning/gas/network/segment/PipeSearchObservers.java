package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.SequencedMap;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeSearchObservers<S> {
    private final Map<LocalGasNode, Set<S>> byNode = new IdentityHashMap<>();

    boolean isEmpty() {
        return byNode.isEmpty();
    }

    Set<S> at(LocalGasNode node) {
        Set<S> searches = byNode.get(node);
        if (searches == null) {
            return Collections.emptySet();
        }

        return searches;
    }

    <T> void register(S search, SequencedMap<LocalGasNode, T> watched, LocalGasNode node, T state) {
        watched.put(node, state);
        byNode.computeIfAbsent(node, ignored -> new LinkedHashSet<>()).add(search);
    }

    boolean removeFirst(S search, SequencedMap<LocalGasNode, ?> watched) {
        if (watched.isEmpty()) {
            return false;
        }

        LocalGasNode node = watched.sequencedKeySet().removeFirst();
        Set<S> searches = byNode.get(node);
        searches.remove(search);
        if (searches.isEmpty()) {
            byNode.remove(node);
        }

        return true;
    }
}
