package net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerTrainCarriage;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.Node;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.TrainHost;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.TrainMember;
import net.ty.createcraftedbeginning.mixin.common.accessor.CarriageAccessor;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LoadingNetworkTrains {
    private final Map<Carriage, Layout> layouts = new IdentityHashMap<>();

    private static @Nullable Layout readMembers(MinecraftServer server, UUID train, Carriage carriage, @Nullable Layout previous) {
        if (ChunkStabilizerTrainCarriage.waitingToRetry(server, carriage)) {
            return null;
        }

        CarriageContraptionEntity entity = carriage.anyAvailableEntity();
        if (entity != null && entity.isAlive() && entity.getContraption() instanceof CarriageContraption contraption) {
            if (contraption.disassembled) {
                return new Layout(null, entity.getUUID(), List.of());
            }

            return new Layout(null, entity.getUUID(), List.copyOf(LoadingNetworkContraptions.members(contraption).values()));
        }

        CompoundTag source = ((CarriageAccessor) carriage).ccb$getSerialisedEntity();
        ChunkStabilizerTrainCarriage geometry = ChunkStabilizerTrainCarriage.readSnapshot(server, train, carriage, source);
        if (geometry == null) {
            return null;
        }

        if (previous != null && previous.geometry() == geometry) {
            return previous;
        }

        return new Layout(geometry, savedCarriageId(source), LoadingNetworkTrainSerialization.read(source, server.overworld().holderLookup(Registries.BLOCK)));
    }

    private static @Nullable UUID savedCarriageId(CompoundTag source) {
        if (!source.hasUUID(Entity.UUID_TAG)) {
            return null;
        }

        return source.getUUID(Entity.UUID_TAG);
    }

    void refresh(MinecraftServer server, LoadingNetworkSavedData data) {
        Map<UUID, TrainMember> members = new HashMap<>();
        Set<Carriage> present = new HashSet<>();
        Map<UUID, Set<UUID>> unreadable = new HashMap<>();
        for (Train train : Create.RAILWAYS.trains.values()) {
            if (train.invalid) {
                continue;
            }

            for (Carriage carriage : train.carriages) {
                present.add(carriage);
                Layout previous = layouts.get(carriage);
                Layout layout = null;
                try {
                    layout = readMembers(server, train.id, carriage, previous);
                }
                catch (RuntimeException failure) {
                    ChunkStabilizerTrainCarriage.suspendWork(server, train.id, carriage, "read the loader membership", failure);
                }
                if (layout != null) {
                    layouts.put(carriage, layout);
                }
                else {
                    layout = previous;
                }
                if (layout == null) {
                    unreadable.computeIfAbsent(train.id, ignored -> new HashSet<>()).add(savedCarriageId(((CarriageAccessor) carriage).ccb$getSerialisedEntity()));
                    continue;
                }

                if (layout.members().isEmpty()) {
                    continue;
                }

                TrainHost host = new TrainHost(train.id, layout.carriage());
                for (Node node : layout.members()) {
                    members.put(node.loaderId(), new TrainMember(node, host));
                }
            }
        }
        layouts.keySet().retainAll(present);
        if (!unreadable.isEmpty()) {
            for (TrainMember stored : data.trainMembers()) {
                TrainHost host = stored.host();
                if (host != null) {
                    Set<UUID> candidates = unreadable.get(host.train());
                    if (candidates == null || host.carriage() != null && !candidates.contains(host.carriage()) && !candidates.contains(null)) {
                        continue;
                    }
                }

                members.putIfAbsent(stored.node().loaderId(), stored);
            }
        }
        data.updateTrainMembers(members);
    }

    private record Layout(@Nullable ChunkStabilizerTrainCarriage geometry, @Nullable UUID carriage, List<Node> members) {}
}
