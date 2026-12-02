package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags.Items;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.IdentityHashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class AmethystMirrorAimSelection {
    private static final Map<ServerPlayer, AmethystMirrorBlockEntity> SELECTED = new IdentityHashMap<>();

    private AmethystMirrorAimSelection() {
    }

    static void begin(ServerPlayer player, BlockPos pos, Vec3 point) {
        end(player);
        ServerLevel level = player.serverLevel();
        if (!(point.distanceToSqr(Vec3.atCenterOf(pos)) <= 1) || !player.canInteractWithBlock(pos, 1) || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof AmethystMirrorBlockEntity mirror) || !isActive(player, mirror)) {
            return;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 end = point.add(point.subtract(eye).normalize().scale(AmethystMirrorGeometry.HIT_TOLERANCE));
        BlockHitResult source = AmethystMirrorTargeting.clipLoaded(level, player, eye, end);
        if (source == null || source.getType() != Type.BLOCK || !source.getBlockPos().equals(pos)) {
            return;
        }

        double reach = player.blockInteractionRange() + AmethystMirrorGeometry.HIT_TOLERANCE;
        if (eye.distanceToSqr(source.getLocation()) > reach * reach) {
            return;
        }

        SELECTED.put(player, mirror);
    }

    static @Nullable AmethystMirrorBlockEntity selected(ServerPlayer player) {
        AmethystMirrorBlockEntity mirror = SELECTED.get(player);
        if (mirror != null && !isActive(player, mirror)) {
            end(player);
            return null;
        }

        return mirror;
    }

    static void end(ServerPlayer player) {
        SELECTED.remove(player);
    }

    private static boolean isActive(ServerPlayer player, AmethystMirrorBlockEntity mirror) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = mirror.getBlockPos();
        return player.isAlive() && !player.isSpectator() && player.mayBuild() && (player.getMainHandItem().is(Items.TOOLS_WRENCH) || player.getOffhandItem().is(Items.TOOLS_WRENCH)) && mirror.getLevel() == level && !mirror.isRemoved() && AmethystMirrorTargeting.isWithinAimRange(player, pos) && level.isLoaded(pos) && level.getBlockEntity(pos) == mirror && level.mayInteract(player, pos);
    }

    @SubscribeEvent
    private static void onPlayerTick(Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        selected(player);
    }

    @SubscribeEvent
    private static void onLogout(PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        end(player);
    }

    @SubscribeEvent
    private static void onServerStopped(ServerStoppedEvent event) {
        SELECTED.clear();
    }
}
