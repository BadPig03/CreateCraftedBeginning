package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record BeamBrightnessPacket(ResourceLocation dimension, BlockPos source, long column, short brightness) implements ClientboundPacketPayload {
    static final short FULL = 256;
    public static final StreamCodec<RegistryFriendlyByteBuf, BeamBrightnessPacket> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, BeamBrightnessPacket::dimension, BlockPos.STREAM_CODEC, BeamBrightnessPacket::source, ByteBufCodecs.VAR_LONG, BeamBrightnessPacket::column, ByteBufCodecs.SHORT, BeamBrightnessPacket::brightness, BeamBrightnessPacket::new);

    static short of(double fluxLm) {
        double gain = Math.sqrt(fluxLm <= 1 ? fluxLm : 1 + (fluxLm - 1) / 15);
        return (short) Math.min(Short.MAX_VALUE, Math.round(gain * FULL));
    }

    static short standard(short brightness) {
        return (short) Math.min(brightness, FULL);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        if (!(player.level() instanceof ClientLevel level) || !level.dimension().location().equals(dimension)) {
            return;
        }

        short effectBrightness = standard(brightness);
        WallSpots.tint(level, source, column, effectBrightness);
        ImpactSparks.tint(level, source, effectBrightness);
        StraightLaserRenderer.tint(level, source, column, brightness);
        MirrorLaserRenderer.tint(level, source, column, brightness);
        LensAndFoldedBeamDisplay.tint(level, source, column, brightness);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.BEAM_BRIGHTNESS;
    }
}
