package net.ty.createcraftedbeginning.content.airtights.airtightcannon;

import com.simibubi.create.content.equipment.zapper.ShootGadgetPacket;
import com.simibubi.create.content.equipment.zapper.ShootableGadgetRenderHandler;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecs;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.registry.CCBPackets;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightCannonPacket extends ShootGadgetPacket {
    public static final StreamCodec<RegistryFriendlyByteBuf, AirtightCannonPacket> STREAM_CODEC = StreamCodec.composite(CatnipStreamCodecs.VEC3, packet -> packet.location, CatnipStreamCodecs.HAND, packet -> packet.hand, ByteBufCodecs.BOOL, packet -> packet.self, AirtightCannonPacket::new);

    AirtightCannonPacket(Vec3 location, InteractionHand hand, boolean isSelf) {
        super(location, hand, isSelf);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected void handleAdditional() {
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected ShootableGadgetRenderHandler getHandler() {
        return AirtightCannonRenderHandler.INSTANCE;
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCBPackets.AIRTIGHT_CANNON;
    }
}
