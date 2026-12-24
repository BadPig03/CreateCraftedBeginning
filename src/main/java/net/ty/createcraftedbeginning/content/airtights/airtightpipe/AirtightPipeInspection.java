package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPipeInspection {
    private static final int REQUEST_INTERVAL = 10;
    private static final int RESPONSE_LIFETIME = 40;

    private @Nullable AirtightPipeContentsPacket response;
    private long nextRequestTick;
    private long expiresAt;

    @Nullable AirtightPipeContentsPacket read(Level level, BlockPos pos, BlockState state) {
        long now = level.getGameTime();
        if (now >= nextRequestTick) {
            nextRequestTick = now + REQUEST_INTERVAL;
            CatnipServices.NETWORK.sendToServer(new AirtightPipeContentsRequest(level.dimension().location(), pos));
        }

        if (response != null && (response.state() != state || now >= expiresAt)) {
            response = null;
        }

        return response;
    }

    void accept(long now, AirtightPipeContentsPacket packet) {
        response = packet;
        expiresAt = now + RESPONSE_LIFETIME;
    }
}
