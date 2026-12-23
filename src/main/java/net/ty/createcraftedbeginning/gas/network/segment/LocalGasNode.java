package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.network.segment.GatedPipeLine.OutletWatch;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PipeFairnessFrontier.Region;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
class LocalGasNode {
    final List<ScheduledEdge> edges = new ArrayList<>();
    final GasPressureCompartment inventory;
    final GasPressureTransferEndpoint endpoint;
    final int maxPorts;
    boolean ordinaryTank;
    boolean elbow;
    long pathSearchRevision = Long.MIN_VALUE;
    @Nullable PassivePipePath passivePath;
    boolean singleFlowmeter;
    boolean upperHalf;
    @Nullable GasTransferEdge negativePassage;
    @Nullable GasTransferEdge positivePassage;
    @Nullable Region fairnessRegion;
    @Nullable PipePageRuntime owner;
    @Nullable StraightPipeSpans spans;
    @Nullable BlockPos start;
    @Nullable BlockPos storagePosition;
    private @Nullable OutletWatch negativeWatch;
    private @Nullable OutletWatch positiveWatch;

    LocalGasNode(GasPressureCompartment inventory, GasPressureCompartment access, int maxPorts) {
        this.inventory = inventory;
        this.maxPorts = maxPorts;
        endpoint = GasPressureTransferEndpoint.compartment(access);
    }

    static void wakeJointOutlets(LocalGasNode first, LocalGasNode last) {
        OutletWatch negative = first.negativeWatch;
        if (negative != null) {
            first.negativeWatch = null;
            negative.wake();
        }

        OutletWatch positive = last.positiveWatch;
        if (positive == null) {
            return;
        }

        last.positiveWatch = null;
        positive.wake();
    }

    void watchOutlet(boolean positive, OutletWatch watch) {
        OutletWatch previous = positive ? positiveWatch : negativeWatch;
        if (previous != null) {
            previous.wake();
        }

        if (positive) {
            positiveWatch = watch;
            return;
        }

        negativeWatch = watch;
    }

    @Nullable Span span() {
        StraightPipeSpans current = spans;
        if (current == null) {
            return null;
        }

        return current.requireSpan(this);
    }

    final LocalGasNode representative() {
        Span current = span();
        if (current == null) {
            return this;
        }

        return current.first();
    }

    GasTank pageTank() {
        return (GasTank) inventory;
    }

    int cells() {
        return Math.ceilDiv(halfCells(), 2);
    }

    int firstHalf() {
        if (upperHalf) {
            return 1;
        }

        return 0;
    }

    int halfCells() {
        return Math.toIntExact(pageTank().getVolume() / LocalGasExchange.HALF_PIPE_LITERS);
    }

    GasPressureCompartment contents() {
        Span current = span();
        if (current == null) {
            return inventory;
        }

        return current.tank();
    }

    @Nullable SmartPipeGate smartGate() {
        PipePageRuntime page = owner;
        if (page == null) {
            return null;
        }

        return page.smartGate();
    }

    boolean accepts(GasStack gas) {
        SmartPipeGate filter = smartGate();
        return filter == null || filter.test(gas);
    }

    GasPressureTransferEndpoint access() {
        Span current = span();
        GasPressureTransferEndpoint inventoryPort = current == null ? endpoint : current.endpoint();
        SmartPipeGate filter = smartGate();
        if (filter == null) {
            return inventoryPort;
        }

        return filter.port(this, inventoryPort);
    }

    GasPressureTransferEndpoint inletAt(@Nullable PipeEnd end) {
        GasPressureTransferEndpoint port = access();
        PipePageRuntime page = owner;
        if (page == null || page.smartGate() != null || end == null && !page.storage.junction()) {
            return port;
        }

        BlockPos cell = end == null ? page.storage.origin : end.cell();
        return page.inletAt(cell, port);
    }

    @Nullable BlockPos position() {
        PipePageRuntime page = owner;
        if (page == null) {
            return storagePosition;
        }

        BlockPos origin = start;
        if (origin == null) {
            return page.storage.origin;
        }

        return origin;
    }

    double pressure() {
        GasPressureCompartment contents = contents();
        if (contents.getPressureModel() == PressureModel.FIXED) {
            return contents.getPressurePa();
        }

        return GasPressure.pressureExact(contents.getStoredAmount(), contents.getVolume());
    }

    void recordFlow(@Nullable PipeEnd end, long now, boolean incoming, GasStack gas, long confirmedGu) {
        if (end == null || gas.isEmpty()) {
            return;
        }

        PipePageRuntime page = owner;
        BlockPos origin = start;
        if (page == null || origin == null) {
            return;
        }

        StraightPipeInflow observation = page.activeInflow();
        if (observation == null) {
            return;
        }

        observation.record(this, end, origin, page.storage.direction, now, incoming, gas, confirmedGu);
    }
}
