package net.ty.createcraftedbeginning.gas.network.segment;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeConnections;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.custody.UnresolvedGasCustody;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.Recovery;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeInflow.PipeEnd;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageConnections {
    private PipePageConnections() {
    }

    static boolean isPipeFaceReady(ServerLevel level, BlockPos pos, Direction face) {
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof AirtightPipeBlock) || !AirtightPipeConnections.isOpen(state, face)) {
            return false;
        }

        GasTransportBehaviour transport = GasConnectionResolver.getTransportBehaviour(level, pos);
        return transport != null && transport.getPendingFaces() == 0;
    }

    static List<PageContact> findContacts(ServerLevel level, PipePageIndex index, PipePageRuntime page) {
        List<PageContact> contacts = new ArrayList<>();
        for (Direction face : Iterate.directions) {
            BlockPos cell = findContactCell(page.storage, face);
            if (cell == null) {
                continue;
            }

            BlockPos peerCell = cell.relative(face);
            PipePageRuntime peer = index.findPageAt(peerCell);
            if (peer == null || !peerCell.equals(findContactCell(peer.storage, face.getOpposite()))) {
                continue;
            }

            PageContact contact = new PageContact(level, page, cell, face, peer, peerCell);
            if (!contact.getAsBoolean()) {
                continue;
            }

            contacts.add(contact);
        }

        return contacts;
    }

    static boolean connect(PipePageBinding binding, PageContact contact) {
        if (!contact.getAsBoolean()) {
            return false;
        }

        PipePageRuntime page = contact.page;
        PipePageRuntime peer = contact.peer;
        if (page.storage.junction()) {
            return connectJunction(binding, page, peer, contact.cell, contact.peerCell, contact.face.getOpposite(), contact);
        }

        if (peer.storage.junction()) {
            return connectJunction(binding, peer, page, contact.peerCell, contact.cell, contact.face, contact);
        }

        Run pageRun = page.storage.run(page.storage.index(contact.cell));
        Run peerRun = peer.storage.run(peer.storage.index(contact.peerCell));
        if (pageRun == null || peerRun == null) {
            return false;
        }

        LocalGasNode pageNode = binding.exchange.bindSegment(pageRun);
        LocalGasNode peerNode = binding.exchange.bindSegment(peerRun);
        if (contact.face.getAxisDirection() == AxisDirection.POSITIVE) {
            binding.connectSeam(contact.level, pageNode, peerNode, contact.cell, contact.peerCell, contact);
            return true;
        }

        binding.connectSeam(contact.level, peerNode, pageNode, contact.peerCell, contact.cell, contact);
        return true;
    }

    private static boolean connectJunction(PipePageBinding binding, PipePageRuntime junctionPage, PipePageRuntime neighborPage, BlockPos junctionCell, BlockPos neighborCell, Direction neighborFace, PageContact contact) {
        PipePageStorage neighbor = neighborPage.storage;
        Run junctionRun = junctionPage.storage.run(0);
        Run neighborRun = neighbor.run(neighbor.index(neighborCell));
        if (junctionRun == null || neighborRun == null) {
            return false;
        }

        LocalGasNode junctionNode = binding.bindJunction(junctionRun, junctionPage);
        boolean neighborJunction = neighbor.junction();
        LocalGasNode neighborNode = neighborJunction ? binding.bindJunction(neighborRun, neighborPage) : binding.exchange.bindSegment(neighborRun);
        ServerLevel level = contact.level;
        Recovery retain = (source, target, custody) -> UnresolvedGasCustody.retainTransfer(level, source == junctionNode ? junctionCell : neighborCell, target == junctionNode ? junctionCell : neighborCell, custody);
        GasTransferEdge edge = binding.connectContact(junctionNode, neighborNode, contact, retain);
        edge.observe(GasInflowContact.forEndpoints(level, junctionNode, junctionCell, neighborCell));
        if (!neighborJunction) {
            edge.observePipeEnds(null, new PipeEnd(neighborCell, neighborFace));
        }

        return true;
    }

    private static @Nullable BlockPos findContactCell(PipePageStorage storage, Direction face) {
        if (storage.junction()) {
            return storage.origin;
        }

        if (face.getAxis() != storage.direction.getAxis()) {
            return null;
        }

        if (face == storage.direction) {
            return storage.origin.relative(face, storage.length - 1);
        }

        return storage.origin;
    }

    record PageContact(ServerLevel level, PipePageRuntime page, BlockPos cell, Direction face, PipePageRuntime peer, BlockPos peerCell) implements BooleanSupplier {
        @Override
        public boolean getAsBoolean() {
            return (page.storage.junction() || page.accessible()) && (peer.storage.junction() || peer.accessible()) && isPipeFaceReady(level, cell, face) && isPipeFaceReady(level, peerCell, face.getOpposite());
        }
    }
}
