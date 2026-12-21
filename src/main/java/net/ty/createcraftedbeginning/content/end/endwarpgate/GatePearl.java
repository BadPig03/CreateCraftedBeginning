package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBParticleTypes;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GatePearl {
    private GatePearl() {
    }

    static boolean accepts(ThrownEnderpearl pearl) {
        return pearl.getOwner() instanceof Player player && canActivate(pearl, player);
    }

    static void hit(ServerLevel level, BlockHitResult hit, ThrownEnderpearl pearl) {
        if (!(pearl.getOwner() instanceof ServerPlayer player) || !canActivate(pearl, player)) {
            return;
        }

        GateResult result = GateNetwork.activate(level, hit, player);
        if (result == GateResult.INVALID) {
            return;
        }

        pearl.discard();
        if (result != GateResult.SUCCESS) {
            player.displayClientMessage(result.message(), false);
            return;
        }

        Vec3 impact = hit.getLocation();
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.75f, 1.0f);
        level.sendParticles(CCBParticleTypes.END_WARP_GATE_OPENING.getParticleOptions(), impact.x, impact.y, impact.z, 36, 0.2, 0.2, 0.2, 0.6);
    }

    private static boolean canActivate(ThrownEnderpearl pearl, Player player) {
        return !pearl.isRemoved() && !player.isFakePlayer() && (pearl.level().isClientSide || player instanceof ServerPlayer);
    }
}
