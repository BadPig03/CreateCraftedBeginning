package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.particles.BellowsAirParticleType.BellowsAirOptions;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BellowsAirflow {
    private BellowsAirflow() {
    }

    static void emit(Level level, BlockPos pos, FanProcessingType type, double before, double after) {
        Vec3 workpiece = Vec3.atCenterOf(pos.below(2));
        type.spawnProcessingParticles(level, workpiece);
        if (!BellowsStroke.isExhaling(before, after) || level.random.nextFloat() >= AllConfigs.client().fanParticleDensity.get()) {
            return;
        }

        double x = (level.random.nextFloat() - 0.5) * 0.375;
        double z = (level.random.nextFloat() - 0.5) * 0.375;
        level.addParticle(new BellowsAirOptions(type), workpiece.x + x, pos.getY() - 0.5625, workpiece.z + z, x * 0.5, -0.5625, z * 0.5);
    }
}
