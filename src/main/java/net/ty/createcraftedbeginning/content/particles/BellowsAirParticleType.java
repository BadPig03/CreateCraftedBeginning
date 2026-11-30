package net.ty.createcraftedbeginning.content.particles;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.ty.createcraftedbeginning.content.particles.BellowsAirParticleType.BellowsAirOptions;
import net.ty.createcraftedbeginning.registry.CCBParticleTypes;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BellowsAirParticleType extends ParticleType<BellowsAirOptions> {
    public BellowsAirParticleType() {
        super(false);
    }

    @Override
    public MapCodec<BellowsAirOptions> codec() {
        return BellowsAirOptions.CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BellowsAirOptions> streamCodec() {
        return BellowsAirOptions.STREAM_CODEC;
    }

    public record BellowsAirOptions(FanProcessingType processingType) implements ParticleOptions {
        private static final MapCodec<BellowsAirOptions> CODEC = CreateBuiltInRegistries.FAN_PROCESSING_TYPE.byNameCodec().fieldOf("processing_type").xmap(BellowsAirOptions::new, BellowsAirOptions::processingType);
        private static final StreamCodec<RegistryFriendlyByteBuf, BellowsAirOptions> STREAM_CODEC = ByteBufCodecs.registry(CreateRegistries.FAN_PROCESSING_TYPE).map(BellowsAirOptions::new, BellowsAirOptions::processingType);

        @Override
        public ParticleType<?> getType() {
            return CCBParticleTypes.BELLOWS_AIR.get();
        }
    }
}
