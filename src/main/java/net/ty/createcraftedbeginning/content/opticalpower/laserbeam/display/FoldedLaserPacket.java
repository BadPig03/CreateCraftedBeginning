package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Material;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Run;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record FoldedLaserPacket(ResourceLocation dimension, BlockPos source, long column, List<List<Vec3>> faces, BlockPos anchor, @Nullable ShipBeamBasis basis, List<Run> runs) implements ClientboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, FoldedLaserPacket> STREAM_CODEC = StreamCodec.ofMember(FoldedLaserPacket::write, FoldedLaserPacket::read);

    private static final int VERTEX_BYTES = 3 * Float.BYTES;
    private static final int ANCHOR_MARKER = -1;
    private static final int ANCHOR_WITH_BASIS_MARKER = -2;

    public FoldedLaserPacket {
        runs = List.copyOf(runs);
        faces = faces.stream().map(List::copyOf).toList();
    }

    private static FoldedLaserPacket read(RegistryFriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        BlockPos source = buf.readBlockPos();
        long column = buf.readLong();
        int count = buf.readVarInt();
        BlockPos anchor = source;
        ShipBeamBasis basis = null;
        if (count == ANCHOR_MARKER || count == ANCHOR_WITH_BASIS_MARKER) {
            anchor = buf.readBlockPos();
            if (count == ANCHOR_WITH_BASIS_MARKER) {
                basis = new ShipBeamBasis(readVertex(buf), readVertex(buf), readVertex(buf));
            }
            count = buf.readVarInt();
        }
        int maxFaces = buf.readableBytes() / 37;
        if (count < 0 || count > maxFaces) {
            throw new DecoderException("Folded beam face count must be between 0 and " + maxFaces + "; got " + count + '.');
        }

        List<List<Vec3>> faces = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int size = buf.readVarInt();
            int maxVertices = buf.readableBytes() / VERTEX_BYTES;
            if (size < 3 || size > maxVertices) {
                throw new DecoderException("Folded beam face " + i + " requires at least 3 vertices and must fit in the buffer; got " + size + " vertices with room for " + maxVertices + '.');
            }

            List<Vec3> face = new ArrayList<>(size);
            for (int k = 0; k < size; k++) {
                face.add(readVertex(buf));
            }
            faces.add(face);
        }
        int groups = buf.readVarInt();
        if (groups < 0 || groups > count) {
            throw new DecoderException("Folded beam material group count must be between 0 and " + count + "; got " + groups + '.');
        }

        int remaining = count;
        List<Run> runs = new ArrayList<>(groups);
        for (int i = 0; i < groups; i++) {
            int length = buf.readVarInt();
            if (length <= 0 || length > remaining) {
                throw new DecoderException("Folded beam material group " + i + " requires a positive face count no greater than the remaining " + remaining + "; got " + length + '.');
            }

            int cap = buf.readVarInt() - 1;
            if (cap < -1 || cap >= length) {
                throw new DecoderException("Folded beam end face index for group " + i + " must be -1 or in [0, " + length + "); got " + cap + '.');
            }

            BeamSkin skin = new BeamSkin(readVertex(buf), readVertex(buf), readVertex(buf), new BeamWidthProfile(buf.readFloat(), buf.readFloat()), buf.readDouble(), BeamBoundary.read(buf), buf.readBoolean());
            runs.add(new Run(length, skin, cap, buf.readEnum(Material.class)));
            remaining -= length;
        }
        if (groups != 0 && remaining != 0) {
            throw new DecoderException("Folded beam material groups must cover all " + count + " faces; " + remaining + " faces are unassigned.");
        }

        return new FoldedLaserPacket(dimension, source, column, faces, anchor, basis, runs);
    }

    private static Vec3 readVertex(RegistryFriendlyByteBuf buf) {
        return new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    private static void writeVertex(FriendlyByteBuf buf, Vec3 vertex) {
        buf.writeFloat((float) vertex.x);
        buf.writeFloat((float) vertex.y);
        buf.writeFloat((float) vertex.z);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        if (!(player.level() instanceof ClientLevel level) || !level.dimension().location().equals(dimension)) {
            return;
        }

        LensAndFoldedBeamDisplay.receive(level, this);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.FOLDED_LASER_FACES;
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(source);
        buf.writeLong(column);
        if (!anchor.equals(source)) {
            buf.writeVarInt(basis == null ? ANCHOR_MARKER : ANCHOR_WITH_BASIS_MARKER);
            buf.writeBlockPos(anchor);
            if (basis != null) {
                writeVertex(buf, basis.start());
                writeVertex(buf, basis.direction());
                writeVertex(buf, basis.transverse());
            }
        }
        buf.writeCollection(faces, (out, face) -> out.writeCollection(face, FoldedLaserPacket::writeVertex));
        buf.writeCollection(runs, (out, run) -> {
            out.writeVarInt(run.count());
            out.writeVarInt(run.capIndex() + 1);
            BeamSkin skin = run.skin();
            writeVertex(out, skin.start());
            writeVertex(out, skin.direction());
            writeVertex(out, skin.across());
            BeamWidthProfile profile = skin.profile();
            out.writeFloat((float) profile.signedWidth());
            out.writeFloat((float) profile.slope());
            out.writeDouble(skin.travel());
            skin.boundary().write(out);
            out.writeBoolean(skin.reflected());
            out.writeEnum(run.material());
        });
    }
}
