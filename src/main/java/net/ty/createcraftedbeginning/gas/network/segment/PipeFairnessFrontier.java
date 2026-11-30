package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeFairnessFrontier {
    private static final int SEARCH_LIMIT = 4;
    private final ArrayDeque<Search> searches = new ArrayDeque<>();
    private final LinkedHashSet<LocalGasNode> waiting = new LinkedHashSet<>();
    private long nextOrder;

    static LocalGasNode representative(LocalGasNode pipe) {
        Span span = pipe.span();
        if (span != null) {
            return span.first();
        }

        return pipe;
    }

    @Nullable Region assignedRegion(LocalGasNode pipe) {
        if (pipe.owner == null) {
            return null;
        }

        return representative(pipe).fairnessRegion;
    }

    @Nullable Region currentRegion(LocalGasNode pipe) {
        Region region = assignedRegion(pipe);
        if (region != null && region.valid()) {
            return region;
        }

        return null;
    }

    @Nullable Region request(LocalGasNode pipe) {
        if (pipe.owner == null) {
            return null;
        }

        LocalGasNode root = representative(pipe);
        Region region = root.fairnessRegion;
        if (region != null) {
            if (region.valid()) {
                return region;
            }

            if (region.isDiscovering()) {
                return null;
            }
        }

        if (waiting.isEmpty() && searches.size() < SEARCH_LIMIT) {
            start(root);
        }
        else if (waiting.size() < SEARCH_LIMIT) {
            waiting.add(root);
        }

        return null;
    }

    int tick(int maxChecks) {
        int checks = 0;
        while (checks < maxChecks) {
            startWaitingSearches();
            Search search = searches.peekFirst();
            if (search == null) {
                break;
            }

            if (!search.region.intact) {
                searches.removeFirst();
                continue;
            }

            search.advance();
            checks++;
            searches.removeFirst();
            if (!search.region.intact) {
                continue;
            }

            if (search.visits.isEmpty()) {
                search.region.ports = Collections.unmodifiableList(search.ports);
                search.region.complete = true;
                continue;
            }

            searches.addLast(search);
        }

        return checks;
    }

    void invalidate(LocalGasNode pipe) {
        if (pipe.owner == null) {
            return;
        }

        waiting.remove(pipe);
        Region direct = pipe.fairnessRegion;
        if (direct != null) {
            direct.survivor().invalidate();
        }

        LocalGasNode first = representative(pipe);
        if (first == pipe) {
            return;
        }

        waiting.remove(first);
        Region region = first.fairnessRegion;
        if (region != null && region != direct) {
            region.survivor().invalidate();
        }
    }

    private void start(LocalGasNode pipe) {
        Search search = new Search(nextOrder++);
        search.add(pipe);
        searches.addLast(search);
    }

    private void startWaitingSearches() {
        while (searches.size() < SEARCH_LIMIT && !waiting.isEmpty()) {
            LocalGasNode pipe = waiting.removeFirst();
            LocalGasNode root = representative(pipe);
            Region region = root.fairnessRegion;
            if (region != null && (region.valid() || region.isDiscovering())) {
                continue;
            }

            start(root);
        }
    }

    static final class Region {
        @Nullable PipeOutletFairness fairness;
        private final long order;
        private @Nullable Region supersededBy;
        private List<Port> ports = List.of();
        private int compartments;
        private boolean intact = true;
        private boolean complete;

        private Region(long order) {
            this.order = order;
        }

        boolean valid() {
            return intact && complete;
        }

        boolean includes(LocalGasNode pipe) {
            return valid() && pipe.owner != null && representative(pipe).fairnessRegion == this;
        }

        int compartments() {
            return compartments;
        }

        List<Port> ports() {
            return ports;
        }

        private Region survivor() {
            Region region = this;
            Region next = region.supersededBy;
            while (next != null) {
                region = next;
                next = region.supersededBy;
            }

            return region;
        }

        private boolean isDiscovering() {
            Region region = survivor();
            return region.intact && !region.complete;
        }

        private void supersedeWith(Region winner) {
            invalidate();
            supersededBy = winner;
        }

        private void invalidate() {
            intact = false;
            ports = List.of();
            fairness = null;
        }
    }

    record Port(ScheduledEdge edge, LocalGasNode pipe) {
    }

    private static final class Search {
        private final Region region;
        private final ArrayDeque<Visit> visits = new ArrayDeque<>();
        private final List<Port> ports = new ArrayList<>();

        private Search(long order) {
            region = new Region(order);
        }

        private void advance() {
            Visit visit = visits.getFirst();
            LocalGasNode pipe = visit.pipe;
            if (visit.nextEdge >= pipe.edges.size()) {
                if (pipe == visit.last) {
                    visits.removeFirst();
                    return;
                }

                visit.pipe = visit.last;
                visit.nextEdge = 0;
                return;
            }

            ScheduledEdge edge = pipe.edges.get(visit.nextEdge++);
            LocalGasNode peer = edge.fairPeer(pipe);
            if (!region.intact) {
                return;
            }

            if (peer != null) {
                add(peer);
                return;
            }

            if (edge.isFairOutlet(pipe) && region.intact) {
                ports.add(new Port(edge, pipe));
            }
        }

        private void add(LocalGasNode pipe) {
            Span span = pipe.span();
            LocalGasNode first = pipe;
            LocalGasNode last = pipe;
            if (span != null) {
                first = span.first();
                last = span.last();
            }

            Region previous = first.fairnessRegion;
            if (previous == region) {
                return;
            }

            if (previous != null) {
                Region other = previous.survivor();
                if (other != region && other.intact) {
                    if (other.complete || other.order < region.order) {
                        region.supersedeWith(other);
                        return;
                    }

                    other.supersedeWith(region);
                }
            }

            first.fairnessRegion = region;
            if (first != last) {
                last.fairnessRegion = region;
            }

            region.compartments++;
            visits.addLast(new Visit(first, last));
        }
    }

    private static final class Visit {
        private final LocalGasNode last;
        private LocalGasNode pipe;
        private int nextEdge;

        private Visit(LocalGasNode first, LocalGasNode last) {
            pipe = first;
            this.last = last;
        }
    }
}
