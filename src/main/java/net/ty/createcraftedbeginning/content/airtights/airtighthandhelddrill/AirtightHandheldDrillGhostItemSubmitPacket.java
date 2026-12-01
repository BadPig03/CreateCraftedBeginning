package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightHandheldDrillGhostItemSubmitPacket(int containerId, ItemStack item) implements ServerboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, AirtightHandheldDrillGhostItemSubmitPacket> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, AirtightHandheldDrillGhostItemSubmitPacket::containerId, ItemStack.OPTIONAL_STREAM_CODEC, AirtightHandheldDrillGhostItemSubmitPacket::item, AirtightHandheldDrillGhostItemSubmitPacket::new);

    @Override
    public void handle(ServerPlayer player) {
        if (!(player.containerMenu instanceof AirtightHandheldDrillMenu menu) || menu.containerId != containerId || !menu.stillValid(player)) {
            return;
        }

        Slot filter = menu.getFilterSlot();
        if (!item.isEmpty() && !filter.mayPlace(item)) {
            return;
        }

        filter.set(item);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_HANDHELD_DRILL_GHOST_ITEM_SUBMIT;
    }
}
