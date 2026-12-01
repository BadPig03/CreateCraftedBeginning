package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.Clone;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.ElytraUpgrade;
import net.ty.createcraftedbeginning.registry.CCBAttachmentTypes;
import net.ty.createcraftedbeginning.registry.CCBParticleTypes;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
public final class AirtightChestplateClientEvents {
    private static @Nullable PendingBoost pending;
    private static int nextRequestId;

    private AirtightChestplateClientEvents() {
    }

    @SubscribeEvent
    public static void onInteractionKeyMappingTriggered(InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !ElytraUpgrade.shouldInterceptBoostInput(player)) {
            return;
        }

        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.getHand() != InteractionHand.MAIN_HAND || !ElytraUpgrade.canRequestBoost(player) || pending != null && pending.player() == player) {
            return;
        }

        float multiplier = ElytraUpgrade.predictSpeedBoost(player);
        int requestId = ++nextRequestId;
        pending = new PendingBoost(player, requestId, multiplier, player.getDeltaMovement());
        if (multiplier > 0) {
            playBoostFeedback(player);
        }
        CatnipServices.NETWORK.sendToServer(new AirtightChestplateElytraBoostPacket(requestId));
    }

    @SubscribeEvent
    public static void onPlayerClone(Clone event) {
        if (pending == null || pending.player() != event.getOldPlayer()) {
            return;
        }

        pending = null;
    }

    @SubscribeEvent
    public static void onLogout(LoggingOut event) {
        pending = null;
    }

    @SubscribeEvent
    public static void onPlayerTick(Post event) {
        Player player = event.getEntity();
        Level level = player.level();
        if (!level.isClientSide) {
            return;
        }

        if (!player.hasData(CCBAttachmentTypes.CHESTPLATE_EXHAUST) || !CCBConfig.client().particles.showChestplateJetpackParticles.get()) {
            return;
        }

        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();
        float bodyYawRadians = -player.yBodyRot * Mth.DEG_TO_RAD;
        float bodyYawSin = Mth.sin(bodyYawRadians);
        float bodyYawCos = Mth.cos(bodyYawRadians);
        double particleYOffset = player.getEyeHeight() * 0.4;
        level.addParticle(CCBParticleTypes.AIRTIGHT_JETPACK.getParticleOptions(), playerX + -0.48 * bodyYawSin - bodyYawCos * 0.24, playerY + particleYOffset, playerZ + -0.48 * bodyYawCos + bodyYawSin * 0.24, 0, -0.24, 0);
        level.addParticle(CCBParticleTypes.AIRTIGHT_JETPACK.getParticleOptions(), playerX + -0.48 * bodyYawSin + bodyYawCos * 0.24, playerY + particleYOffset, playerZ + -0.48 * bodyYawCos - bodyYawSin * 0.24, 0, -0.24, 0);
    }

    static void acceptBoost(LocalPlayer player, AirtightChestplateBoostReplyPacket reply) {
        PendingBoost request = pending;
        if (request == null || request.player() != player || request.id() != reply.requestId()) {
            return;
        }

        pending = null;
        if (request.multiplier() == 0 && reply.multiplier() == 0) {
            return;
        }

        if (request.multiplier() != reply.multiplier() || !request.movement().equals(reply.movement())) {
            player.setDeltaMovement(reply.movement());
            player.hasImpulse = true;
        }
        if (request.multiplier() > 0 || reply.multiplier() <= 0) {
            return;
        }

        playBoostFeedback(player);
    }

    private static void playBoostFeedback(LocalPlayer player) {
        if (CCBConfig.client().particles.showChestplateJetpackParticles.get()) {
            player.level().addParticle(ParticleTypes.GUST_EMITTER_SMALL, player.getX(), player.getY(), player.getZ(), 0, 0, 0);
        }
        Minecraft.getInstance().getSoundManager().play(new EntityBoundSoundInstance(CCBSoundEvents.AIRTIGHT_JETPACK_LAUNCH.getMainEvent(), SoundSource.PLAYERS, 1, 1, player, player.getRandom().nextLong()));
    }

    private record PendingBoost(LocalPlayer player, int id, float multiplier, Vec3 movement) {}
}
