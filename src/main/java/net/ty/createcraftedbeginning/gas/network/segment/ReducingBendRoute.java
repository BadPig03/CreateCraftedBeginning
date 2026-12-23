package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.network.segment.ReducingExchange.End;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ReducingBendRoute {
    final List<Link> links;
    final List<Leg> legs = new ArrayList<>();
    final long ceiling;
    private final BendFlow flow;
    private long checked = Long.MIN_VALUE;

    private ReducingBendRoute(List<Link> links, long ceiling) {
        this.links = links;
        this.ceiling = ceiling;
        int start = 0;
        long volume = 0;
        for (int i = 0; i < links.size() - 1; i++) {
            LocalGasNode node = Objects.requireNonNull(links.get(i).to());
            volume += node.contents().getVolume();
            Link next = links.get(i + 1);
            if (!node.elbow && i + 2 < links.size() && !Objects.requireNonNull(next.to()).elbow) {
                continue;
            }

            Link exit = links.get(start + 1);
            boolean positive = Objects.requireNonNull(exit.from()).positivePassage == exit.edge();
            legs.add(new Leg(start, i + 1, volume, positive, node.elbow));
            start = i + 1;
            volume = 0;
        }

        flow = new BendFlow(legs, ceiling);
    }

    static @Nullable ReducingBendRoute create(List<Link> line, long ceiling, boolean forward) {
        if (ceiling <= 0) {
            return null;
        }

        if (!forward) {
            line = line.reversed();
            line.replaceAll(Link::reversed);
        }

        for (Link link : line) {
            if (link.edge() instanceof GasTransferEdge transfer && !transfer.permitsPassageFrom(Objects.requireNonNull(link.from()))) {
                return null;
            }
        }

        return new ReducingBendRoute(line, Math.min(ceiling, GasPressureLimits.SAFE_PRESSURE_PA));
    }

    boolean exchange(ScheduledEdge trigger, long now) {
        if (checked == now) {
            return trigger.reducingTick == now;
        }

        checked = now;
        End inlet = End.find(Objects.requireNonNull(links.getFirst().to()), now, null);
        if (inlet == null) {
            flow.reset();
            return false;
        }

        GasStack gas = inlet.port().getGasStack().copyWithAmount(1);
        if (gas.isEmpty()) {
            flow.reset();
            return false;
        }

        End outlet = End.find(Objects.requireNonNull(links.getLast().from()), now, gas);
        if (outlet == null || inlet.port().identifiesSameCompartment(outlet.port())) {
            flow.reset();
            return false;
        }

        links.set(0, inlet.link());
        links.set(links.size() - 1, outlet.link());
        ReducingBendExchange exchange = new ReducingBendExchange(this, flow, inlet, outlet, gas, now);
        if (!exchange.run()) {
            flow.reset();
            return false;
        }

        return true;
    }

    boolean current() {
        PassivePipePath path = PassivePipePath.cached(Objects.requireNonNull(links.getFirst().to()));
        return path != null && path.reducer == this;
    }

    record Leg(int start, int end, long volume, boolean positive, boolean elbow) {
    }
}
