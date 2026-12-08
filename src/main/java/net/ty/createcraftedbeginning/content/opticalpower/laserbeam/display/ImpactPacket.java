package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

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
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSite.Section;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record ImpactPacket(ResourceLocation dimension, BlockPos source, long column, @Nullable ImpactSite site, short brightness) implements ClientboundPacketPayload {
    static final short REMOVE = -1;
    public static final StreamCodec<RegistryFriendlyByteBuf, ImpactPacket> STREAM_CODEC = StreamCodec.ofMember(ImpactPacket::write, ImpactPacket::read);

    public ImpactPacket {
        brightness = BeamBrightnessPacket.standard(brightness);
    }

    private static ImpactPacket read(RegistryFriendlyByteBuf buf) {
        ResourceLocation dimension = buf.readResourceLocation();
        BlockPos source = buf.readBlockPos();
        long column = buf.readLong();
        ImpactSite site = buf.readNullable(in -> {
            Vec3 point = in.readVec3();
            Vec3 normal = readDirection(in);
            Vec3 incoming = readDirection(in);
            Surface surface = new Surface(readDirection(in), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat(), in.readFloat());
            Section section = new Section(readDirection(in), readDirection(in), in.readFloat(), in.readFloat(), in.readFloat());
            return new ImpactSite(point, normal, incoming, surface, section);
        });
        return new ImpactPacket(dimension, source, column, site, buf.readShort());
    }

    private static Vec3 readDirection(FriendlyByteBuf buf) {
        return new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    private static void writeDirection(FriendlyByteBuf buf, Vec3 direction) {
        buf.writeFloat((float) direction.x);
        buf.writeFloat((float) direction.y);
        buf.writeFloat((float) direction.z);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        if (!(player.level() instanceof ClientLevel level) || !level.dimension().location().equals(dimension)) {
            return;
        }

        ImpactSparks.receive(level, this);
        if (site == null && brightness != REMOVE) {
            WallSpots.tint(level, source, column, brightness);
            return;
        }

        WallSpots.receive(level, this);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.LASER_IMPACT;
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeBlockPos(source);
        buf.writeLong(column);
        buf.writeBoolean(site != null);
        if (site != null) {
            buf.writeVec3(site.point());
            writeDirection(buf, site.normal());
            writeDirection(buf, site.incoming());
            Surface surface = site.surface();
            writeDirection(buf, surface.tangent());
            buf.writeFloat((float) surface.width());
            buf.writeFloat((float) surface.minU());
            buf.writeFloat((float) surface.maxU());
            buf.writeFloat((float) surface.minV());
            buf.writeFloat((float) surface.maxV());
            Section section = site.section();
            writeDirection(buf, section.across());
            writeDirection(buf, section.offset());
            buf.writeFloat((float) section.length());
            buf.writeFloat((float) section.signedWidth());
            buf.writeFloat((float) section.slope());
        }
        buf.writeShort(brightness);
    }
}
