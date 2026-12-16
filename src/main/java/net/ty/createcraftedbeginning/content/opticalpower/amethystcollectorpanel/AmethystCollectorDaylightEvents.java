package net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBAttachmentTypes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class AmethystCollectorDaylightEvents {
    private AmethystCollectorDaylightEvents() {
    }

    @SubscribeEvent
    private static void onPlayerLoggedIn(PlayerLoggedInEvent event) {
        syncPlayer(event.getEntity());
    }

    @SubscribeEvent
    private static void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
        syncPlayer(event.getEntity());
    }

    @SubscribeEvent
    private static void onPlayerRespawn(PlayerRespawnEvent event) {
        syncPlayer(event.getEntity());
    }

    @SubscribeEvent
    private static void onLevelTick(Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.players().isEmpty()) {
            return;
        }

        syncDaylight(level, null);
    }

    private static void syncPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        syncDaylight(serverPlayer.serverLevel(), serverPlayer);
    }

    private static void syncDaylight(ServerLevel level, @Nullable ServerPlayer joining) {
        boolean sufficient = AmethystCollectorPanelPower.hasSufficientDaylight(level);
        Boolean previous = level.getExistingDataOrNull(CCBAttachmentTypes.COLLECTOR_DAYLIGHT);
        boolean changed = previous == null || previous != sufficient;
        if (!changed && joining == null) {
            return;
        }

        AmethystCollectorDaylightPacket packet = new AmethystCollectorDaylightPacket(level.dimension().location(), sufficient);
        if (joining != null) {
            CatnipServices.NETWORK.sendToClient(joining, packet);
        }
        if (!changed) {
            return;
        }

        level.setData(CCBAttachmentTypes.COLLECTOR_DAYLIGHT, sufficient);
        for (ServerPlayer player : level.players()) {
            if (player == joining) {
                continue;
            }

            CatnipServices.NETWORK.sendToClient(player, packet);
        }
    }
}
