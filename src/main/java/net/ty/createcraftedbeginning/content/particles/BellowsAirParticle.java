package net.ty.createcraftedbeginning.content.particles;

import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType.AirFlowParticleAccess;
import com.simibubi.create.foundation.particle.AirParticle;
import com.simibubi.create.foundation.particle.AirParticleData;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleOptions;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.content.particles.BellowsAirParticleType.BellowsAirOptions;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public final class BellowsAirParticle extends AirParticle implements AirFlowParticleAccess {
    private static final AirParticleData JET = new AirParticleData(1, 0.1F);
    private final FanProcessingType processingType;

    private BellowsAirParticle(ClientLevel level, FanProcessingType processingType, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, JET, x, y, z, dx, dy, dz, sprites);
        this.processingType = processingType;
        applyFanAppearance();
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) {
            return;
        }

        applyFanAppearance();
    }

    @Override
    public void setAlpha(float alpha) {
        super.setAlpha(alpha);
    }

    @Override
    public void spawnExtraParticle(ParticleOptions options, float speedMultiplier) {
        level.addParticle(options, x, y, z, xd * speedMultiplier, yd * speedMultiplier, zd * speedMultiplier);
    }

    private void applyFanAppearance() {
        processingType.morphAirFlow(this, random);
        setSprite(sprites.get(random.nextInt(3), 8));
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<BellowsAirOptions> {
        @Override
        public Particle createParticle(BellowsAirOptions options, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new BellowsAirParticle(level, options.processingType(), x, y, z, dx, dy, dz, sprites);
        }
    }
}
