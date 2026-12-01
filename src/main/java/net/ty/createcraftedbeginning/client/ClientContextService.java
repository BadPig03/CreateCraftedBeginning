package net.ty.createcraftedbeginning.client;

import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.platform.client.ClientContextBridge.Service;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public final class ClientContextService implements Service {
    @Override
    public @Nullable Player getClientPlayer() {
        return Minecraft.getInstance().player;
    }

    @Override
    public @Nullable GameType getGameMode(Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        if (player == minecraft.player && minecraft.gameMode != null) {
            return minecraft.gameMode.getPlayerMode();
        }

        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null) {
            return null;
        }

        PlayerInfo info = connection.getPlayerInfo(player.getUUID());
        if (info == null) {
            return null;
        }

        return info.getGameMode();
    }

    @Override
    public boolean isOverstressedTooltipEnabled() {
        return AllConfigs.client().enableOverstressedTooltip.get();
    }

    @Override
    public int getMaxItemStackDisplay() {
        return CCBConfig.client().overlays.maxGoggleItemStacks.get();
    }

    @Override
    public float getFilterItemRenderDistance() {
        return AllConfigs.client().filterItemRenderDistance.getF();
    }
}
