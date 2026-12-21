package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class EndWarpGateBlockEntity extends BlockEntity {
    private static final String COMPOUND_KEY_SECTION_END = "SectionEnd";
    private static final String COMPOUND_KEY_HORIZONTAL = "Horizontal";
    private static final String COMPOUND_KEY_VERTICAL = "Vertical";
    private static final String COMPOUND_KEY_RADIUS = "Radius";

    private @Nullable EndWarpGateOpening opening;
    private @Nullable BlockPos sectionEnd;

    public EndWarpGateBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level == null || !level.isClientSide) {
            return;
        }

        EndWarpGateRenderer.track(this);
    }

    @Override
    public void setRemoved() {
        if (level != null && level.isClientSide) {
            EndWarpGateRenderer.untrack(this);
        }
        super.setRemoved();
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        EndWarpGateOpening wave = opening;
        BlockPos end = sectionEnd;
        if (wave == null || end == null || level == null || level.getGameTime() - wave.startTick() >= EndWarpGateOpening.DURATION_TICKS) {
            return null;
        }

        return ClientboundBlockEntityDataPacket.create(this, (blockEntity, registries) -> {
            CompoundTag tag = new CompoundTag();
            tag.putLong(COMPOUND_KEY_SECTION_END, end.asLong());
            tag.putDouble(COMPOUND_KEY_HORIZONTAL, wave.horizontal());
            tag.putDouble(COMPOUND_KEY_VERTICAL, wave.vertical());
            tag.putFloat(COMPOUND_KEY_RADIUS, wave.radius());
            return tag;
        });
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, Provider registries) {
        if (level == null || !level.isClientSide) {
            return;
        }

        CompoundTag tag = packet.getTag();
        EndWarpGateOpening wave = new EndWarpGateOpening(tag.getDouble(COMPOUND_KEY_HORIZONTAL), tag.getDouble(COMPOUND_KEY_VERTICAL), tag.getFloat(COMPOUND_KEY_RADIUS), level.getGameTime());
        BlockPos end = BlockPos.of(tag.getLong(COMPOUND_KEY_SECTION_END));
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition, end)) {
            if (!(level.getBlockEntity(pos) instanceof EndWarpGateBlockEntity gate)) {
                continue;
            }

            gate.opening = wave;
        }
        EndWarpGateRenderer.invalidate(level, worldPosition, getBlockState().getValue(EndWarpGateBlock.AXIS));
    }

    void beginOpening(EndWarpGateOpening wave, BlockPos end) {
        opening = wave;
        sectionEnd = end.immutable();
    }

    @Nullable EndWarpGateOpening getOpening() {
        return opening;
    }
}
