package net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.map;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.map.ChunkStabilizerMapSnapshot.TEXTURE_HEIGHT;
import static net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.map.ChunkStabilizerMapSnapshot.TEXTURE_WIDTH;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public record ChunkStabilizerMapOverlay(List<BlockPos> markers, List<Long> chunks) {
    public static final ChunkStabilizerMapOverlay EMPTY = new ChunkStabilizerMapOverlay(List.of(), List.of());

    public ChunkStabilizerMapOverlay {
        markers = List.copyOf(markers);
        chunks = List.copyOf(chunks);
    }

    public static ChunkStabilizerMapOverlay within(BlockPos center, Set<BlockPos> markers, Set<Long> chunks) {
        BlockPos origin = ChunkStabilizerMapSnapshot.textureOrigin(center);
        int x = origin.getX();
        int z = origin.getZ();
        List<BlockPos> visible = markers.stream().filter(pos -> pos.getX() >= x && pos.getX() < x + TEXTURE_WIDTH && pos.getZ() >= z && pos.getZ() < z + TEXTURE_HEIGHT).sorted().toList();
        List<Long> loaded = chunks.stream().filter(chunk -> {
            int left = ChunkPos.getX(chunk) << 4;
            int top = ChunkPos.getZ(chunk) << 4;
            return left >= x && left < x + TEXTURE_WIDTH && top >= z && top < z + TEXTURE_HEIGHT;
        }).sorted().toList();
        return new ChunkStabilizerMapOverlay(visible, loaded);
    }

    public static ChunkStabilizerMapOverlay read(FriendlyByteBuf buffer) {
        int textureArea = TEXTURE_WIDTH * TEXTURE_HEIGHT;
        List<BlockPos> markers = buffer.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, textureArea), input -> input.readBlockPos());
        List<Long> chunks = buffer.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, textureArea / 256), FriendlyByteBuf::readLong);
        return new ChunkStabilizerMapOverlay(markers, chunks);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeCollection(markers, (output, pos) -> output.writeBlockPos(pos));
        buffer.writeCollection(chunks, FriendlyByteBuf::writeLong);
    }
}
