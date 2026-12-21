package net.ty.createcraftedbeginning.client;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.ty.createcraftedbeginning.content.particles.AirtightJetpackParticle;
import net.ty.createcraftedbeginning.content.particles.AmethystSoundSuppressorRippleParticle;
import net.ty.createcraftedbeginning.content.particles.AmethystSoundSuppressorRippleParticleType;
import net.ty.createcraftedbeginning.content.particles.BellowsAirParticle;
import net.ty.createcraftedbeginning.content.particles.BellowsAirParticleType;
import net.ty.createcraftedbeginning.content.particles.BreezeCloudParticle;
import net.ty.createcraftedbeginning.content.particles.BreezeCloudParticle.ColoredProvider;
import net.ty.createcraftedbeginning.content.particles.BubbleWithoutWaterParticle.Provider;
import net.ty.createcraftedbeginning.content.particles.ColoredBreezeCloudParticleType;
import net.ty.createcraftedbeginning.content.particles.EndWarpGateOpeningParticle;
import net.ty.createcraftedbeginning.registry.CCBParticleTypes;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public final class CCBParticleProviders {
    private CCBParticleProviders() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet((SimpleParticleType) CCBParticleTypes.AIRTIGHT_JETPACK.get(), AirtightJetpackParticle.Provider::new);
        event.registerSpriteSet((SimpleParticleType) CCBParticleTypes.BREEZE_CLOUD.get(), BreezeCloudParticle.Provider::new);
        event.registerSpriteSet((ColoredBreezeCloudParticleType) CCBParticleTypes.COLORED_BREEZE_CLOUD.get(), ColoredProvider::new);
        event.registerSpriteSet((SimpleParticleType) CCBParticleTypes.BUBBLE_WITHOUT_WATER.get(), Provider::new);
        event.registerSpriteSet((AmethystSoundSuppressorRippleParticleType) CCBParticleTypes.AMETHYST_SOUND_SUPPRESSOR_RIPPLE.get(), AmethystSoundSuppressorRippleParticle.Provider::new);
        event.registerSpriteSet((BellowsAirParticleType) CCBParticleTypes.BELLOWS_AIR.get(), BellowsAirParticle.Provider::new);
        event.registerSpriteSet((SimpleParticleType) CCBParticleTypes.END_WARP_GATE_OPENING.get(), EndWarpGateOpeningParticle.Provider::new);
    }
}
