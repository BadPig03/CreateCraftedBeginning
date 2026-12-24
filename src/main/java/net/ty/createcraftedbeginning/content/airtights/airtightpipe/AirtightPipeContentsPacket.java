package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightPipeContentsPacket(ResourceLocation dimension, BlockPos pos, BlockState state, List<Readout> readouts, Optional<Long> combinedGu) implements ClientboundPacketPayload {
    private static final int MAX_READOUTS = 2;
    public static final StreamCodec<RegistryFriendlyByteBuf, AirtightPipeContentsPacket> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, AirtightPipeContentsPacket::dimension, BlockPos.STREAM_CODEC, AirtightPipeContentsPacket::pos, ByteBufCodecs.VAR_INT.map(Block::stateById, Block::getId), AirtightPipeContentsPacket::state, Readout.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_READOUTS)), AirtightPipeContentsPacket::readouts, ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs::optional), AirtightPipeContentsPacket::combinedGu, AirtightPipeContentsPacket::new);

    @Override
    @OnlyIn(Dist.CLIENT)
    public void handle(LocalPlayer player) {
        Level level = player.level();
        if (!level.dimension().location().equals(dimension) || !level.isLoaded(pos) || level.getBlockState(pos) != state) {
            return;
        }

        if (!(level.getBlockEntity(pos) instanceof SmartBlockEntity pipe) || !(pipe.getBehaviour(GasTransportBehaviour.TYPE) instanceof PassivePipeTransportBehaviour transport)) {
            return;
        }

        transport.inspection().accept(level.getGameTime(), this);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_PIPE_CONTENTS;
    }

    public record Readout(Component gasName, long amountGu, boolean belowOneGu, int tint) {
        private static final StreamCodec<RegistryFriendlyByteBuf, Readout> STREAM_CODEC = StreamCodec.composite(ComponentSerialization.STREAM_CODEC, Readout::gasName, ByteBufCodecs.VAR_LONG, Readout::amountGu, ByteBufCodecs.BOOL, Readout::belowOneGu, ByteBufCodecs.INT, Readout::tint, Readout::new);

        public boolean isEmpty() {
            return amountGu == 0 && !belowOneGu;
        }
    }
}
