package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.LaserTransparency;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShipBeamClearance {
    private static final double CACHE_PADDING = 0.5;
    private static final double COLLISION_PADDING = 0.0625;

    private final List<AABB> obstacles = new ArrayList<>();
    private @Nullable AABB cachedRegion;

    boolean clear(ClientLevel level, AABB path, boolean refresh) {
        AABB region = cachedRegion;
        if (refresh || region == null || !region.minmax(path).equals(region)) {
            obstacles.clear();
            region = path.inflate(CACHE_PADDING);
            cachedRegion = region;
            BlockPos min = BlockPos.containing(region.minX, region.minY, region.minZ).offset(-1, -1, -1);
            BlockPos max = BlockPos.containing(region.maxX, region.maxY, region.maxZ).offset(1, 1, 1);
            for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
                if (!level.isLoaded(pos)) {
                    obstacles.add(new AABB(pos));
                    continue;
                }

                BlockState state = level.getBlockState(pos);
                if (LaserTransparency.passes(state)) {
                    continue;
                }

                AABB box;
                if (state.hasBlockEntity()) {
                    box = new AABB(pos).inflate(1);
                }
                else {
                    VoxelShape shape = state.getCollisionShape(level, pos);
                    if (shape.isEmpty()) {
                        continue;
                    }

                    box = shape.bounds().move(pos).inflate(COLLISION_PADDING);
                }

                if (!box.intersects(region)) {
                    continue;
                }

                obstacles.add(box);
            }
        }

        for (AABB obstacle : obstacles) {
            if (obstacle.intersects(path)) {
                return false;
            }
        }

        return true;
    }
}
