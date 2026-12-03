package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.ty.createcraftedbeginning.mixin.common.accessor.ClipContextAccessor;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystMirrorSectionIndex {
    private static final int MAX_QUERY_SECTIONS = 64;
    private final IntSet mirrors = new IntOpenHashSet();

    public AmethystMirrorSectionIndex(LevelChunkSection section) {
        if (!section.maybeHas(state -> state.getBlock() instanceof AmethystMirrorBlock)) {
            return;
        }

        for (int cell = 0; cell < 4096; cell++) {
            int x = cell & 15;
            int y = cell >> 8;
            int z = cell >> 4 & 15;
            changed(x, y, z, section.getBlockState(x, y, z));
        }
    }

    @SuppressWarnings("DataFlowIssue")
    public static boolean isPlayerOutline(ClipContext context) {
        if (context.getClass() != ClipContext.class) {
            return false;
        }

        ClipContextAccessor access = (ClipContextAccessor) context;
        return access.ccb$getBlockShapeMode() == Block.OUTLINE && access.ccb$getCollisionContext() instanceof EntityCollisionContext collision && collision.getEntity() instanceof Player player && (collision.getClass() == EntityCollisionContext.class || collision.getClass() == CollisionContext.of(player).getClass());
    }

    public static BlockHitResult pick(BlockGetter world, ClipContext context, BlockHitResult original) {
        if (!(world instanceof Level level) || !isPlayerOutline(context)) {
            return original;
        }

        Vec3 start = context.getFrom();
        Vec3 end = original.getLocation();
        int spans = Math.max(1, Mth.ceil(start.distanceTo(end) / 16));
        Vec3 from = start;
        BlockHitResult nearest = original;
        for (int i = 1; i <= spans; i++) {
            Vec3 to = start.lerp(end, i / (double) spans);
            int minX = Mth.floor(Math.min(from.x, to.x)) - 1;
            int minY = Math.max(level.getMinBuildHeight(), Mth.floor(Math.min(from.y, to.y)) - 1);
            int minZ = Mth.floor(Math.min(from.z, to.z)) - 1;
            int maxX = Mth.floor(Math.max(from.x, to.x)) + 1;
            int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(Math.max(from.y, to.y)) + 1);
            int maxZ = Mth.floor(Math.max(from.z, to.z)) + 1;
            for (int x = minX >> 4; x <= maxX >> 4; x++) {
                for (int z = minZ >> 4; z <= maxZ >> 4; z++) {
                    ChunkAccess chunk = level.getChunkSource().getChunkNow(x, z);
                    if (chunk == null) {
                        continue;
                    }

                    for (int y = minY >> 4; y <= maxY >> 4; y++) {
                        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                        AmethystMirrorSectionIndex index = ((AmethystMirrorSectionAccess) section).ccb$getMirrorIndex();
                        for (int cell : index.mirrors) {
                            int px = (x << 4) + (cell & 15);
                            int py = (y << 4) + (cell >> 8);
                            int pz = (z << 4) + (cell >> 4 & 15);
                            if (px < minX || px > maxX || py < minY || py > maxY || pz < minZ || pz > maxZ) {
                                continue;
                            }

                            BlockPos pos = new BlockPos(px, py, pz);
                            if (!(chunk.getBlockEntity(pos) instanceof AmethystMirrorBlockEntity mirror)) {
                                continue;
                            }

                            BlockHitResult hit = mirror.getMirrorOptics().getCollisionShape().clip(start, context.getTo(), pos);
                            if (hit == null) {
                                continue;
                            }

                            double distance = start.distanceToSqr(hit.getLocation());
                            double limit = start.distanceToSqr(nearest.getLocation());
                            if (distance > limit || distance == limit && nearest.getType() != Type.MISS) {
                                continue;
                            }

                            nearest = hit;
                        }
                    }
                }
            }
            if (nearest != original && start.distanceToSqr(nearest.getLocation()) <= start.distanceToSqr(to)) {
                break;
            }

            from = to;
        }
        return nearest;
    }

    public static boolean requiresExpansion(Level level, BlockPos min, BlockPos max) {
        int minX = min.getX() - 1;
        int minY = Math.max(min.getY(), level.getMinBuildHeight());
        int minZ = min.getZ() - 1;
        int maxX = max.getX() + 1;
        int maxY = Math.min(max.getY() + 1, level.getMaxBuildHeight() - 1);
        int maxZ = max.getZ() + 1;
        int startX = minX >> 4;
        int startY = minY >> 4;
        int startZ = minZ >> 4;
        int endX = maxX >> 4;
        int endY = maxY >> 4;
        int endZ = maxZ >> 4;
        if ((long) (endX - startX + 1) * (endY - startY + 1) * (endZ - startZ + 1) > MAX_QUERY_SECTIONS) {
            return true;
        }

        for (int x = startX; x <= endX; x++) {
            for (int z = startZ; z <= endZ; z++) {
                ChunkAccess chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) {
                    return true;
                }

                for (int y = startY; y <= endY; y++) {
                    LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    AmethystMirrorSectionIndex index = ((AmethystMirrorSectionAccess) section).ccb$getMirrorIndex();
                    if (!index.contains(minX - (x << 4), minY - (y << 4), minZ - (z << 4), maxX - (x << 4), maxY - (y << 4), maxZ - (z << 4))) {
                        continue;
                    }

                    return true;
                }
            }
        }
        return false;
    }

    public void changed(int x, int y, int z, BlockState state) {
        int cell = y << 8 | z << 4 | x;
        if (state.getBlock() instanceof AmethystMirrorBlock) {
            mirrors.add(cell);
            return;
        }

        mirrors.remove(cell);
    }

    boolean contains(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int cell : mirrors) {
            int x = cell & 15;
            int y = cell >> 8;
            int z = cell >> 4 & 15;
            if (x < minX || y < minY || z < minZ || x > maxX || y > maxY || z > maxZ) {
                continue;
            }

            return true;
        }
        return false;
    }
}
