package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Recovery;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.LinkedHashSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageBinding {
    final LocalGasExchange exchange;
    private final PipePageRuntime page;
    private final SegmentGasNetworkContext context;
    private final LinkedHashSet<Link> links = new LinkedHashSet<>();

    PipePageBinding(PipePageRuntime page, SegmentGasNetworkContext context) {
        this.page = page;
        this.context = context;
        exchange = new LocalGasExchange(context.workQueue, context.topologyGuard);
    }

    boolean prepare() {
        page.invalidate();
        if (page.storage.valve()) {
            return page.buildValve(exchange, context.spans);
        }

        return page.buildEdges(exchange);
    }

    LocalGasNode bindJunction(Run run, PipePageRuntime owner) {
        LocalGasNode node = exchange.bindJunction(run);
        node.owner = owner;
        return node;
    }

    GasTransferEdge connectContact(LocalGasNode first, LocalGasNode second, BooleanSupplier available, Recovery recovery) {
        return exchange.connectContact(first, second, available, recovery, registerLink(first, second));
    }

    void connectSeam(ServerLevel level, LocalGasNode lower, LocalGasNode upper, BlockPos lowCell, BlockPos highCell, BooleanSupplier available) {
        Direction axis = page.storage.direction;
        Recovery recovery = (source, target, custody) -> UnresolvedGasCustody.retainTransfer(level, source == lower ? lowCell : highCell, target == upper ? highCell : lowCell, custody);
        GasTransferEdge edge;
        if (lower.smartGate() != null || upper.smartGate() != null) {
            edge = connectContact(lower, upper, available, recovery);
            edge.bindPassage(lower, upper);
        }
        else {
            edge = exchange.connectSeam(lower, upper, available, context.spans, recovery, registerLink(lower, upper));
        }

        edge.observePipeEnds(new PipeEnd(lowCell, axis), new PipeEnd(highCell, axis.getOpposite()));
    }

    void detach() {
        CleanupFailures failures = new CleanupFailures(null);
        try {
            page.closeValve();
        }
        catch (RuntimeException | Error failure) {
            failures.record(failure);
        }

        while (!links.isEmpty()) {
            disconnect(links.getFirst(), failures);
        }

        try {
            page.invalidate();
        }
        catch (RuntimeException | Error invalidationFailure) {
            failures.record(invalidationFailure);
        }
        finally {
            exchange.clearBindings();
        }

        if (failures.primary instanceof RuntimeException exception) {
            throw exception;
        }

        if (failures.primary instanceof Error error) {
            throw error;
        }
    }

    private Consumer<GasTransferEdge> registerLink(LocalGasNode first, LocalGasNode second) {
        PipePageBinding firstBinding = context.bindings.get(first.owner);
        PipePageBinding secondBinding = context.bindings.get(second.owner);
        if (firstBinding == null || secondBinding == null || firstBinding == secondBinding || firstBinding != this && secondBinding != this) {
            throw new IllegalStateException("A pipe contact requires two registered pages including its owning binding.");
        }

        return edge -> {
            Link link = new Link(firstBinding, secondBinding, edge);
            try {
                firstBinding.links.add(link);
                secondBinding.links.add(link);
                context.topology.registerEdge(firstBinding.exchange.topologyNode(), secondBinding.exchange.topologyNode(), edge);
                edge.tryJoinSeam();
            }
            catch (RuntimeException | Error failure) {
                disconnect(link, new CleanupFailures(failure));
                throw failure;
            }
        };
    }

    private void disconnect(Link link, CleanupFailures failures) {
        PipePageBinding first = link.first;
        PipePageBinding second = link.second;
        GasTransferEdge edge = link.edge;
        first.links.remove(link);
        second.links.remove(link);
        try {
            context.topology.unregisterEdge(first.exchange.topologyNode(), second.exchange.topologyNode(), edge);
        }
        catch (RuntimeException | Error graphFailure) {
            failures.record(graphFailure);
        }

        try {
            edge.disconnect();
        }
        catch (RuntimeException | Error edgeFailure) {
            failures.record(edgeFailure);
        }
    }

    private record Link(PipePageBinding first, PipePageBinding second, GasTransferEdge edge) {
    }

    private static final class CleanupFailures {
        private @Nullable Throwable primary;

        private CleanupFailures(@Nullable Throwable primary) {
            this.primary = primary;
        }

        private void record(Throwable failure) {
            if (primary == null) {
                primary = failure;
                return;
            }

            if (primary == failure) {
                return;
            }

            primary.addSuppressed(failure);
        }
    }
}
