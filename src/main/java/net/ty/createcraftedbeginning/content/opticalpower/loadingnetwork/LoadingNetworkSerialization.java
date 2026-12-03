package net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.Network;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.Node;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.PhysicalNode;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.TrainHost;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData.TrainMember;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LoadingNetworkSerialization {
    private static final double PACKED_POSITION_LIMIT = 0x1.0p63;
    private static final String COMPOUND_KEY_NETWORKS = "Networks";
    private static final String COMPOUND_KEY_ID = "Id";
    private static final String COMPOUND_KEY_OWNER = "Owner";
    private static final String COMPOUND_KEY_NAME = "Name";
    private static final String COMPOUND_KEY_CUSTOM_COLOR = "CustomColor";
    private static final String COMPOUND_KEY_DISPLAY_NAME = "DisplayName";
    private static final String COMPOUND_KEY_NODES = "Nodes";
    private static final String COMPOUND_KEY_LOADER_ID = "LoaderId";
    private static final String COMPOUND_KEY_ANTENNA_ID = "AntennaId";
    private static final String COMPOUND_KEY_DIMENSION = "Dimension";
    private static final String COMPOUND_KEY_LOADER_POS = "LoaderPos";
    private static final String COMPOUND_KEY_ANTENNA_POS = "AntennaPos";
    private static final String COMPOUND_KEY_NETWORK_ID = "NetworkId";
    private static final String COMPOUND_KEY_ENABLED = "Enabled";
    private static final String COMPOUND_KEY_BEAM_ENABLED = "BeamEnabled";
    private static final String COMPOUND_KEY_ASSEMBLED = "Assembled";
    private static final String COMPOUND_KEY_TRAINS = "Trains";
    private static final String COMPOUND_KEY_TRAIN_ID = "TrainId";
    private static final String COMPOUND_KEY_CARRIAGE_ID = "CarriageId";
    static final String COMPOUND_KEY_MOVING = "Moving";
    private static final String COMPOUND_KEY_PHYSICAL = "Physical";
    private static final String COMPOUND_KEY_SUB_LEVEL = "SubLevel";
    private static final String COMPOUND_KEY_HOLDING_CHUNK = "HoldingChunk";
    private static final String COMPOUND_KEY_DETACHED = "Detached";
    private static final String COMPOUND_KEY_TRANSFER = "CCBLoadingNetworkTransfer";

    private static final List<String> COLLECTIONS = List.of(COMPOUND_KEY_NETWORKS, COMPOUND_KEY_NODES, COMPOUND_KEY_ASSEMBLED, COMPOUND_KEY_TRAINS, COMPOUND_KEY_DETACHED, COMPOUND_KEY_PHYSICAL, COMPOUND_KEY_MOVING);

    private LoadingNetworkSerialization() {
    }

    static Contents read(CompoundTag compoundTag) {
        if (COLLECTIONS.stream().noneMatch(compoundTag::contains)) {
            throw new IllegalArgumentException("Loading network data must contain a recognized collection.");
        }

        Contents data = new Contents(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>(), readList(compoundTag, COMPOUND_KEY_MOVING));
        readEntries(compoundTag, COMPOUND_KEY_NETWORKS, entry -> {
            UUID id = readUuid(entry, COMPOUND_KEY_ID);
            String name = entry.getString(COMPOUND_KEY_NAME);
            Integer customColor = entry.contains(COMPOUND_KEY_CUSTOM_COLOR, Tag.TAG_INT) ? entry.getInt(COMPOUND_KEY_CUSTOM_COLOR) : null;
            data.networks.put(id, new Network(readUuid(entry, COMPOUND_KEY_OWNER), name, LoadingNetworkColors.from(id), customColor));
        });
        readEntries(compoundTag, COMPOUND_KEY_NODES, entry -> {
            Node node = readStoredNode(entry);
            data.nodes.put(node.loader(), node);
        });
        readEntries(compoundTag, COMPOUND_KEY_ASSEMBLED, entry -> {
            Node node = readStoredNode(entry);
            data.assembled.put(node.loaderId(), node);
        });
        readEntries(compoundTag, COMPOUND_KEY_TRAINS, entry -> {
            Node node = readStoredNode(entry);
            TrainHost host = null;
            if (entry.hasUUID(COMPOUND_KEY_TRAIN_ID)) {
                UUID carriage = entry.hasUUID(COMPOUND_KEY_CARRIAGE_ID) ? entry.getUUID(COMPOUND_KEY_CARRIAGE_ID) : null;
                host = new TrainHost(entry.getUUID(COMPOUND_KEY_TRAIN_ID), carriage);
            }
            data.trainMembers.put(node.loaderId(), new TrainMember(node, host));
        });
        readEntries(compoundTag, COMPOUND_KEY_DETACHED, entry -> {
            GlobalPos pos = GlobalPos.of(readDimension(entry, COMPOUND_KEY_DIMENSION), readPos(entry, COMPOUND_KEY_LOADER_POS));
            data.detached.put(pos, readUuid(entry, COMPOUND_KEY_LOADER_ID));
        });
        readEntries(compoundTag, COMPOUND_KEY_PHYSICAL, entry -> {
            Node node = readStoredNode(entry);
            data.physical.put(node.loaderId(), new PhysicalNode(readUuid(entry, COMPOUND_KEY_SUB_LEVEL), node, entry.contains(COMPOUND_KEY_HOLDING_CHUNK) ? new ChunkPos(entry.getLong(COMPOUND_KEY_HOLDING_CHUNK)) : null));
        });
        return data;
    }

    static CompoundTag write(CompoundTag compoundTag, Contents data) {
        ListTag savedNetworks = new ListTag();
        data.networks.forEach((id, network) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(COMPOUND_KEY_ID, id);
            entry.putUUID(COMPOUND_KEY_OWNER, network.owner());
            entry.putString(COMPOUND_KEY_NAME, network.name());
            Integer customColor = network.customColor();
            if (customColor != null) {
                entry.putInt(COMPOUND_KEY_CUSTOM_COLOR, customColor);
            }
            savedNetworks.add(entry);
        });
        compoundTag.put(COMPOUND_KEY_NETWORKS, savedNetworks);
        ListTag savedNodes = new ListTag();
        for (Node node : data.nodes.values()) {
            savedNodes.add(writeNode(node));
        }
        compoundTag.put(COMPOUND_KEY_NODES, savedNodes);
        ListTag savedAssembled = new ListTag();
        for (Node node : data.assembled.values()) {
            savedAssembled.add(writeNode(node));
        }
        compoundTag.put(COMPOUND_KEY_ASSEMBLED, savedAssembled);
        ListTag savedTrains = new ListTag();
        for (TrainMember member : data.trainMembers.values()) {
            CompoundTag entry = writeNode(member.node());
            TrainHost host = member.host();
            if (host != null) {
                entry.putUUID(COMPOUND_KEY_TRAIN_ID, host.train());
                UUID carriage = host.carriage();
                if (carriage != null) {
                    entry.putUUID(COMPOUND_KEY_CARRIAGE_ID, carriage);
                }
            }
            savedTrains.add(entry);
        }
        compoundTag.put(COMPOUND_KEY_TRAINS, savedTrains);
        ListTag savedDetached = new ListTag();
        data.detached.forEach((pos, identity) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString(COMPOUND_KEY_DIMENSION, pos.dimension().location().toString());
            entry.putLong(COMPOUND_KEY_LOADER_POS, pos.pos().asLong());
            entry.putUUID(COMPOUND_KEY_LOADER_ID, identity);
            savedDetached.add(entry);
        });
        compoundTag.put(COMPOUND_KEY_DETACHED, savedDetached);
        ListTag savedPhysical = new ListTag();
        for (PhysicalNode member : data.physical.values()) {
            CompoundTag entry = writeNode(member.node());
            entry.putUUID(COMPOUND_KEY_SUB_LEVEL, member.host());
            ChunkPos holdingChunk = member.holdingChunk();
            if (holdingChunk != null) {
                entry.putLong(COMPOUND_KEY_HOLDING_CHUNK, holdingChunk.toLong());
            }
            savedPhysical.add(entry);
        }
        compoundTag.put(COMPOUND_KEY_PHYSICAL, savedPhysical);
        compoundTag.put(COMPOUND_KEY_MOVING, data.moving);
        return compoundTag;
    }

    static Node readNode(CompoundTag compoundTag) {
        ResourceLocation id = ResourceLocation.parse(compoundTag.getString(COMPOUND_KEY_DIMENSION));
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
        GlobalPos loader = GlobalPos.of(dimension, BlockPos.of(compoundTag.getLong(COMPOUND_KEY_LOADER_POS)));
        GlobalPos antenna = GlobalPos.of(dimension, BlockPos.of(compoundTag.getLong(COMPOUND_KEY_ANTENNA_POS)));
        UUID network = compoundTag.hasUUID(COMPOUND_KEY_NETWORK_ID) ? compoundTag.getUUID(COMPOUND_KEY_NETWORK_ID) : null;
        return readNode(compoundTag, loader, antenna, network);
    }

    static @Nullable Node readTransfer(@Nullable CompoundTag compoundTag) {
        if (compoundTag == null || !compoundTag.contains(COMPOUND_KEY_TRANSFER, Tag.TAG_COMPOUND)) {
            return null;
        }

        return readNode(compoundTag.getCompound(COMPOUND_KEY_TRANSFER));
    }

    static void writeTransfer(CompoundTag compoundTag, Node node) {
        compoundTag.put(COMPOUND_KEY_TRANSFER, writeNode(node));
    }

    static UUID readUuid(CompoundTag entry, String key) {
        if (!entry.hasUUID(key)) {
            throw new IllegalArgumentException("Field '" + key + "' must contain a UUID.");
        }

        return entry.getUUID(key);
    }

    static ResourceKey<Level> readDimension(CompoundTag entry, String key) {
        String value = entry.getString(key);
        ResourceLocation dimension = ResourceLocation.tryParse(value);
        if (dimension == null || dimension.getPath().isEmpty()) {
            throw new IllegalArgumentException("Field '" + key + "' must name a dimension; got '" + value + "'.");
        }

        return ResourceKey.create(Registries.DIMENSION, dimension);
    }

    static BlockPos readPos(CompoundTag entry, String key) {
        if (entry.get(key) instanceof NumericTag number) {
            if (number.getId() != Tag.TAG_FLOAT && number.getId() != Tag.TAG_DOUBLE) {
                return BlockPos.of(number.getAsLong());
            }

            double value = number.getAsDouble();
            if (value >= -PACKED_POSITION_LIMIT && value < PACKED_POSITION_LIMIT && value == Math.rint(value)) {
                return BlockPos.of((long) value);
            }
        }

        throw new IllegalArgumentException("Field '" + key + "' must contain an exact 64-bit integer block position.");
    }

    static void readEntries(CompoundTag tag, String key, Consumer<CompoundTag> reader) {
        readEntries(readList(tag, key), key, reader);
    }

    static void readEntries(ListTag entries, String key, Consumer<CompoundTag> reader) {
        for (int index = 0; index < entries.size(); index++) {
            try {
                reader.accept(entries.getCompound(index));
            }
            catch (IllegalArgumentException failure) {
                CCBAPI.LOGGER.warn("Failed to decode loading network entry {} in '{}'; skipping this entry.", index, key, failure);
            }
        }
    }

    private static Node readStoredNode(CompoundTag compoundTag) {
        ResourceKey<Level> dimension = readDimension(compoundTag, COMPOUND_KEY_DIMENSION);
        GlobalPos loader = GlobalPos.of(dimension, readPos(compoundTag, COMPOUND_KEY_LOADER_POS));
        GlobalPos antenna = GlobalPos.of(dimension, readPos(compoundTag, COMPOUND_KEY_ANTENNA_POS));
        UUID network = compoundTag.contains(COMPOUND_KEY_NETWORK_ID) ? readUuid(compoundTag, COMPOUND_KEY_NETWORK_ID) : null;
        return readNode(compoundTag, loader, antenna, network);
    }

    private static Node readNode(CompoundTag compoundTag, GlobalPos loader, GlobalPos antenna, @Nullable UUID network) {
        return new Node(readUuid(compoundTag, COMPOUND_KEY_LOADER_ID), loader, readUuid(compoundTag, COMPOUND_KEY_ANTENNA_ID), antenna, network, NbtValues.getBooleanOrDefault(compoundTag, COMPOUND_KEY_ENABLED, true), NbtValues.getBooleanOrDefault(compoundTag, COMPOUND_KEY_BEAM_ENABLED, true), compoundTag.getString(COMPOUND_KEY_DISPLAY_NAME));
    }

    private static ListTag readList(CompoundTag tag, String key) {
        Tag stored = tag.get(key);
        if (stored == null) {
            return new ListTag();
        }

        if (!(stored instanceof ListTag list) || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) {
            throw new IllegalArgumentException("Loading network collection '" + key + "' must be a list of compounds.");
        }

        return list;
    }

    private static CompoundTag writeNode(Node node) {
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.putUUID(COMPOUND_KEY_LOADER_ID, node.loaderId());
        compoundTag.putString(COMPOUND_KEY_DISPLAY_NAME, node.name());
        compoundTag.putBoolean(COMPOUND_KEY_ENABLED, node.enabled());
        compoundTag.putBoolean(COMPOUND_KEY_BEAM_ENABLED, node.beamEnabled());
        compoundTag.putUUID(COMPOUND_KEY_ANTENNA_ID, node.antennaId());
        GlobalPos loader = node.loader();
        compoundTag.putString(COMPOUND_KEY_DIMENSION, loader.dimension().location().toString());
        compoundTag.putLong(COMPOUND_KEY_LOADER_POS, loader.pos().asLong());
        compoundTag.putLong(COMPOUND_KEY_ANTENNA_POS, node.antenna().pos().asLong());
        UUID network = node.networkId();
        if (network != null) {
            compoundTag.putUUID(COMPOUND_KEY_NETWORK_ID, network);
        }
        return compoundTag;
    }

    record Contents(Map<UUID, Network> networks, Map<GlobalPos, Node> nodes, Map<GlobalPos, UUID> detached, Map<UUID, Node> assembled, Map<UUID, TrainMember> trainMembers, Map<UUID, PhysicalNode> physical, ListTag moving) {}
}
