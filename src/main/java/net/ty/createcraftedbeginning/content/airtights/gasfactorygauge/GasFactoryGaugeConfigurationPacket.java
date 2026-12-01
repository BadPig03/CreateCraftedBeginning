package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConfigurationPacket;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.ty.createcraftedbeginning.mixin.common.accessor.FactoryPanelConfigurationPacketAccessor;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasFactoryGaugeConfigurationPacket(UUID configurationId, FactoryPanelConfigurationPacket settings) implements ServerboundPacketPayload {
    public static final StreamCodec<RegistryFriendlyByteBuf, GasFactoryGaugeConfigurationPacket> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, GasFactoryGaugeConfigurationPacket::configurationId, FactoryPanelConfigurationPacket.STREAM_CODEC, GasFactoryGaugeConfigurationPacket::settings, GasFactoryGaugeConfigurationPacket::new);

    @Override
    public void handle(ServerPlayer player) {
        FactoryPanelPosition position = ((FactoryPanelConfigurationPacketAccessor) settings).ccb$getPosition();
        if (!(FactoryPanelBehaviour.at(player.level(), position) instanceof GasFactoryGaugeBehaviour gauge) || !configurationId.equals(gauge.getConfigurationId())) {
            return;
        }

        settings.handle(player);
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.GAS_FACTORY_GAUGE_CONFIGURATION;
    }
}
