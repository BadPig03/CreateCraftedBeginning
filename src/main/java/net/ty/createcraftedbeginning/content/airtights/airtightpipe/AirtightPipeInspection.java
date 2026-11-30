package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPipeInspection {
    private static final int REQUEST_INTERVAL = 10;
    private static final int RESPONSE_LIFETIME = 40;

    private Optional<Readout> readout = Optional.empty();
    private long nextRequestTick;
    private long expiresAt;

    Optional<Readout> read(Level level, BlockPos pos) {
        long now = level.getGameTime();
        if (now >= nextRequestTick) {
            nextRequestTick = now + REQUEST_INTERVAL;
            CatnipServices.NETWORK.sendToServer(new AirtightPipeContentsRequest(level.dimension().location(), pos));
        }

        if (now >= expiresAt) {
            return Optional.empty();
        }

        return readout;
    }

    void accept(long now, Optional<Readout> readout) {
        this.readout = readout;
        expiresAt = now + RESPONSE_LIFETIME;
    }
}
