package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(value = Dist.CLIENT, modid = CCBAPI.MOD_ID)
final class AirtightArmClickClient {
    private static @Nullable LocalPlayer owner;

    private AirtightArmClickClient() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    private static void onInput(InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !AirtightArmPower.isHoldingArms(player)) {
            return;
        }

        owner = player;
        CatnipServices.NETWORK.sendToServer(new AirtightArmClickPacket(true));
    }

    @SubscribeEvent
    private static void onTick(Post event) {
        if (owner == null) {
            return;
        }

        LocalPlayer previous = owner;
        owner = null;
        if (Minecraft.getInstance().player != previous) {
            return;
        }

        CatnipServices.NETWORK.sendToServer(new AirtightArmClickPacket(false));
    }

    @SubscribeEvent
    private static void onLogout(LoggingOut event) {
        owner = null;
    }
}
