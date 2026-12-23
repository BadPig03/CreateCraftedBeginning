package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge.ExchangeAttempt;
import net.ty.createcraftedbeginning.gas.network.segment.PipeTransferPath.Link;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService.TransferCustody;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;

import static net.ty.createcraftedbeginning.gas.network.segment.BoundRoute.runBoth;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ReducingExchange {
    private ReducingExchange() {
    }

    static boolean current(End inlet, End outlet, List<Link> links, GasStack gas) {
        if (!inlet.current() || !outlet.current()) {
            return false;
        }

        for (int count = links.size(), i = 0; i < count; i++) {
            if (!links.get(i).valid(gas)) {
                return false;
            }
        }

        return true;
    }

    static boolean run(List<Link> links, long now, @Nullable BendFlow flow, Step step, double pressure) {
        Set<PipePageRuntime> pages = new LinkedHashSet<>();
        for (int count = links.size(), i = 0; i < count; i++) {
            Link link = links.get(i);
            ScheduledEdge edge = link.edge();
            if (edge.reducingTick == now || edge.deliveryTick == now) {
                return false;
            }

            link.protect(pages);
        }

        ExchangeAttempt attempt = links.getFirst().edge().new ExchangeAttempt();
        Throwable failure = null;
        try {
            attempt.holdRoute(pages);
            claim(links, now);
            step.advance(pressure);
            return true;
        }
        catch (RuntimeException | Error problem) {
            if (flow != null) {
                flow.reset();
            }

            failure = problem;
            throw problem;
        }
        finally {
            attempt.finish(failure);
        }
    }

    static void claim(List<Link> links, long now) {
        for (int count = links.size(), i = 0; i < count; i++) {
            links.get(i).edge().reducingTick = now;
        }
    }

    @FunctionalInterface
    interface Step {
        void advance(double pressure);
    }

    record End(Link link, GasPressureTransferEndpoint port, @Nullable PipeTerminal terminal, boolean intake) {
        static @Nullable End find(LocalGasNode node, long now, @Nullable GasStack gas) {
            boolean intake = gas == null;
            End result = null;
            for (ScheduledEdge edge : node.edges) {
                if (edge instanceof GasTransferEdge transfer) {
                    LocalGasNode peer = transfer.other(node);
                    if (peer == null || peer.owner != null) {
                        continue;
                    }

                    if (result != null || !transfer.directStorage()) {
                        return null;
                    }

                    Link link = new Link(edge, intake ? peer : node, intake ? node : peer, edge.version());
                    result = new End(link, peer.access(), null, intake);
                    continue;
                }

                if (!(edge instanceof GasBoundaryEdge boundary) || !boundary.holdsPort(node)) {
                    continue;
                }

                if (result != null || !boundary.isOpenPipeMouth()) {
                    return null;
                }

                PipeTerminal terminal = boundary.terminal(now, gas);
                if (terminal == null) {
                    return null;
                }

                Link link = new Link(edge, intake ? null : node, intake ? node : null, edge.version());
                result = new End(link, terminal.port(), terminal, intake);
            }

            return result;
        }

        boolean allowsIntake(long now) {
            if (!(link.edge() instanceof GasBoundaryEdge boundary)) {
                return true;
            }

            AtmosphereState sample = boundary.sampleIntake();
            return sample != null && boundary.workQueue().allowsAtmosphericIntake(boundary, sample, now);
        }

        boolean current() {
            if (terminal != null) {
                return terminal.current().getAsBoolean();
            }

            LocalGasNode storage = intake ? link.from() : link.to();
            return Objects.requireNonNull(storage).access() == port;
        }

        long transfer(List<Link> links, ReducingPipeStock stock, GasStack gas, long now, GasPressureTransferEndpoint buffer, long amount, long pressure, BooleanSupplier connected) {
            GasPressureTransferEndpoint source = intake ? port : buffer;
            GasPressureTransferEndpoint target = intake ? buffer : port;
            return GasPressureTransferService.transferPathAtomically(source, target, gas, amount, pressure, null, 0,
                (drained, staged) -> connected.getAsBoolean() && (!intake || drained == 0 || drained == amount || stock.forward(drained)),
                custody -> custody.settleAndRetain(filled -> publish(links, stock, now, gas, filled, pressure), this::retain),
                (sent, filled) -> publish(links, stock, now, gas, filled, pressure));
        }

        private void publish(List<Link> links, ReducingPipeStock stock, long now, GasStack gas, long amount, long pressure) {
            long change = intake ? amount : -amount;
            runBoth(() -> stock.publish(links, now, gas, change), () -> record(now, gas, amount, pressure));
        }

        private void record(long now, GasStack gas, long amount, long pressure) {
            if (terminal != null) {
                GasBoundaryEdge boundary = (GasBoundaryEdge) link.edge();
                runBoth(() -> terminal.receipt().record(gas, amount, pressure), () -> boundary.confirmRoute(now, intake, gas, amount, true));
                return;
            }

            ((GasTransferEdge) link.edge()).recordDelivery(now, Objects.requireNonNull(link.to()), gas, amount);
        }

        private void retain(TransferCustody custody) {
            LocalGasNode pipe = Objects.requireNonNull(intake ? link.to() : link.from());
            LocalGasNode storage = intake ? link.from() : link.to();
            BlockPos remote = terminal == null ? Objects.requireNonNull(storage).position() : terminal.position();
            BlockPos position = Objects.requireNonNull(remote);
            BlockPos local = Objects.requireNonNull(pipe.position());
            Objects.requireNonNull(pipe.owner).retainTransfer(intake ? position : local, intake ? local : position, custody);
        }
    }
}
