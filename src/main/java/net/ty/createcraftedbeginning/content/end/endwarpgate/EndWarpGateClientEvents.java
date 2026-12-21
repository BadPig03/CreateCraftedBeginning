package net.ty.createcraftedbeginning.content.end.endwarpgate;

import com.simibubi.create.content.trains.CubeParticleData;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.particles.EndWarpGateOpeningParticle;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class EndWarpGateClientEvents {
    private static final int MAX_CLOSING_PARTICLES = 128;

    private EndWarpGateClientEvents() {
    }

    static void scatter(Level level, Vec3 center, BlockPos span) {
        boolean alongX = span.getX() != 0;
        int width = (alongX ? span.getX() : span.getZ()) + 1;
        int height = span.getY() + 1;
        int count = Math.min(MAX_CLOSING_PARTICLES, 4 * width * height);
        RandomSource random = level.random;
        int color = EndWarpGateOpeningParticle.COLOR;
        for (int i = 0; i < count; i++) {
            double u = random.nextDouble() - 0.5;
            double v = random.nextDouble() - 0.5;
            double speed = 0.08 + random.nextDouble() * 0.12;
            double normal = (random.nextDouble() - 0.5) * 0.28;
            float brightness = (0.5f + random.nextFloat() * 0.5f) / 255.0f;
            float size = 0.035f + random.nextFloat() * 0.05f;
            CubeParticleData particle = new CubeParticleData(ARGB32.red(color) * brightness, ARGB32.green(color) * brightness, ARGB32.blue(color) * brightness, size, 18, false);
            if (alongX) {
                level.addParticle(particle, center.x + u * width, center.y + v * height, center.z, u * speed, v * speed, normal);
                continue;
            }

            level.addParticle(particle, center.x, center.y + v * height, center.z + u * width, normal, v * speed, u * speed);
        }
    }

    @SubscribeEvent
    private static void onPearlImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownEnderpearl pearl) || !pearl.level().isClientSide || !(event.getRayTraceResult() instanceof BlockHitResult hit)) {
            return;
        }

        BlockState state = pearl.level().getBlockState(hit.getBlockPos());
        if (!CCBBlocks.INACTIVE_END_WARP_GATE.has(state) || state.getValue(InactiveEndWarpGateBlock.BLOCKED) || !GatePearl.accepts(pearl)) {
            return;
        }

        event.setCanceled(true);
        pearl.discard();
    }
}
