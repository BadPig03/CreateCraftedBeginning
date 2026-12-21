package net.ty.createcraftedbeginning.content.airtights.gascanister;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.registry.CCBPackets;
import org.jetbrains.annotations.Contract;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasCanisterOverlayPacket(Source primary, Optional<Source> additionalEquipment) implements ClientboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, GasCanisterOverlayPacket> STREAM_CODEC = StreamCodec.composite(Source.STREAM_CODEC, GasCanisterOverlayPacket::primary, ByteBufCodecs.optional(Source.STREAM_CODEC), GasCanisterOverlayPacket::additionalEquipment, GasCanisterOverlayPacket::new);

    @Override
    public void handle(LocalPlayer player) {
        CanisterContainerClients.updateDisplayedGasState(this);
    }

    @Contract(pure = true)
    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.GAS_CANISTER_OVERLAY;
    }

    public record Source(GasStack content, long maxAmount, long pressurePa, int packType, boolean creative) {
        public static final int SINGLE_CANISTER = -1;
        static final int CREATIVE_CANISTER = -2;
        static final Source EMPTY = new Source(GasStack.EMPTY, -1, 0, SINGLE_CANISTER, false);
        private static final StreamCodec<RegistryFriendlyByteBuf, Source> STREAM_CODEC = StreamCodec.composite(GasStack.OPTIONAL_STREAM_CODEC, Source::content, ByteBufCodecs.VAR_LONG, Source::maxAmount, ByteBufCodecs.VAR_LONG, Source::pressurePa, ByteBufCodecs.VAR_INT, Source::packType, ByteBufCodecs.BOOL, Source::creative, Source::new);

        public Source {
            content = content.copy();
        }

        @Override
        public GasStack content() {
            return content.copy();
        }
    }
}
