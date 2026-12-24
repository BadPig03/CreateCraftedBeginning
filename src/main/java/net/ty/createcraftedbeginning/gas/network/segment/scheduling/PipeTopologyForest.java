package net.ty.createcraftedbeginning.gas.network.segment.scheduling;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTour.CutRoots;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class PipeTopologyForest {
    private static final int TOPOLOGY_STEPS_PER_TICK = 16;
    private final LinkedHashSet<Connection> pendingChanges = new LinkedHashSet<>();
    private final Map<TopologyNode, Map<TopologyNode, Connection>> adjacent = new HashMap<>();
    private final Map<PipeTour, Set<Connection>> nonTreeLinks = new HashMap<>();
    private final boolean trackUnresolved;
    private @Nullable CutSearch cutSearch;
    private long revision;

    public PipeTopologyForest() {
        this(false);
    }

    public PipeTopologyForest(boolean trackUnresolved) {
        this.trackUnresolved = trackUnresolved;
    }

    public static TopologyNode createNode() {
        return new PipeTour(true);
    }

    private static void join(Connection link) {
        PipeTour first = link.first;
        PipeTour second = link.second;
        TreeArcs arcs = new TreeArcs(new PipeTour(false), new PipeTour(false));
        link.treeArcs = arcs;
        PipeTour.link(first, second, arcs.forward, arcs.back);
    }

    public @Nullable TopologyNode resolvedComponent(TopologyNode node) {
        PipeTour root = ((PipeTour) node).root();
        CutSearch search = cutSearch;
        if (root.unresolvedLinks() != 0 || search != null && (root == search.first || root == search.second)) {
            return null;
        }

        return root;
    }

    public long revision() {
        return revision;
    }

    public void registerEdge(TopologyNode first, TopologyNode second, EdgeRegistration edge) {
        Map<TopologyNode, Connection> local = adjacent.computeIfAbsent(first, ignored -> new HashMap<>());
        Connection link = local.get(second);
        if (link == null) {
            link = new Connection((PipeTour) first, (PipeTour) second);
            local.put(second, link);
            adjacent.computeIfAbsent(second, ignored -> new HashMap<>()).put(first, link);
        }

        link.edges.add(edge);
        boolean applied = link.applied;
        if (!applied) {
            pendingChanges.add(link);
        }

        if (trackUnresolved) {
            setUnresolved(link, !applied);
        }

        edge.setRegistered(applied);
    }

    public void unregisterEdge(TopologyNode first, TopologyNode second, EdgeRegistration edge) {
        Map<TopologyNode, Connection> peers = adjacent.get(first);
        Connection link = peers == null ? null : peers.get(second);
        if (link == null || !link.edges.remove(edge) || !link.edges.isEmpty()) {
            return;
        }

        pendingChanges.add(link);
        if (!trackUnresolved) {
            return;
        }

        setUnresolved(link, link.applied);
    }

    public void advance() {
        advance(TOPOLOGY_STEPS_PER_TICK);
    }

    public void advance(int steps) {
        for (int i = 0; i < steps; i++) {
            CutSearch search = cutSearch;
            if (search != null) {
                advanceCutSearch(search);
                continue;
            }

            if (pendingChanges.isEmpty()) {
                return;
            }

            applyConnectionChange(pendingChanges.removeFirst());
        }
    }

    private void setUnresolved(Connection link, boolean unresolved) {
        if (link.unresolved == unresolved) {
            return;
        }

        link.unresolved = unresolved;
        int delta = unresolved ? 1 : -1;
        link.first.changeUnresolvedLinks(delta);
        link.second.changeUnresolvedLinks(delta);
        revision++;
    }

    private void applyConnectionChange(Connection link) {
        boolean wanted = !link.edges.isEmpty();
        if (wanted && !link.applied) {
            if (link.first.root() == link.second.root()) {
                updateNonTreeLink(link, true);
            }
            else {
                join(link);
            }

            link.applied = true;
        }
        else if (!wanted && link.applied) {
            TreeArcs arcs = link.treeArcs;
            if (arcs == null) {
                updateNonTreeLink(link, false);
            }
            else {
                cut(arcs);
                link.treeArcs = null;
            }

            link.applied = false;
        }

        if (trackUnresolved) {
            setUnresolved(link, false);
        }

        if (!wanted) {
            forget(link.first, link.second);
            forget(link.second, link.first);
            return;
        }

        for (EdgeRegistration edge : link.edges) {
            edge.setRegistered(true);
        }
    }

    private void forget(TopologyNode first, TopologyNode second) {
        Map<TopologyNode, Connection> peers = Objects.requireNonNull(adjacent.get(first), "An applied connection change must have an indexed endpoint.");
        peers.remove(second);
        if (!peers.isEmpty()) {
            return;
        }

        adjacent.remove(first);
    }

    private void cut(TreeArcs arcs) {
        CutRoots roots = PipeTour.cut(arcs.forward, arcs.back);
        PipeTour first = roots.first();
        PipeTour second = roots.second();
        int firstCount = first.nonTreeVertexCount();
        int secondCount = second.nonTreeVertexCount();
        if (firstCount == 0 || secondCount == 0) {
            return;
        }

        cutSearch = new CutSearch(first, second, firstCount <= secondCount ? first : second);
    }

    private void updateNonTreeLink(Connection link, boolean add) {
        updateNonTreeLink(link.first, link, add);
        updateNonTreeLink(link.second, link, add);
    }

    private void updateNonTreeLink(PipeTour endpoint, Connection link, boolean add) {
        if (add) {
            nonTreeLinks.computeIfAbsent(endpoint, ignored -> new LinkedHashSet<>()).add(link);
            endpoint.updateNonTreeMembership(true);
            return;
        }

        Set<Connection> links = Objects.requireNonNull(nonTreeLinks.get(endpoint), "A non-tree connection must have an indexed endpoint.");
        links.remove(link);
        boolean hasLinks = !links.isEmpty();
        if (!hasLinks) {
            nonTreeLinks.remove(endpoint);
        }

        endpoint.updateNonTreeMembership(hasLinks);
    }

    private void advanceCutSearch(CutSearch search) {
        PipeTour root = search.searchRoot;
        PipeTour endpoint = root.selectNonTreeVertex(search.nextVertex++);
        Set<Connection> links = Objects.requireNonNull(nonTreeLinks.get(endpoint), "A cut search vertex must have indexed non-tree connections.");
        for (Connection link : links) {
            if (link.edges.isEmpty() || link.first.root() == link.second.root()) {
                continue;
            }

            cutSearch = null;
            updateNonTreeLink(link, false);
            join(link);
            if (trackUnresolved) {
                revision++;
            }

            return;
        }

        if (search.nextVertex != root.nonTreeVertexCount()) {
            return;
        }

        cutSearch = null;
        if (!trackUnresolved) {
            return;
        }

        revision++;
    }

    public sealed interface TopologyNode permits PipeTour {
        boolean allowsRotation();

        void updateRotationBlockers(boolean added);

        boolean allowsPassiveSharing();

        void updatePassiveReliefs(boolean added);

        boolean containsPump();

        void updatePumps(boolean added);
    }

    @FunctionalInterface
    public interface EdgeRegistration {
        @SuppressWarnings("EmptyMethod")
        void setRegistered(boolean registered);
    }

    private static final class Connection {
        private final PipeTour first;
        private final PipeTour second;
        private final Set<EdgeRegistration> edges = new LinkedHashSet<>();
        private boolean applied;
        private boolean unresolved;
        private @Nullable TreeArcs treeArcs;

        private Connection(PipeTour first, PipeTour second) {
            this.first = first;
            this.second = second;
        }
    }

    private static final class CutSearch {
        private final PipeTour first;
        private final PipeTour second;
        private final PipeTour searchRoot;
        private int nextVertex;

        private CutSearch(PipeTour first, PipeTour second, PipeTour searchRoot) {
            this.first = first;
            this.second = second;
            this.searchRoot = searchRoot;
        }
    }

    private record TreeArcs(PipeTour forward, PipeTour back) {
    }
}
