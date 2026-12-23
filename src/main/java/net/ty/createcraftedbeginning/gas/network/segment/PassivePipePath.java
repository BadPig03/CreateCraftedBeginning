package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static net.ty.createcraftedbeginning.gas.network.segment.GatedPipeLine.farEnd;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PassivePipePath {
    final @Nullable ReducingBendRoute reducer;
    final @Nullable PassiveSeries series;
    private final List<LocalGasNode> members;

    private PassivePipePath(List<LocalGasNode> members, @Nullable ReducingBendRoute reducer, @Nullable PassiveSeries series) {
        this.series = series;
        this.members = members;
        this.reducer = reducer;
        for (LocalGasNode node : members) {
            node.passivePath = this;
        }
    }

    static @Nullable PassivePipePath cached(LocalGasNode node) {
        return node.passivePath;
    }

    static final class Cache {
        private long revision;

        @Nullable PassivePipePath find(LocalGasNode pipe) {
            LocalGasNode root = pipe.representative();
            PassivePipePath path = cached(root);
            if (path != null || root.pathSearchRevision == revision) {
                return path;
            }

            return new Search(revision).trace(root);
        }

        void invalidate(LocalGasNode node) {
            revision++;
            PassivePipePath path = cached(node);
            if (path == null) {
                path = cached(node.representative());
            }

            if (path == null) {
                return;
            }

            for (LocalGasNode member : path.members) {
                member.passivePath = null;
                member.pathSearchRevision = Long.MIN_VALUE;
            }
        }
    }

    private static final class Search {
        private final List<LocalGasNode> members = new ArrayList<>();
        private final long revision;
        private boolean bent;

        private Search(long revision) {
            this.revision = revision;
        }

        private static boolean collect(LocalGasNode node, List<Link> exits) {
            for (ScheduledEdge edge : node.edges) {
                if (edge instanceof GasTransferEdge transfer) {
                    if (transfer.joined()) {
                        continue;
                    }

                    LocalGasNode peer = transfer.other(node);
                    if (peer == null || transfer.hasDrive() || !transfer.holdsPort(node) || peer.owner == null && !transfer.directStorage()) {
                        return false;
                    }

                    exits.add(new Link(transfer, node, peer, edge.version()));
                    continue;
                }

                if (!(edge instanceof GasBoundaryEdge boundary) || !boundary.holdsPort(node)) {
                    continue;
                }

                if (!boundary.isOpenPipeMouth()) {
                    return false;
                }

                exits.add(new Link(boundary, node, null, edge.version()));
            }

            return true;
        }

        private @Nullable PassivePipePath trace(LocalGasNode root) {
            List<Link> exits = exits(root);
            if (exits.size() != 2) {
                return null;
            }

            List<Link> left = new ArrayList<>();
            List<Link> right = new ArrayList<>();
            if (!walk(exits.getFirst(), left) || !walk(exits.getLast(), right)) {
                return null;
            }

            LocalGasNode start = left.getLast().to();
            LocalGasNode end = right.getLast().to();
            if (start != null && end != null && start.access().identifiesSameCompartment(end.access())) {
                return null;
            }

            List<Link> line = new ArrayList<>(left.size() + right.size());
            for (Link link : left.reversed()) {
                line.add(link.reversed());
            }

            line.addAll(right);
            return build(line);
        }

        private @Nullable PassivePipePath build(List<Link> line) {
            PassiveSeries series = PassiveSeries.create(line);
            if (!bent) {
                if (series == null) {
                    return null;
                }

                return new PassivePipePath(members, null, series);
            }

            long ceiling = Long.MAX_VALUE;
            boolean forward = true;
            for (Link link : line) {
                if (!(link.edge() instanceof GasTransferEdge transfer)) {
                    continue;
                }

                long limit = transfer.passageCeilingPa();
                if (limit >= ceiling) {
                    continue;
                }

                ceiling = limit;
                forward = transfer.permitsPassageFrom(Objects.requireNonNull(link.from()));
            }

            if (ceiling == Long.MAX_VALUE) {
                return new PassivePipePath(members, null, series);
            }

            ReducingBendRoute reducer = ReducingBendRoute.create(line, ceiling, forward);
            if (reducer == null) {
                return null;
            }

            return new PassivePipePath(members, reducer, series);
        }

        private boolean walk(Link link, List<Link> side) {
            while (true) {
                side.add(link);
                LocalGasNode node = link.to();
                if (node == null || node.owner == null) {
                    return true;
                }

                List<Link> pair = exits(node.representative());
                if (pair.size() != 2) {
                    return false;
                }

                link = pair.getFirst().edge() == link.edge() ? pair.getLast() : pair.getFirst();
            }
        }

        private List<Link> exits(LocalGasNode first) {
            if (first.pathSearchRevision == revision || cached(first) != null) {
                return List.of();
            }

            first.pathSearchRevision = revision;
            if (Objects.requireNonNull(first.owner).storage.junction() && !first.elbow) {
                return List.of();
            }

            bent |= first.elbow;
            members.add(first);
            LocalGasNode last = farEnd(first, true);
            List<Link> exits = new ArrayList<>(2);
            if (!collect(first, exits)) {
                return List.of();
            }

            if (first != last) {
                members.add(last);
                if (!collect(last, exits)) {
                    return List.of();
                }
            }

            return exits;
        }
    }
}
