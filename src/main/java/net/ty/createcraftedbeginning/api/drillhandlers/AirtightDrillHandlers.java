package net.ty.createcraftedbeginning.api.drillhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureHandlerRegistry;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfile;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightDrillHandlers {
    private static final GameplayPressureHandlerRegistry<AirtightDrillHandler> HANDLERS = GameplayPressureHandlerRegistry.create();

    private AirtightDrillHandlers() {
    }

    /**
     * Uses the {@link GameplayPressureProfiles#NORMAL} profile regardless of supply pressure.
     * For a pressure-dependent lookup, use {@link #resolve(Gas, long)}.
     */
    public static AirtightDrillHandler resolveForEquipment(Gas gasType) {
        return resolve(gasType, GameplayPressureProfiles.NORMAL);
    }

    public static AirtightDrillHandler resolve(GasStack gasStack, long sourcePressurePa) throws IllegalArgumentException {
        return resolve(gasStack.getGasType(), GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    public static AirtightDrillHandler resolve(GasStack gasStack, GameplayPressureProfile profile) throws IllegalArgumentException {
        return resolve(gasStack.getGasType(), profile);
    }

    public static AirtightDrillHandler resolve(Gas gasType, long sourcePressurePa) throws IllegalArgumentException {
        return resolve(gasType, GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    /**
     * Looks up this gas at the requested profile, then at successively lower profiles.
     * Returns {@link DefaultDrillHandler#INSTANCE} if none has a registration for this gas.
     *
     * @throws IllegalArgumentException if the gas is empty or the profile is not registered
     */
    public static AirtightDrillHandler resolve(Gas gasType, GameplayPressureProfile profile) throws IllegalArgumentException {
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Airtight drill handler resolution requires a non-empty gas.");
        }

        AirtightDrillHandler drillHandler = HANDLERS.get(gasType, profile);
        if (drillHandler == null) {
            return DefaultDrillHandler.INSTANCE;
        }

        return drillHandler;
    }

    public static void register(ResourceLocation location, GameplayPressureProfile profile, int damage, double consumption) {
        register(location, profile, createHandler(damage, consumption));
    }

    /**
     * Registers the handler for one gas and profile. A duplicate is logged without replacing the existing
     * registration. Use {@link #modify} to update its numeric values.
     */
    public static void register(ResourceLocation location, GameplayPressureProfile profile, AirtightDrillHandler handler) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            CCBAPI.LOGGER.error("Failed to register airtight drill handler: gas '{}' does not exist.", location);
            return;
        }

        if (HANDLERS.containsExact(gasType, profile)) {
            CCBAPI.LOGGER.error("Failed to register airtight drill handler for gas '{}' and gameplay pressure profile '{}': a handler is already registered.", location, profile.id());
            return;
        }

        if (!validateHandler(location, handler, "register")) {
            return;
        }

        HANDLERS.register(gasType, profile, handler);
    }

    /**
     * Updates only an exact registration, never a lower-profile fallback. If the combined handler returns
     * an invalid damage bonus or consumption multiplier, the error is logged and the original stays registered.
     *
     * @throws IllegalArgumentException if the gas is unknown or empty, the profile is unregistered,
     *                                  or the handler overrides the full tooltip rather than the additional-lines hook
     * @throws IllegalStateException if the gas has no registration at the specified profile
     */
    public static void modify(ResourceLocation location, GameplayPressureProfile profile, AirtightDrillHandlerPatch patch) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Gas '" + location + "' does not exist.");
        }

        AirtightDrillHandler original = HANDLERS.findExact(gasType, profile);
        if (original == null) {
            throw new IllegalStateException("No airtight drill handler is registered for gas '" + location + "' and gameplay pressure profile '" + profile.id() + "'.");
        }

        AirtightDrillHandler modified = patch.applyTo(original);
        if (!validateHandler(location, modified, "modify")) {
            return;
        }

        HANDLERS.replaceExact(gasType, profile, modified);
    }

    private static boolean validateHandler(ResourceLocation location, AirtightDrillHandler handler, String operation) {
        int damageAddition = handler.getDamageAddition();
        if (!AirtightDrillHandler.isValidDamageBonus(damageAddition)) {
            CCBAPI.LOGGER.error("Failed to {} airtight drill handler for gas '{}': damage bonus must be in [0, {}], got {}.", operation, location, AirtightDrillHandler.MAX_DAMAGE_BONUS, damageAddition);
            return false;
        }

        double consumptionMultiplier = handler.getConsumptionMultiplier();
        if (!GasConsumptionMath.isNonNegativeFinite(consumptionMultiplier)) {
            CCBAPI.LOGGER.error("Failed to {} airtight drill handler for gas '{}': consumption multiplier must be finite and non-negative, got {}.", operation, location, consumptionMultiplier);
            return false;
        }

        return true;
    }

    private static AirtightDrillHandler createHandler(int damage, double consumption) {
        return new AirtightDrillHandler() {
            @Override
            public int getDamageAddition() {
                return damage;
            }

            @Override
            public double getConsumptionMultiplier() {
                return consumption;
            }
        };
    }
}
