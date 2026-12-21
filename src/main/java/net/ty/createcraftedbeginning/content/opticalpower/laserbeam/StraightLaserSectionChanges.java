package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberBlock;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class StraightLaserSectionChanges {
    private final List<Watch> watches = new ArrayList<>();

    public static void opticsChanged(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return;
        }

        StraightLaserRuntime.bodyBlockChanged(level, pos);
        int x = pos.getX();
        int z = pos.getZ();
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (chunk == null) {
            return;
        }

        int y = pos.getY();
        LevelChunkSection section = chunk.getSection(level.getSectionIndex(y));
        ((StraightLaserSectionAccess) section).ccb$getLaserChanges().changed(SectionPos.sectionRelative(x), SectionPos.sectionRelative(y), SectionPos.sectionRelative(z));
    }

    public void changed(int x, int y, int z, BlockState previous, BlockState next) {
        // The chamber's heat output changes neither the housing nor its optical ports.
        if (previous.getBlock() instanceof PhotothermalChamberBlock && next.is(previous.getBlock()) && previous.getValue(PhotothermalChamberBlock.FACING) == next.getValue(PhotothermalChamberBlock.FACING)) {
            return;
        }
        changed(x, y, z);
    }

    public void changed(int x, int y, int z) {
        for (Watch watch : watches) {
            if (x < watch.minX || x > watch.maxX || y < watch.minY || y > watch.maxY || z < watch.minZ || z > watch.maxZ) {
                continue;
            }

            watch.invalidate();
        }
    }

    public void invalidateAll() {
        for (Watch watch : watches) {
            watch.index = -1;
            watch.invalidate();
        }
        watches.clear();
    }

    Watch watch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, LaserBeamTracker owner) {
        Watch watch = new Watch(minX, minY, minZ, maxX, maxY, maxZ, owner);
        watches.add(watch);
        return watch;
    }

    final class Watch {
        private final int minX;
        private final int minY;
        private final int minZ;
        private final int maxX;
        private final int maxY;
        private final int maxZ;
        private final LaserBeamTracker owner;
        private int index = watches.size();
        private boolean dirty;

        private Watch(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, LaserBeamTracker owner) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
            this.owner = owner;
        }

        boolean isDirty() {
            return dirty;
        }

        void remove() {
            if (index < 0) {
                return;
            }

            Watch last = watches.removeLast();
            if (last != this) {
                watches.set(index, last);
                last.index = index;
            }
            index = -1;
        }

        private void invalidate() {
            if (dirty) {
                return;
            }

            dirty = true;
            owner.enqueue();
        }
    }
}
