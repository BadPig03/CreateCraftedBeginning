package net.ty.createcraftedbeginning.mixin.common.accessor;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(LevelChunk.class)
public interface LevelChunkAccessor {
    @Accessor("loaded")
    boolean ccb$isLoaded();
}
