package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import io.netty.handler.codec.DecoderException;
import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record LaserUpdatePacket(ResourceLocation dimension, long session, long sequence, boolean last, BlockPos source, long base, long instance, long path, long subscription, long geometry, long tint, short brightness, boolean pose, @Nullable LaserPatch patch) implements ClientboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, LaserUpdatePacket> STREAM_CODEC = StreamCodec.ofMember(LaserUpdatePacket::write, LaserUpdatePacket::read);

    private static LaserUpdatePacket read(RegistryFriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        long session = buf.readVarLong();
        long sequence = buf.readVarLong();
        boolean last = buf.readBoolean();
        BlockPos source = buf.readBlockPos();
        long base = buf.readVarLong();
        long instance = buf.readVarLong();
        long path = buf.readVarLong();
        long subscription = buf.readVarLong();
        long geometry = buf.readVarLong();
        long tint = buf.readVarLong();
        short brightness = buf.readShort();
        boolean pose = buf.readBoolean();
        boolean present = buf.readBoolean();
        if (session <= 0 || instance <= 0 || path <= 0 || subscription <= 0 || geometry <= 0 || tint <= 0 || brightness < 0 || base < 0 || base >= sequence || pose && base == 0 || !present && base != 0) {
            throw new DecoderException("Invalid laser revision.");
        }

        return new LaserUpdatePacket(dimension, session, sequence, last, source, base, instance, path, subscription, geometry, tint, brightness, pose, present ? LaserPatch.read(buf) : null);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        if (player.level() instanceof ClientLevel level && level.dimension().location().equals(dimension)) {
            LaserPlayback.receive(level, this);
        }
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.LASER_UPDATE;
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeVarLong(session);
        buf.writeVarLong(sequence);
        buf.writeBoolean(last);
        buf.writeBlockPos(source);
        buf.writeVarLong(base);
        buf.writeVarLong(instance);
        buf.writeVarLong(path);
        buf.writeVarLong(subscription);
        buf.writeVarLong(geometry);
        buf.writeVarLong(tint);
        buf.writeShort(brightness);
        buf.writeBoolean(pose);
        buf.writeBoolean(patch != null);
        if (patch != null) {
            patch.write(buf);
        }
    }
}
