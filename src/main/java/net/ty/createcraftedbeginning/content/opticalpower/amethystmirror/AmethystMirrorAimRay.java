package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.amethystsoundsuppressor.AmethystSoundSuppressorBlock;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberBlock;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystMirrorAimRay extends EntityCollisionContext {
    private static final VoxelShape CHAMBER = chamberShape();

    AmethystMirrorAimRay(Player player) {
        super(player.isDescending(), player.getY(), player.getMainHandItem(), player::canStandOnFluid, player);
    }

    private static VoxelShape chamberShape() {
        VoxelShape result = Shapes.empty();
        for (AABB box : PhotothermalChamberPort.getLaserShape().toAabbs()) {
            result = Shapes.or(result, Shapes.box(Math.floor(box.minX * 16) / 16, Math.floor(box.minY * 16) / 16, Math.floor(box.minZ * 16) / 16, Math.ceil(box.maxX * 16) / 16, Math.ceil(box.maxY * 16) / 16, Math.ceil(box.maxZ * 16) / 16));
        }
        return result;
    }

    public BlockHitResult pick(Level level, ClipContext ray, BlockHitResult initial) {
        Vec3 start = ray.getFrom();
        Vec3 end = ray.getTo();
        LongOpenHashSet visited = new LongOpenHashSet();
        BlockHitResult[] nearest = {initial};
        BlockGetter.traverseBlocks(start, initial.getLocation(), level, (world, cell) -> {
            for (BlockPos pos : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 1, 1))) {
                if (!visited.add(pos.asLong()) || !world.isLoaded(pos)) {
                    continue;
                }

                BlockState state = world.getBlockState(pos);
                if (!(state.getBlock() instanceof PhotothermalChamberBlock) && !(state.getBlock() instanceof AmethystMirrorBlock) && !(state.getBlock() instanceof AmethystSoundSuppressorBlock)) {
                    continue;
                }

                BlockHitResult hit = getBlockShape(state, world, pos).clip(start, end, pos);
                if (hit == null || start.distanceToSqr(hit.getLocation()) >= start.distanceToSqr(nearest[0].getLocation())) {
                    continue;
                }

                nearest[0] = hit.withPosition(pos.immutable());
            }
            return null;
        }, world -> null);
        return nearest[0];
    }

    VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getBlock() instanceof PhotothermalChamberBlock) {
            return CHAMBER;
        }

        return state.getShape(level, pos, this);
    }
}
