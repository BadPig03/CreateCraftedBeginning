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
        return Math.toIntExact(pageTank().getVolume() / LocalGasExchange.LITERS_PER_PIPE);
    }

    GasPressureCompartment contents() {
        Span current = span();
        if (current == null) {
            return inventory;
        }

        return current.tank();
    }

    GasPressureTransferEndpoint access() {
        Span current = span();
        if (current == null) {
            return endpoint;
        }

        return current.endpoint();
    }

    GasPressureTransferEndpoint inletAt(@Nullable PipeEnd end) {
        GasPressureTransferEndpoint port = access();
        PipePageRuntime page = owner;
        if (page == null || end == null && !page.storage.junction()) {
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
