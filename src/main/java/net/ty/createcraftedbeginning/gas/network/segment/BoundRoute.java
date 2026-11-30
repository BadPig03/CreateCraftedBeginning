package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlock;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.ScheduledEdge;
import net.ty.createcraftedbeginning.gas.network.segment.PressureSinkConnection.SinkCapabilityWatch;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDeviceRoutes.RouteBinding;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasRouteDevice;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BoundRoute implements RouteBinding {
    private final PipeTopologyForest topology;
    private final Set<GasBoundaryEdge> boundaries;
    private final List<Link> links = new ArrayList<>();
    private final Map<Object, List<StorageBinding>> storageBindings = new IdentityHashMap<>();
    private final Set<BlockPos> closedValves = new HashSet<>();
    private final boolean canLinkInventories;
    private @Nullable SinkCapabilityWatch boundaryWatch;

    BoundRoute(boolean canLinkInventories, PipeTopologyForest topology, Set<GasBoundaryEdge> boundaries) {
        this.canLinkInventories = canLinkInventories;
        this.topology = topology;
        this.boundaries = boundaries;
    }

    static void runBoth(Runnable first, Runnable second) {
        try {
            first.run();
        }
        catch (RuntimeException | Error primary) {
            try {
                second.run();
            }
            catch (RuntimeException | Error failure) {
                if (primary != failure) {
                    primary.addSuppressed(failure);
                }
            }

            throw primary;
        }

        second.run();
    }

    @Override
    public void controlChanged() {
        boolean connected = canLinkInventories && closedValves.isEmpty();
        for (Link link : links) {
            ScheduledEdge edge = link.edge;
            if (edge instanceof GasBoundaryEdge) {
                edge.controlChanged(true);
                continue;
            }

            edge.schedulingConnectionChanged(connected);
        }
    }

    @Override
    public void valveChanged(BlockPos pos, boolean open) {
        if (open) {
            closedValves.remove(pos);
        }
        else {
            closedValves.add(pos.immutable());
        }

        controlChanged();
    }

    @Override
    public void retireScheduling() {
        for (Link link : links) {
            link.edge.schedulingConnectionChanged(false);
        }
    }

    @Override
    public boolean handleStorageChange(Object identity) {
        List<StorageBinding> bindings = storageBindings.get(identity);
        if (bindings == null) {
            return !storageBindings.isEmpty() || !links.isEmpty();
        }

        for (StorageBinding binding : bindings) {
            if (!binding.available.getAsBoolean()) {
                return false;
            }

            binding.exchange.inventoryChanged(binding.node);
        }

        return true;
    }

    @Override
    public boolean disconnectNext() {
        SinkCapabilityWatch watch = boundaryWatch;
        if (watch != null) {
            watch.retire();
            boundaryWatch = null;
        }

        if (links.isEmpty()) {
            return false;
        }

        Link link = links.removeLast();
        ScheduledEdge edge = link.edge;
        LocalGasExchange peer = link.peer;
        if (edge instanceof GasBoundaryEdge boundary) {
            runBoth(edge::disconnect, () -> boundaries.remove(boundary));
        }
        else if (edge instanceof GasTransferEdge inventory && peer != null) {
            runBoth(edge::disconnect, () -> topology.unregisterEdge(edge.owner().topologyNode(), peer.topologyNode(), inventory));
        }
        else {
            edge.disconnect();
        }

        return true;
    }

    void initializeControls(ServerLevel level, List<GasRouteDevice> devices) {
        for (GasRouteDevice device : devices) {
            BlockPos pos = device.pos();
            if (!GasNetworkChunks.isLoaded(level, pos)) {
                continue;
            }

            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof AirtightValveBlock) || state.getValue(AirtightValveBlock.OPEN)) {
                continue;
            }

            closedValves.add(pos.immutable());
        }

        controlChanged();
    }

    SinkCapabilityWatch watchBoundary(ServerLevel level, BlockPos pos, BooleanSupplier routeLive, @Nullable Consumer<BlockPos> rebind) {
        SinkCapabilityWatch watch = new SinkCapabilityWatch(level, pos, rebind == null ? null : changed -> {
            if (!routeLive.getAsBoolean()) {
                return;
            }

            rebind.accept(changed);
        });
        boundaryWatch = watch;
        return watch;
    }

    void trackStorage(LocalGasExchange exchange, LocalGasNode node, BooleanSupplier available) {
        storageBindings.computeIfAbsent(node.inventory.getCompartmentIdentity(), ignored -> new ArrayList<>()).add(new StorageBinding(node, available, exchange));
    }

    void track(ScheduledEdge edge, @Nullable LocalGasExchange peer) {
        Link link = new Link(edge);
        links.add(link);
        if (edge instanceof GasBoundaryEdge boundary) {
            boundaries.add(boundary);
            return;
        }

        if (!(edge instanceof GasTransferEdge inventory) || peer == null) {
            return;
        }

        topology.registerEdge(edge.owner().topologyNode(), peer.topologyNode(), inventory);
        link.peer = peer;
    }

    void rollback(Throwable primary) {
        do {
            try {
                disconnectNext();
            }
            catch (RuntimeException | Error failure) {
                if (failure != primary) {
                    primary.addSuppressed(failure);
                }
            }
        } while (!links.isEmpty());
    }

    private record StorageBinding(LocalGasNode node, BooleanSupplier available, LocalGasExchange exchange) {
    }

    private static final class Link {
        private final ScheduledEdge edge;
        private @Nullable LocalGasExchange peer;

        private Link(ScheduledEdge edge) {
            this.edge = edge;
        }
    }
}
