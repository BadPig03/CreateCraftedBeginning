package net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerNetwork;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerSnapshot.Member;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkBinding;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkRuntime.Status;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.Node;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.PhysicalNode;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class ChunkStabilizerMembers {
    private ChunkStabilizerMembers() {
    }

    public static ChunkStabilizerSnapshot create(LoadingNetworkSavedData data, UUID network, boolean editable) {
        LoadingNetworkBinding binding = data.binding(network);
        List<Member> all = new ArrayList<>();
        for (Node node : data.members(network)) {
            all.add(new Member(node.loaderId(), node.loader(), node.enabled(), node.beamEnabled(), data.runtime().status(node), false, false, false, node.name()));
        }
        List<Node> assembled = data.assembledMembers(network);
        for (Node node : assembled) {
            all.add(assembled(data, node));
        }
        String name = binding == null ? "" : binding.name();
        return new ChunkStabilizerSnapshot(network, name, editable, data.color(network), data.defaultColor(network), data.customColor(network) != null, all.size(), assembled.size(), all);
    }

    public static @Nullable Member find(ServerLevel level, UUID network, UUID identity) {
        LoadingNetworkSavedData data = LoadingNetworkSavedData.get(level);
        Node node = data.member(network, identity);
        if (node == null) {
            return null;
        }

        GlobalPos position = node.loader();
        if (node.equals(data.nodeAt(position))) {
            return new Member(identity, position, node.enabled(), node.beamEnabled(), data.runtime().status(node), false, false, false, node.name());
        }

        return assembled(data, node);
    }

    public static void updateLoadedBeam(MinecraftServer server, LoadingNetworkSavedData data, Member member, boolean enabled) {
        if (member.train() || member.moving()) {
            return;
        }

        GlobalPos position = member.position();
        ServerLevel level = server.getLevel(position.dimension());
        BlockPos pos = position.pos();
        if (level == null || !level.isLoaded(pos)) {
            return;
        }

        UUID identity = member.identity();
        PhysicalNode physical = data.physicalNode(identity);
        UUID expectedHost = physical == null ? null : physical.host();
        if (!Objects.equals(expectedHost, SubLevelBridge.subLevelId(level, pos)) || !(level.getBlockEntity(pos) instanceof ChunkStabilizerBlockEntity loader) || !identity.equals(loader.networkNodeId())) {
            return;
        }

        loader.setBeamEnabled(enabled);
    }

    static ChunkStabilizerSnapshot create(ChunkStabilizerBlockEntity loader, UUID player) {
        LoadingNetworkBinding binding = ChunkStabilizerNetwork.binding(loader);
        if (binding != null && loader.getLevel() instanceof ServerLevel level) {
            return create(level, binding.id(), player);
        }

        return new ChunkStabilizerSnapshot(null, "", false, LoadingNetworkSavedData.UNBOUND_COLOR, LoadingNetworkSavedData.UNBOUND_COLOR, false, 0, 0, List.of());
    }

    static ChunkStabilizerSnapshot create(ServerLevel level, UUID network, UUID player) {
        LoadingNetworkSavedData data = LoadingNetworkSavedData.get(level);
        return create(data, network, data.owns(network, player));
    }

    private static Member assembled(LoadingNetworkSavedData data, Node node) {
        UUID identity = node.loaderId();
        boolean train = data.trainNode(identity) != null;
        boolean moving = data.moving().contains(identity);
        boolean physical = data.physicalNode(identity) != null;
        Status status = train || moving || physical ? data.runtime().status(node) : Status.ASSEMBLED;
        return new Member(identity, node.loader(), node.enabled(), node.beamEnabled(), status, train, moving, physical, node.name());
    }
}
