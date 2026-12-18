package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MagmaCubeBurnerEffects {
    private MagmaCubeBurnerEffects() {
    }

    static void spawnParticles(Level level, BlockPos pos, HeatLevel heat, Vec3 sectionOffset) {
        RandomSource random = level.getRandom();
        boolean unlit = heat == HeatLevel.SMOULDERING;
        if (heat == HeatLevel.NONE || random.nextInt(unlit ? 8 : 4) != 0) {
            return;
        }

        BlockPos above = pos.above();
        boolean open = level.getBlockState(above).getCollisionShape(level, above).isEmpty();
        if (unlit && !open && random.nextInt(4) != 0) {
            return;
        }

        Direction side = Plane.HORIZONTAL.getRandomDirection(random);
        double radius = (open ? 0.25 : 0.5) + random.nextDouble() * 0.125;
        double offset = (random.nextDouble() - 0.5) * 0.625;
        double x = pos.getX() + 0.5 + side.getStepX() * radius + side.getStepZ() * offset;
        double y = pos.getY() + (unlit && !open ? 0.75 : 0.875) + random.nextDouble() * 0.125;
        double z = pos.getZ() + 0.5 + side.getStepZ() * radius - side.getStepX() * offset;
        double speed = open ? 0.0625 : random.nextDouble() * 0.0125;
        level.addParticle(particle(heat), x + sectionOffset.x, y + sectionOffset.y, z + sectionOffset.z, 0, speed, 0);
    }

    static void spawnParticleBurst(Level level, BlockPos pos, HeatLevel heat, Vec3 sectionOffset) {
        Vec3 center = Vec3.atCenterOf(pos).add(sectionOffset);
        RandomSource random = level.getRandom();
        SimpleParticleType type = particle(heat);
        for (int i = 0; i < 20; i++) {
            Vec3 direction = VecHelper.offsetRandomly(Vec3.ZERO, random, 0.5F).multiply(1, 0.25, 1).normalize();
            Vec3 origin = center.add(direction.scale(0.5 + random.nextDouble() * 0.125)).add(0, 0.125, 0);
            Vec3 velocity = direction.scale(0.03125);
            level.addParticle(type, origin.x, origin.y, origin.z, velocity.x, velocity.y, velocity.z);
        }
    }

    static void playEffects(ServerLevel level, BlockPos pos, HeatLevel heat) {
        boolean unlit = heat == HeatLevel.SMOULDERING;
        level.playSound(null, pos, unlit ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.35F, heat == HeatLevel.SEETHING ? 1.35F : 1);
        level.blockEvent(pos, CCBBlocks.MAGMA_CUBE_BURNER.get(), MagmaCubeBurnerBlock.EVENT_BURNING_BURST, heat.ordinal());
    }

    private static SimpleParticleType particle(HeatLevel heat) {
        return switch (heat) {
            case SMOULDERING -> ParticleTypes.SMOKE;
            case SEETHING -> ParticleTypes.SOUL_FIRE_FLAME;
            default -> ParticleTypes.FLAME;
        };
    }
}
