package net.ty.createcraftedbeginning.api.armorhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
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
public final class AirtightArmorsHandlers {
    private static final GameplayPressureHandlerRegistry<AirtightArmorsHandler> HANDLERS = GameplayPressureHandlerRegistry.create();

    private AirtightArmorsHandlers() {
    }

    /**
     * Uses the {@link GameplayPressureProfiles#NORMAL} profile regardless of supply pressure.
     * For a pressure-dependent lookup, use {@link #resolve(Gas, long)}.
     */
    public static AirtightArmorsHandler resolveForEquipment(Gas gasType) {
        return resolve(gasType, GameplayPressureProfiles.NORMAL);
    }

    public static AirtightArmorsHandler resolve(GasStack gasStack, long sourcePressurePa) throws IllegalArgumentException {
        return resolve(gasStack.getGasType(), GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    public static AirtightArmorsHandler resolve(GasStack gasStack, GameplayPressureProfile profile) throws IllegalArgumentException {
        return resolve(gasStack.getGasType(), profile);
    }

    public static AirtightArmorsHandler resolve(Gas gasType, long sourcePressurePa) throws IllegalArgumentException {
        return resolve(gasType, GameplayPressureProfiles.resolve(sourcePressurePa));
    }

    /**
     * Looks up this gas at the requested profile, then at successively lower profiles.
     * Returns {@link DefaultArmorsHandler#INSTANCE} if none has a registration for this gas.
     *
     * @throws IllegalArgumentException if the gas is empty or the profile is not registered
     */
    public static AirtightArmorsHandler resolve(Gas gasType, GameplayPressureProfile profile) throws IllegalArgumentException {
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Airtight armor handler resolution requires a non-empty gas.");
        }

        AirtightArmorsHandler armorsHandler = HANDLERS.get(gasType, profile);
        if (armorsHandler == null) {
            return DefaultArmorsHandler.INSTANCE;
        }

        return armorsHandler;
    }

    /**
     * Checks the four armor slot multipliers and the elytra boost multiplier, then registers the handler itself.
     * Equipment queries that handler at use time. Registering the same gas and profile twice logs an error
     * and keeps the existing handler. Use {@link #modify(ResourceLocation, GameplayPressureProfile, AirtightArmorsHandlerPatch)} to update it.
     */
    public static void register(ResourceLocation location, GameplayPressureProfile profile, AirtightArmorsHandler handler) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            CCBAPI.LOGGER.error("Failed to register airtight armor handler: gas '{}' does not exist.", location);
            return;
        }

        if (HANDLERS.containsExact(gasType, profile)) {
            CCBAPI.LOGGER.error("Failed to register airtight armor handler for gas '{}' and gameplay pressure profile '{}': a handler is already registered.", location, profile.id());
            return;
        }

        if (!validateHandler(location, handler, "register")) {
            return;
        }

        HANDLERS.register(gasType, profile, handler);
    }

    /**
     * Updates only the registration for the specified gas and profile, never a lower-profile fallback.
     * If the patched handler returns an invalid multiplier, the error is logged and the previous handler stays registered.
     *
     * @throws IllegalArgumentException if the gas is unknown or empty, or the profile is not registered
     * @throws IllegalStateException if this gas has no registration at the specified profile
     */
    public static void modify(ResourceLocation location, GameplayPressureProfile profile, AirtightArmorsHandlerPatch patch) {
        Gas gasType = Gas.findById(location);
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Gas '" + location + "' does not exist.");
        }

        AirtightArmorsHandler original = HANDLERS.findExact(gasType, profile);
        if (original == null) {
            throw new IllegalStateException("No airtight armor handler is registered for gas '" + location + "' and gameplay pressure profile '" + profile.id() + "'.");
        }

        AirtightArmorsHandler modified = patch.applyTo(original);
        if (!validateHandler(location, modified, "modify")) {
            return;
        }

        HANDLERS.replaceExact(gasType, profile, modified);
    }

    private static boolean validateHandler(ResourceLocation location, AirtightArmorsHandler handler, String operation) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            float multiplier = handler.getConsumptionMultiplier(slot);
            if (GasConsumptionMath.isNonNegativeFinite(multiplier)) {
                continue;
            }

            CCBAPI.LOGGER.error("Failed to {} airtight armor handler for gas '{}': consumption multiplier for slot '{}' must be finite and non-negative, got {}.", operation, location, slot, multiplier);
            return false;
        }

        float elytraMultiplier = handler.getMultiplierForBoostingElytra();
        if (!GasConsumptionMath.isNonNegativeFinite(elytraMultiplier)) {
            CCBAPI.LOGGER.error("Failed to {} airtight armor handler for gas '{}': elytra multiplier must be finite and non-negative, got {}.", operation, location, elytraMultiplier);
            return false;
        }

        return true;
    }
}
