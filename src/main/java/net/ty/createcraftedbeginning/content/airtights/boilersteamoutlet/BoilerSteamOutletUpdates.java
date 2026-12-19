package net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class BoilerSteamOutletUpdates extends SavedData {
    private static final String DATA_NAME = "createcraftedbeginning_boiler_outlet_updates";
    private static final String COMPOUND_KEY_TANKS = "Tanks";
    private static final String COMPOUND_KEY_UNCOUNTED_FACES = "UncountedFaces";
    private static final Factory<BoilerSteamOutletUpdates> FACTORY = new Factory<>(BoilerSteamOutletUpdates::new, BoilerSteamOutletUpdates::load);
    private static final int ALL_FACES = (1 << Iterate.directions.length) - 1;
    private static final int RETRY_INTERVAL = 20;
    private static final int RETRIES_PER_INTERVAL = 32;

    private final LinkedHashMap<BlockPos, Integer> uncountedFacesByTank = new LinkedHashMap<>();
    private final Map<BlockPos, Integer> facesCountedThisTick = new HashMap<>();
    private long countTick = Long.MIN_VALUE;

    private BoilerSteamOutletUpdates() {
    }

    public static void confirmCountedOutlet(Level level, BlockPos tankPos, Direction face) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        BoilerSteamOutletUpdates pending = server.getDataStorage().get(FACTORY, DATA_NAME);
        if (pending == null) {
            return;
        }

        int faces = pending.uncountedFacesByTank.getOrDefault(tankPos, 0);
        int bit = 1 << face.get3DDataValue();
        int remaining = faces & ~bit;
        if (remaining == faces) {
            return;
        }

        pending.uncountedFacesByTank.put(tankPos, remaining);
        long tick = server.getGameTime();
        if (pending.countTick != tick) {
            pending.facesCountedThisTick.clear();
            pending.countTick = tick;
        }
        pending.facesCountedThisTick.merge(tankPos.immutable(), bit, (old, added) -> old | added);
        pending.setDirty();
    }

    static void request(ServerLevel level, BlockPos tankPos, @Nullable Direction activeFace) {
        if (tryRefresh(level, tankPos)) {
            BoilerSteamOutletUpdates pending = level.getDataStorage().get(FACTORY, DATA_NAME);
            if (pending != null && pending.uncountedFacesByTank.remove(tankPos) != null) {
                pending.setDirty();
            }
            return;
        }

        BoilerSteamOutletUpdates pending = level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        int faces = pending.uncountedFacesByTank.getOrDefault(tankPos, 0);
        if (activeFace != null) {
            faces |= 1 << activeFace.get3DDataValue();
        }

        Integer previous = pending.uncountedFacesByTank.put(tankPos.immutable(), faces);
        if (previous != null && previous == faces) {
            return;
        }

        pending.setDirty();
    }

    static boolean isProductionDeferred(ServerLevel level, BlockPos tankPos, Direction face) {
        BoilerSteamOutletUpdates pending = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (pending == null) {
            return false;
        }

        int faces = pending.uncountedFacesByTank.getOrDefault(tankPos, 0);
        if (pending.countTick == level.getGameTime()) {
            faces |= pending.facesCountedThisTick.getOrDefault(tankPos, 0);
        }
        return (faces & 1 << face.get3DDataValue()) != 0;
    }

    @SubscribeEvent
    private static void onLevelTick(Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % RETRY_INTERVAL != 0) {
            return;
        }

        BoilerSteamOutletUpdates pending = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (pending == null) {
            return;
        }

        int attempts = Math.min(RETRIES_PER_INTERVAL, pending.uncountedFacesByTank.size());
        for (int i = 0; i < attempts; i++) {
            Entry<BlockPos, Integer> first = pending.uncountedFacesByTank.firstEntry();
            BlockPos pos = first.getKey();
            if (!tryRefresh(level, pos)) {
                pending.uncountedFacesByTank.putLast(pos, first.getValue());
                continue;
            }

            pending.uncountedFacesByTank.remove(pos);
            pending.setDirty();
        }
    }

    private static boolean tryRefresh(ServerLevel level, BlockPos tankPos) {
        if (level.isOutsideBuildHeight(tankPos)) {
            return true;
        }

        if (!level.isLoaded(tankPos)) {
            return false;
        }

        if (!(level.getBlockState(tankPos).getBlock() instanceof FluidTankBlock)) {
            return true;
        }

        FluidTankBlockEntity controller = BoilerSteamOutletIntegration.findControllerTank(level, tankPos);
        if (controller == null || !BoilerSteamOutletIntegration.isScanAreaLoaded(level, controller)) {
            return false;
        }

        controller.updateBoilerState();
        return true;
    }

    private static BoilerSteamOutletUpdates load(CompoundTag tag, Provider ignoredProvider) {
        BoilerSteamOutletUpdates pending = new BoilerSteamOutletUpdates();
        long[] tanks = tag.getLongArray(COMPOUND_KEY_TANKS);
        int[] faces = tag.getIntArray(COMPOUND_KEY_UNCOUNTED_FACES);
        for (int i = 0; i < tanks.length; i++) {
            int mask = i < faces.length ? faces[i] : ALL_FACES;
            pending.uncountedFacesByTank.put(BlockPos.of(tanks[i]), mask);
        }
        return pending;
    }

    @Override
    public CompoundTag save(CompoundTag tag, Provider provider) {
        tag.putLongArray(COMPOUND_KEY_TANKS, uncountedFacesByTank.keySet().stream().mapToLong(BlockPos::asLong).toArray());
        tag.putIntArray(COMPOUND_KEY_UNCOUNTED_FACES, uncountedFacesByTank.values().stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }
}
