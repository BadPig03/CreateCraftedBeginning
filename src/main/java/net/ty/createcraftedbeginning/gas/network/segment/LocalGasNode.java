package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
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
    boolean singleFlowmeter;
    boolean upperHalf;
    @Nullable GasTransferEdge negativePassage;
    @Nullable GasTransferEdge positivePassage;
    @Nullable Region fairnessRegion;
    @Nullable PipePageRuntime owner;
    @Nullable StraightPipeSpans spans;
    @Nullable BlockPos start;
    @Nullable BlockPos storagePosition;

    LocalGasNode(GasPressureCompartment inventory, GasPressureCompartment access, int maxPorts) {
        this.inventory = inventory;
        this.maxPorts = maxPorts;
        endpoint = GasPressureTransferEndpoint.compartment(access);
    }

    @Nullable Span span() {
        StraightPipeSpans current = spans;
        if (current == null) {
            return null;
        }

        return current.requireSpan(this);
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
        return owner == null ? null : owner.smartGate();
    }

    boolean accepts(GasStack gas) {
        SmartPipeGate filter = smartGate();
        return filter == null || filter.test(gas);
    }

    GasPressureTransferEndpoint access() {
        Span current = span();
        GasPressureTransferEndpoint inventoryPort = current == null ? endpoint : current.endpoint();
        SmartPipeGate filter = smartGate();
        return filter == null ? inventoryPort : filter.port(this, inventoryPort);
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
        if (owner == null) {
            return storagePosition;
        }

        if (start == null) {
            return owner.storage.origin;
        }

        return start;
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
