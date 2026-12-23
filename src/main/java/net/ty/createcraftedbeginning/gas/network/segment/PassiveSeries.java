package net.ty.createcraftedbeginning.gas.network.segment;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.gas.network.segment.ActiveGasNetworks.EdgeMembership;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PassiveSeries {
    private final Reference2IntOpenHashMap<ScheduledEdge> positions;
    private final List<Link> reducers = new ArrayList<>();
    private final Link first;
    private final Link last;
    private final int end;
    private boolean forward = true;
    private boolean backward = true;
    private boolean relay;

    private PassiveSeries(List<Link> line) {
        first = line.getFirst();
        last = line.getLast();
        end = line.size() - 1;
        positions = new Reference2IntOpenHashMap<>(line.size());
        positions.defaultReturnValue(-1);
        for (int i = 0; i <= end; i++) {
            Link link = line.get(i);
            ScheduledEdge edge = link.edge();
            positions.put(edge, i);
            if (!(edge instanceof GasTransferEdge transfer)) {
                continue;
            }

            LocalGasNode from = Objects.requireNonNull(link.from());
            LocalGasNode to = Objects.requireNonNull(link.to());
            forward &= transfer.permitsPassageFrom(from);
            backward &= transfer.permitsPassageFrom(to);
            relay |= transfer.isRelayContact();
            if (transfer.passageCeilingPa() == Long.MAX_VALUE) {
                continue;
            }

            reducers.add(link);
            LocalGasNode outlet = transfer.permitsPassageFrom(from) ? to : from;
            for (ScheduledEdge extra : outlet.edges) {
                if (!(extra instanceof GasBoundaryEdge boundary) || !boundary.isPassiveRelief()) {
                    continue;
                }

                positions.put(extra, end + 1);
            }
        }
    }

    static @Nullable PassiveSeries create(List<Link> line) {
        LocalGasNode left = line.getFirst().from();
        LocalGasNode right = line.getLast().to();
        if (left == null && right == null || left != null && !left.ordinaryTank || right != null && !right.ordinaryTank) {
            return null;
        }

        for (Link link : line) {
            if (!link.edge().isSchedulable()) {
                return null;
            }
        }

        return new PassiveSeries(line);
    }

    private static boolean exclusive(Link link) {
        EdgeMembership membership = link.edge().membership;
        return membership != null && membership.isSoleConnection();
    }

    boolean hasReducers() {
        return !reducers.isEmpty();
    }

    @Nullable Link source() {
        LocalGasNode left = first.from();
        LocalGasNode right = last.to();
        if (left != null && !exclusive(first) || right != null && !exclusive(last)) {
            return null;
        }

        Link source;
        double pressure;
        if (left == null || right == null) {
            source = left == null ? first : last;
            GasBoundaryEdge mouth = (GasBoundaryEdge) source.edge();
            AtmosphereState sample = mouth.sampleIntake();
            if (sample == null) {
                return null;
            }

            pressure = mouth.pipeSupplyPressure(sample);
            LocalGasNode tank = left == null ? Objects.requireNonNull(right) : left;
            if (tank.pressure() > pressure) {
                return null;
            }
        }
        else {
            double leftPressure = left.pressure();
            double rightPressure = right.pressure();
            if (leftPressure == rightPressure) {
                return null;
            }

            source = leftPressure > rightPressure ? first : last;
            pressure = Math.max(leftPressure, rightPressure);
        }

        if (source == first && !forward || source == last && !backward) {
            return null;
        }

        for (int count = reducers.size(), i = 0; i < count; i++) {
            Link link = reducers.get(i);
            long limit = ((GasTransferEdge) link.edge()).passageCeilingPa();
            if (pressure >= limit || Objects.requireNonNull(link.from()).pressure() >= limit || Objects.requireNonNull(link.to()).pressure() >= limit) {
                return null;
            }
        }

        return source;
    }

    int priority(ScheduledEdge edge, Link source) {
        int position = positions.getInt(edge);
        if (position < 0 || position > end) {
            return position;
        }

        int downstream = source == first ? position : end - position;
        if (downstream == end) {
            return end;
        }

        if (source.edge() instanceof GasBoundaryEdge) {
            return end - 1 - downstream;
        }

        if (downstream == 0) {
            return 0;
        }

        return end - downstream;
    }

    @Nullable GasTransferEdge relayReceiver(Link source) {
        if (!relay || !(source.edge() instanceof GasBoundaryEdge)) {
            return null;
        }

        Link outlet = source == first ? last : first;
        return (GasTransferEdge) outlet.edge();
    }
}
