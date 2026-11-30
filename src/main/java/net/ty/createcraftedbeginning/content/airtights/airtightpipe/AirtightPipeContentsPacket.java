package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightPipeContentsPacket(ResourceLocation dimension, BlockPos pos, Optional<Readout> readout) implements ClientboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, AirtightPipeContentsPacket> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, AirtightPipeContentsPacket::dimension, BlockPos.STREAM_CODEC, AirtightPipeContentsPacket::pos, ByteBufCodecs.optional(Readout.STREAM_CODEC), AirtightPipeContentsPacket::readout, AirtightPipeContentsPacket::new);

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        Level level = player.level();
        if (!level.dimension().location().equals(dimension) || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof AirtightPipeBlockEntity pipe)) {
            return;
        }

        pipe.acceptInspection(level.getGameTime(), readout);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_PIPE_CONTENTS;
    }

    record Readout(Component gasName, long amountGu, boolean belowOneGu) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Readout> STREAM_CODEC = StreamCodec.composite(ComponentSerialization.STREAM_CODEC, Readout::gasName, ByteBufCodecs.VAR_LONG, Readout::amountGu, ByteBufCodecs.BOOL, Readout::belowOneGu, Readout::new);
    }
}
