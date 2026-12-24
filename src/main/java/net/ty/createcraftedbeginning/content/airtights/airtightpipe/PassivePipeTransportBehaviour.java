package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.EnumMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class PassivePipeTransportBehaviour extends GasTransportBehaviour {
    private static final String COMPOUND_KEY_ATMOSPHERIC_OUTLETS = "AtmosphericOutlets";
    private @Nullable EnumMap<Direction, GasReleaseState> outletEffects;
    private @Nullable AirtightPipeInspection inspection;

    protected PassivePipeTransportBehaviour(SmartBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (clientPacket || outletEffects == null) {
            return;
        }

        CompoundTag outlets = new CompoundTag();
        outletEffects.forEach((face, effects) -> outlets.put(face.getSerializedName(), effects.write(provider)));
        compoundTag.put(COMPOUND_KEY_ATMOSPHERIC_OUTLETS, outlets);
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        outletEffects = null;
        if (!compoundTag.contains(COMPOUND_KEY_ATMOSPHERIC_OUTLETS, Tag.TAG_COMPOUND)) {
            return;
        }

        CompoundTag outlets = compoundTag.getCompound(COMPOUND_KEY_ATMOSPHERIC_OUTLETS);
        outletEffects = new EnumMap<>(Direction.class);
        for (Direction face : Iterate.directions) {
            String name = face.getSerializedName();
            if (!outlets.contains(name, Tag.TAG_COMPOUND)) {
                continue;
            }

            outletEffects.put(face, GasReleaseState.read(outlets.getCompound(name), provider));
        }
    }

    @Override
    public boolean canConnectOnFace(BlockState state, Direction direction) {
        if (!isConnectionFaceEnabled(state, direction)) {
            return false;
        }

        Level level = getWorld();
        if (level == null) {
            return false;
        }

        BlockPos adjacentPos = blockEntity.getBlockPos().relative(direction);
        return level.isLoaded(adjacentPos) && isValidConnectionTarget(level, adjacentPos, level.getBlockState(adjacentPos), direction);
    }

    public void releaseToAtmosphere(ServerLevel server, GasReleaseRequest request) {
        if (outletEffects == null) {
            outletEffects = new EnumMap<>(Direction.class);
        }

        Direction face = request.direction().orElseThrow();
        GasReleaseState effects = outletEffects.computeIfAbsent(face, ignored -> new GasReleaseState());
        blockEntity.setChanged();
        GasReleaseService.release(server, request, effects, false);
    }

    public void transformOutlets(StructureTransform transform) {
        if (outletEffects == null) {
            return;
        }

        EnumMap<Direction, GasReleaseState> transformed = new EnumMap<>(Direction.class);
        outletEffects.forEach((face, effects) -> transformed.put(transform.rotateFacing(transform.mirrorFacing(face)), effects));
        outletEffects = transformed;
    }

    AirtightPipeInspection inspection() {
        if (inspection == null) {
            inspection = new AirtightPipeInspection();
        }

        return inspection;
    }
}
