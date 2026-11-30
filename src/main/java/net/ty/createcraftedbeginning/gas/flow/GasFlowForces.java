package net.ty.createcraftedbeginning.gas.flow;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseArea;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandlers;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.config.CCBGas.EntityPush;
import net.ty.createcraftedbeginning.foundation.BoundedMath;
import net.ty.createcraftedbeginning.gas.visual.OpenPipeOutlinePacket;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasFlowForces {
    private static final Map<ServerLevel, Pending> PENDING = new HashMap<>();
    private static final Map<Level, Set<ItemEntity>> POSITION_SYNC = new HashMap<>();

    private GasFlowForces() {
    }

    public static void release(GasReleaseContext context, boolean continuous) {
        if (!(context.level() instanceof ServerLevel level) || !CCBConfig.server().gas.entityPush.enableEntityPush.get()) {
            return;
        }

        Pending pending = PENDING.computeIfAbsent(level, ignored -> new Pending());
        Outlet outlet = new Outlet(context.sourcePos(), context.direction(), continuous);
        pending.releases.computeIfAbsent(outlet, ignored -> new GasReleaseFlow(context, continuous)).add(context);
    }

    public static void intake(ServerLevel level, BlockPos pos, Direction direction, long amount) {
        if (amount <= 0 || !CCBConfig.server().gas.intakeSuction.enableIntakeSuction.get()) {
            return;
        }

        Pending pending = PENDING.computeIfAbsent(level, ignored -> new Pending());
        Inlet inlet = new Inlet(pos.immutable(), direction);
        pending.intakes.computeIfAbsent(inlet, ignored -> new GasIntakeFlow(level, pos, direction)).add(amount);
    }

    public static boolean shouldSyncItemPosition(Entity entity) {
        if (!(entity instanceof ItemEntity item)) {
            return false;
        }

        Set<ItemEntity> items = POSITION_SYNC.get(item.level());
        return items != null && items.contains(item);
    }

    public static void outline(GasReleaseContext context, boolean continuous) {
        if (!(context.level() instanceof ServerLevel level)) {
            return;
        }

        Pending pending = PENDING.computeIfAbsent(level, ignored -> new Pending());
        Outlet outlet = new Outlet(context.sourcePos(), context.direction(), false);
        GasReleaseArea area = context.releaseArea();
        GasStack gas = context.gas();
        int color = gas.getHint();
        long amount = gas.getAmount();
        Outline previous = pending.outlines.get(outlet);
        if (previous != null) {
            amount = BoundedMath.saturatedAdd(previous.amount(), amount);
            continuous &= previous.continuous();
            GasReleaseArea previousArea = previous.area();
            if (previousArea.sideLength() > area.sideLength()) {
                area = previousArea;
                color = previous.color();
            }
        }

        pending.outlines.put(outlet, new Outline(area, color, amount, continuous));
    }

    public static void reliefOutline(GasReleaseContext context) {
        if (!(context.level() instanceof ServerLevel level)) {
            return;
        }

        Pending pending = PENDING.computeIfAbsent(level, ignored -> new Pending());
        long pressurePa = GasPressureLimits.clampToHardLimit(context.sourcePressurePa().orElse(GasPressure.REFERENCE_PRESSURE_PA));
        GasStack gas = context.gas();
        pending.reliefOutlines.merge(context.sourcePos(), new ReliefOutline(pressurePa, gas.getHint(), gas.getAmount()), ReliefOutline::merge);
    }

    static void synchronizePosition(ItemEntity item) {
        POSITION_SYNC.computeIfAbsent(item.level(), ignored -> new HashSet<>()).add(item);
    }

    static void tick(ServerLevel level) {
        POSITION_SYNC.remove(level);
        Pending pending = PENDING.remove(level);
        if (pending == null) {
            return;
        }

        Map<Entity, GasFlowTarget> targets = new LinkedHashMap<>();
        EntityPush push = CCBConfig.server().gas.entityPush;
        double multiplier = push.strengthMultiplier.getF();
        if (push.enableEntityPush.get() && multiplier > 0) {
            for (GasReleaseFlow source : pending.releases.values()) {
                source.collect(level, multiplier, targets);
            }
        }

        if (CCBConfig.server().gas.intakeSuction.enableIntakeSuction.get()) {
            for (GasIntakeFlow flow : pending.intakes.values()) {
                flow.collect(level, targets);
            }
        }

        for (Entry<Entity, GasFlowTarget> entry : targets.entrySet()) {
            entry.getValue().apply(entry.getKey());
        }

        for (Entry<Outlet, Outline> entry : pending.outlines.entrySet()) {
            Outlet outlet = entry.getKey();
            Outline outline = entry.getValue();
            GasReleaseHandlers.showOutline(level, outlet.pos(), outlet.direction(), outline.area(), outline.color(), outline.amount(), outline.continuous());
        }
        for (Entry<BlockPos, ReliefOutline> entry : pending.reliefOutlines.entrySet()) {
            ReliefOutline relief = entry.getValue();
            OpenPipeOutlinePacket.send(level, entry.getKey(), null, Optional.of(relief.color), relief.pressurePa, relief.amount);
        }
    }

    static void removeLevel(ServerLevel level) {
        PENDING.remove(level);
        POSITION_SYNC.remove(level);
    }

    static void clear() {
        PENDING.clear();
        POSITION_SYNC.clear();
    }

    private record Outlet(BlockPos pos, Optional<Direction> direction, boolean continuous) {}

    private record Inlet(BlockPos pos, Direction direction) {}

    private record Outline(GasReleaseArea area, int color, long amount, boolean continuous) {}

    private record ReliefOutline(long pressurePa, int color, long amount) {
        private ReliefOutline merge(ReliefOutline next) {
            ReliefOutline largest = pressurePa > next.pressurePa ? this : next;
            return new ReliefOutline(largest.pressurePa, largest.color, BoundedMath.saturatedAdd(amount, next.amount));
        }
    }

    private static final class Pending {
        private final Map<Outlet, GasReleaseFlow> releases = new LinkedHashMap<>();
        private final Map<Inlet, GasIntakeFlow> intakes = new LinkedHashMap<>();
        private final Map<Outlet, Outline> outlines = new LinkedHashMap<>();
        private final Map<BlockPos, ReliefOutline> reliefOutlines = new LinkedHashMap<>();
    }
}
