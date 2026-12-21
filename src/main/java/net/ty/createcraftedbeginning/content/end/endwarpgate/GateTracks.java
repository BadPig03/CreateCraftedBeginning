package net.ty.createcraftedbeginning.content.end.endwarpgate;

import com.simibubi.create.api.contraption.train.PortalTrackProvider;
import com.simibubi.create.api.contraption.train.PortalTrackProvider.Exit;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import com.simibubi.create.content.trains.track.TrackShape;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GateTracks {
    private GateTracks() {
    }

    public static void register() {
        PortalTrackProvider.REGISTRY.register(CCBBlocks.END_WARP_GATE.get(), GateTracks::findExit);
    }

    static boolean disconnect(ServerLevel source, Gate gate, Gate other) {
        boolean connected = false;
        for (Direction inbound : Iterate.directionsInAxis(gate.along().getClockWise().getAxis())) {
            TrackShape shape = TrackShape.asPortal(inbound);
            for (int v = 0; v < gate.height(); v++) {
                for (int u = 0; u < gate.width(); u++) {
                    BlockPos portal = gate.at(u, v);
                    BlockPos pos = portal.relative(inbound.getOpposite());
                    BlockState state = source.getBlockState(pos);
                    if (!(state.getBlock() instanceof TrackBlock) || state.getValue(TrackBlock.SHAPE) != shape || !(source.getBlockEntity(pos) instanceof TrackBlockEntity track)) {
                        continue;
                    }

                    BlockFace exit = exitFace(gate, other, portal, inbound);
                    ServerLevel target = source.getServer().getLevel(other.dimension());
                    if (!boundTo(track, other, exit.getPos()) || target == null || !matchesReturnTrack(target, exit, gate, pos)) {
                        track.boundLocation = null;
                    }

                    source.destroyBlock(pos, true);
                    connected = true;
                }
            }
        }
        return connected;
    }

    private static @Nullable Exit findExit(ServerLevel level, BlockFace track) {
        BlockPos portal = track.getConnectedPos();
        Direction inbound = track.getFace();
        Gate gate = GateNetwork.active(level, portal);
        if (gate == null || !gate.contains(portal) || inbound.getAxis() == gate.axis()) {
            return null;
        }

        if (PortalTrackProvider.isSupportedPortal(level.getBlockState(track.getPos().relative(inbound.getOpposite())))) {
            return null;
        }

        Gate other = GateNetwork.partner(level, gate);
        if (other == null) {
            return null;
        }

        ServerLevel target = level.getServer().getLevel(other.dimension());
        if (target == null || !level.getServer().isLevelEnabled(target) || !GateNetwork.validate(level, gate) || !GateNetwork.validate(target, other)) {
            return null;
        }

        return new Exit(target, exitFace(gate, other, portal, inbound));
    }

    private static BlockFace exitFace(Gate gate, Gate other, BlockPos portal, Direction inbound) {
        Direction outgoing = gate.rotateTo(other, inbound);
        BlockPos destination = other.at(gate.column(portal), portal.getY() - gate.origin().getY());
        return new BlockFace(destination.relative(outgoing), outgoing.getOpposite());
    }

    private static boolean boundTo(TrackBlockEntity track, Gate destination, BlockPos pos) {
        Pair<ResourceKey<Level>, BlockPos> bound = track.boundLocation;
        return bound != null && bound.getFirst() == destination.dimension() && bound.getSecond().equals(pos);
    }

    private static boolean matchesReturnTrack(ServerLevel target, BlockFace exit, Gate gate, BlockPos sourcePos) {
        BlockPos pos = exit.getPos();
        BlockState state = target.getBlockState(pos);
        return state.getBlock() instanceof TrackBlock && state.getValue(TrackBlock.SHAPE) == TrackShape.asPortal(exit.getFace()) && target.getBlockEntity(pos) instanceof TrackBlockEntity track && boundTo(track, gate, sourcePos);
    }
}
