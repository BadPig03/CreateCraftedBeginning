package net.ty.createcraftedbeginning.compat.sable;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import dev.ryanhcode.sable.physics.impl.rapier.Rapier3D;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystMirrorRapierAccess {
    private static final int MAX_COLLIDER_HANDLE_EXCLUSIVE = 65535;
    private static final Map<BlockState, ArrayDeque<Integer>> AVAILABLE = new HashMap<>();

    private AmethystMirrorRapierAccess() {
    }

    public static void refreshBody(PhysicsPipeline pipeline, ServerSubLevel body) {
        try {
            pipeline.onStatsChanged(body);
            pipeline.wakeUp(body);
        }
        catch (RuntimeException exception) {
            throw new IllegalStateException("Failed to refresh physical mirror bounds.", exception);
        }
    }

    @SuppressWarnings("UnstableApiUsage")
    static synchronized int acquire(BlockState material, List<AABB> boxes) {
        try {
            ArrayDeque<Integer> available = AVAILABLE.computeIfAbsent(material, ignored -> new ArrayDeque<>());
            Integer reused = available.pollFirst();
            int handle;
            if (reused == null) {
                double friction = PhysicsBlockPropertyHelper.getFriction(material);
                double volume = PhysicsBlockPropertyHelper.getVolume(material);
                double restitution = PhysicsBlockPropertyHelper.getRestitution(material);
                handle = Rapier3D.createVoxelColliderEntry(friction, volume, restitution, false, BlockWithSubLevelCollisionCallback.sable$getCallback(material)).handle();
                if (handle < 0 || handle >= MAX_COLLIDER_HANDLE_EXCLUSIVE) {
                    throw new IllegalStateException("Mirror collider handle must be in [0, " + MAX_COLLIDER_HANDLE_EXCLUSIVE + "); got " + handle + '.');
                }
            }
            else {
                handle = reused;
                Rapier3D.clearVoxelColliderBoxes(handle);
            }
            for (AABB box : boxes) {
                Rapier3D.addVoxelColliderBox(handle, new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
            }
            return handle;
        }
        catch (RuntimeException exception) {
            throw new IllegalStateException("Failed to upload a mirror collider to Rapier.", exception);
        }
    }

    static synchronized void release(BlockState material, int handle) {
        AVAILABLE.computeIfAbsent(material, ignored -> new ArrayDeque<>()).addLast(handle);
    }
}
