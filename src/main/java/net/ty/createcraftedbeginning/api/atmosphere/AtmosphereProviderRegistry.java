package net.ty.createcraftedbeginning.api.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.Gas;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Uses the first valid answer for each atmospheric property. Higher priorities are queried first;
 * ties are broken by the full provider ID in ascending lexicographic order.
 * If a provider throws a {@link RuntimeException} or returns a negative pressure, the registry
 * skips that answer for the current query and continues with the next provider.
 *
 * @see net.ty.createcraftedbeginning.api.events.RegisterAtmosphereProvidersEvent
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AtmosphereProviderRegistry {
    public static final int DEFAULT_PRIORITY = 0;

    private static final Set<FailureKey> FAILED_PROVIDER_QUERIES = new HashSet<>();
    private static volatile AtmosphereProviderChain providers = AtmosphereProviderChain.empty();

    private AtmosphereProviderRegistry() {
    }

    /** Registers a provider at the default priority ({@value #DEFAULT_PRIORITY}). */
    public static void register(ResourceLocation id, AtmosphereProvider provider) {
        register(id, DEFAULT_PRIORITY, provider);
    }

    /**
     * Registers a provider with the given priority.
     *
     * @throws IllegalStateException if the provider ID is already registered
     */
    public static synchronized void register(ResourceLocation id, int priority, AtmosphereProvider provider) {
        providers = providers.withProvider(id, priority, provider);
    }

    /** Returns the first reported composition, or {@code null} if no provider supplies one. */
    public static @Nullable Gas resolveComposition(Level level, BlockPos pos) {
        return providers.resolveComposition(level, pos, AtmosphereProviderRegistry::reportFailureOnce);
    }

    /**
     * Returns the first valid pressure without applying the engineering pressure limit,
     * or {@link OptionalLong#empty()} if no provider supplies one.
     */
    public static OptionalLong resolvePressurePa(Level level, BlockPos pos) {
        return providers.resolvePressurePa(level, pos, AtmosphereProviderRegistry::reportFailureOnce);
    }

    private static synchronized void reportFailureOnce(ResourceLocation id, Level level, String queryType, RuntimeException exception) {
        if (!FAILED_PROVIDER_QUERIES.add(new FailureKey(id, queryType))) {
            return;
        }

        CCBAPI.LOGGER.error("Atmosphere provider '{}' failed while resolving {} in dimension '{}'; ignoring that claim and continuing with lower-priority providers.", id, queryType, level.dimension().location(), exception);
    }

    private record FailureKey(ResourceLocation id, String queryType) {}
}
