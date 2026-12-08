package net.ty.createcraftedbeginning.api.gasreleasehandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureHandlerRegistry;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfile;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasReleaseHandlers {
    private static final GasReleaseHandler DEFAULT_HANDLER = new GasReleaseHandler() {};
    private static final GameplayPressureHandlerRegistry<GasReleaseHandler> HANDLERS = GameplayPressureHandlerRegistry.create();
    private static volatile OutlineSender outlineSender = (level, sourcePos, direction, area, color, amount, continuous) -> {};

    private GasReleaseHandlers() {
    }

    public static GasReleaseHandler resolve(GasStack gasStack, long sourcePressurePa) throws IllegalArgumentException {
        return resolve(gasStack.getGasType(), GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    public static GasReleaseHandler resolve(GasStack gasStack, GameplayPressureProfile profile) throws IllegalArgumentException {
        return resolve(gasStack.getGasType(), profile);
    }

    public static GasReleaseHandler resolve(Gas gasType, long sourcePressurePa) throws IllegalArgumentException {
        return resolve(gasType, GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    /**
     * Looks up this gas at the requested profile, then at successively lower profiles. If none has a
     * registration, the gas is still released but the default handler applies no additional effect.
     *
     * @throws IllegalArgumentException if the gas is empty or the profile is not registered
     */
    public static GasReleaseHandler resolve(Gas gasType, GameplayPressureProfile profile) throws IllegalArgumentException {
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Gas release handler resolution requires a non-empty gas.");
        }

        GasReleaseHandler releaseHandler = HANDLERS.get(gasType, profile);
        if (releaseHandler == null) {
            return DEFAULT_HANDLER;
        }

        return releaseHandler;
    }

    /** Registers a handler for one gas and profile. A duplicate logs an error and leaves the existing handler in place. */
    public static void register(ResourceLocation location, GameplayPressureProfile profile, GasReleaseHandler handler) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            CCBAPI.LOGGER.error("Failed to register gas release handler: gas '{}' does not exist.", location);
            return;
        }

        if (HANDLERS.containsExact(gasType, profile)) {
            CCBAPI.LOGGER.error("Failed to register gas release handler for gas '{}' and gameplay pressure profile '{}': a handler is already registered.", location, profile.id());
            return;
        }

        HANDLERS.register(gasType, profile, handler);
    }

    /** Replaces the single outline sender used for all gases and pressure profiles. */
    public static void registerOutlineSender(OutlineSender sender) {
        outlineSender = sender;
    }

    public static void showOutline(Level level, BlockPos sourcePos, Optional<Direction> direction, GasReleaseArea area, int color, long amount, boolean continuous) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        outlineSender.send(serverLevel, sourcePos, direction, area, color, amount, continuous);
    }

    @FunctionalInterface
    public interface OutlineSender {
        void send(ServerLevel level, BlockPos sourcePos, Optional<Direction> direction, GasReleaseArea area, int color, long amount, boolean continuous);
    }
}
