package net.ty.createcraftedbeginning.api.gas.pressure;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.Gas;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GameplayPressureHandlerRegistry<H> {
    private final Map<GameplayPressureProfile, Map<Gas, H>> handlers = new HashMap<>();

    private GameplayPressureHandlerRegistry() {
    }

    public static <H> GameplayPressureHandlerRegistry<H> create() {
        return new GameplayPressureHandlerRegistry<>();
    }

    @Nullable
    public H get(Gas gasType, long sourcePressurePa) {
        return get(gasType, GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    @Nullable
    public H get(Gas gasType, GameplayPressureProfile profile) {
        List<GameplayPressureProfile> orderedProfiles = GameplayPressureProfiles.orderedProfiles();
        int requestedIndex = orderedProfiles.indexOf(profile);
        if (requestedIndex < 0) {
            throw GameplayPressureProfiles.unregisteredProfile(profile);
        }

        for (int i = requestedIndex; i >= 0; i--) {
            H handler = findExact(gasType, orderedProfiles.get(i));
            if (handler == null) {
                continue;
            }

            return handler;
        }

        return null;
    }

    public boolean containsExact(Gas gasType, GameplayPressureProfile profile) {
        GameplayPressureProfiles.requireListedProfile(profile);
        return findExact(gasType, profile) != null;
    }

    public void register(Gas gasType, GameplayPressureProfile profile, H handler) {
        GameplayPressureProfiles.requireListedProfile(profile);
        if (containsExact(gasType, profile)) {
            throw new IllegalStateException("A gameplay pressure handler is already registered for gas '" + gasType + "' and profile '" + profile.id() + "'.");
        }

        handlers.computeIfAbsent(profile, ignored -> new IdentityHashMap<>()).put(gasType, handler);
    }

    /** Replaces only an exact registration; a lower-profile fallback is not a target. */
    public void replaceExact(Gas gasType, GameplayPressureProfile profile, H handler) {
        GameplayPressureProfiles.requireListedProfile(profile);
        Map<Gas, H> profileHandlers = handlers.get(profile);
        if (profileHandlers == null || !profileHandlers.containsKey(gasType)) {
            throw new IllegalStateException("No gameplay pressure handler is registered for gas '" + gasType + "' and profile '" + profile.id() + "'.");
        }

        profileHandlers.put(gasType, handler);
    }

    /** Finds only the requested registration, without applying pressure fallback. */
    @Nullable
    public H findExact(Gas gasType, GameplayPressureProfile profile) {
        GameplayPressureProfiles.requireListedProfile(profile);
        Map<Gas, H> profileHandlers = handlers.get(profile);
        if (profileHandlers == null) {
            return null;
        }

        return profileHandlers.get(gasType);
    }
}
