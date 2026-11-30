package net.ty.createcraftedbeginning.gas.network.segment.routing;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class GasDeviceRoutes {
    private static final int DISCOVERY_STEPS = 32;
    private final ServerLevel level;
    private final EndpointAssembly connections;
    private final Map<BlockPos, Route> members = new HashMap<>();
    private final Map<BlockPos, Set<Route>> watched = new HashMap<>();
    private final Map<Long, Set<Route>> chunks = new HashMap<>();
    private final LinkedHashSet<BlockPos> seeds = new LinkedHashSet<>();
    private final ArrayDeque<Route> retiring = new ArrayDeque<>();
    private @Nullable Route searching;

    public GasDeviceRoutes(ServerLevel level, EndpointAssembly connections) {
        this.level = level;
        this.connections = connections;
    }

    private static <K> void removeWatch(Map<K, Set<Route>> mapping, K key, Route route) {
        Set<Route> routes = mapping.get(key);
        routes.remove(route);
        if (!routes.isEmpty()) {
            return;
        }

        mapping.remove(key);
    }

    public void loaded(BlockPos pos, BlockState state) {
        if (!GasRouteDevice.isInlineDevice(state.getBlock())) {
            return;
        }

        seeds.add(pos.immutable());
    }

    public void changed(BlockPos pos) {
        Set<Route> routes = watched.get(pos);
        if (routes == null) {
            return;
        }

        Route member = members.get(pos);
        if (member != null) {
            Direction axis = member.axis;
            seeds.add(pos.relative(axis));
            seeds.add(pos.relative(axis.getOpposite()));
        }

        for (Route route : routes) {
            retire(route);
        }
    }

    public void chunkChanged(long chunk) {
        Set<Route> routes = chunks.get(chunk);
        if (routes == null) {
            return;
        }

        for (Route route : routes) {
            retire(route);
        }
    }

    public void controlChanged(BlockPos pos) {
        notifyControlChanged(pos, null);
    }

    public boolean valveChanged(BlockPos pos, boolean open) {
        return notifyControlChanged(pos, open);
    }

    public void storageChanged(BlockPos pos, Object identity) {
        Set<Route> routes = watched.get(pos);
        if (routes == null) {
            return;
        }

        for (Route route : routes) {
            RouteBinding bound = route.bound;
            if (!route.live || bound == null || bound.handleStorageChange(identity)) {
                continue;
            }

            retire(route);
        }
    }

    public void tick(long now) {
        for (int step = 0; step < DISCOVERY_STEPS; step++) {
            if (!retiring.isEmpty()) {
                cleanRetiredRouteStep(retiring.getFirst());
                continue;
            }

            Route search = searching;
            if (search != null) {
                discover(search);
                continue;
            }

            if (seeds.isEmpty()) {
                break;
            }

            start(seeds.removeFirst());
        }

        connections.sampleBoundaries(now);
    }

    private void start(BlockPos pos) {
        if (members.containsKey(pos)) {
            return;
        }

        GasRouteDevice device = GasRouteDevice.findAt(level, pos);
        if (device == null) {
            return;
        }

        Route route = new Route(device.positiveFace());
        searching = route;
        route.devices.add(device);
        members.put(pos, route);
        watch(route, pos);
    }

    private void discover(Route route) {
        RouteEnd firstEnd = route.firstEnd;
        Direction side = firstEnd == null ? route.axis.getOpposite() : route.axis;
        GasRouteDevice head = firstEnd == null ? route.devices.getFirst() : route.devices.getLast();
        BlockPos next = head.pos().relative(side);
        watch(route, next);
        GasRouteDevice device = GasRouteDevice.findAt(level, next);
        if (device != null && device.positiveFace() == route.axis) {
            Route neighbor = members.get(next);
            if (neighbor != null) {
                retire(neighbor);
                retire(route);
                return;
            }

            members.put(next, route);
            if (firstEnd == null) {
                route.devices.addFirst(device);
            }
            else {
                route.devices.addLast(device);
            }

            return;
        }

        RouteEnd end = new RouteEnd(head, side, next);
        Set<BlockPos> dependencies = new LinkedHashSet<>();
        connections.collectStorageDependencies(next, dependencies);
        for (BlockPos dependency : dependencies) {
            watch(route, dependency);
        }

        if (firstEnd == null) {
            route.firstEnd = end;
            return;
        }

        try {
            RouteBinding bound = connections.bind(route.axis, List.copyOf(route.devices), firstEnd, end, () -> route.live);
            route.bound = bound;
            if (!route.live) {
                bound.retireScheduling();
                return;
            }
        }
        catch (RuntimeException | Error failure) {
            retire(route);
            throw failure;
        }

        searching = null;
    }

    private void watch(Route route, BlockPos pos) {
        if (route.positions.add(pos)) {
            watched.computeIfAbsent(pos, ignored -> new LinkedHashSet<>()).add(route);
        }

        long chunk = ChunkPos.asLong(pos);
        if (!route.chunks.add(chunk)) {
            return;
        }

        chunks.computeIfAbsent(chunk, ignored -> new LinkedHashSet<>()).add(route);
    }

    private boolean notifyControlChanged(BlockPos pos, @Nullable Boolean valveOpen) {
        Route route = members.get(pos);
        if (route == null || !route.live) {
            return false;
        }

        RouteBinding bound = route.bound;
        if (bound == null) {
            return true;
        }

        if (valveOpen == null) {
            bound.controlChanged();
            return true;
        }

        bound.valveChanged(pos, valveOpen);
        return true;
    }

    private void retire(Route route) {
        if (!route.live) {
            return;
        }

        route.live = false;
        if (searching == route) {
            searching = null;
        }

        seeds.add(route.devices.getFirst().pos());
        seeds.add(route.devices.getLast().pos());
        retiring.addLast(route);
        RouteBinding bound = route.bound;
        if (bound == null) {
            return;
        }

        bound.retireScheduling();
    }

    private void cleanRetiredRouteStep(Route route) {
        RouteBinding bound = route.bound;
        if (bound != null && bound.disconnectNext()) {
            return;
        }

        if (!route.positions.isEmpty()) {
            Iterator<BlockPos> iterator = route.positions.iterator();
            BlockPos pos = iterator.next();
            iterator.remove();
            members.remove(pos, route);
            removeWatch(watched, pos, route);
            return;
        }

        if (!route.chunks.isEmpty()) {
            Iterator<Long> iterator = route.chunks.iterator();
            long chunk = iterator.next();
            iterator.remove();
            removeWatch(chunks, chunk, route);
            return;
        }

        retiring.removeFirst();
    }

    public interface EndpointAssembly {
        void collectStorageDependencies(BlockPos pos, Set<BlockPos> dependencies);

        RouteBinding bind(Direction axis, List<GasRouteDevice> devices, RouteEnd first, RouteEnd last, BooleanSupplier routeLive);

        void sampleBoundaries(long now);
    }

    public interface RouteBinding {
        void controlChanged();

        void valveChanged(BlockPos pos, boolean open);

        void retireScheduling();

        boolean handleStorageChange(Object identity);

        boolean disconnectNext();
    }

    public record RouteEnd(GasRouteDevice device, Direction side, BlockPos pos) {
    }

    private static final class Route {
        private final Direction axis;
        private final ArrayDeque<GasRouteDevice> devices = new ArrayDeque<>();
        private final Set<BlockPos> positions = new LinkedHashSet<>();
        private final Set<Long> chunks = new LinkedHashSet<>();
        private @Nullable RouteEnd firstEnd;
        private @Nullable RouteBinding bound;
        private boolean live = true;

        private Route(Direction axis) {
            this.axis = axis;
        }
    }
}
