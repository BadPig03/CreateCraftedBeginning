package net.ty.createcraftedbeginning.compat.kubejs;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmHandlerPatch;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmStats;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonHandlerPatch;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandler;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandlerPatch;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class KubeJSToolHandlerPatches {
    private static final Set<String> ARM_FIELDS = Set.of("consumptionMultiplier", "blockRangeBonus", "entityRangeBonus", "knockbackBonus");

    private KubeJSToolHandlerPatches() {
    }

    public static AirtightArmStats readArmSettings(@Nullable Object settings) {
        Map<?, ?> fields = readArmFields(settings);
        return new AirtightArmStats(readRequiredArmField(fields, "consumptionMultiplier"), readRequiredArmField(fields, "blockRangeBonus"), readRequiredArmField(fields, "entityRangeBonus"), readRequiredArmField(fields, "knockbackBonus"));
    }

    public static AirtightArmHandlerPatch readArm(@Nullable Object changes) {
        Map<?, ?> fields = readArmFields(changes);
        return new AirtightArmHandlerPatch(readArmField(fields, "consumptionMultiplier"), readArmField(fields, "blockRangeBonus"), readArmField(fields, "entityRangeBonus"), readArmField(fields, "knockbackBonus"));
    }

    public static AirtightDrillHandlerPatch readDrill(@Nullable Object changes) {
        Map<?, ?> fields = readFields(changes);
        Integer damage = null;
        Double consumption = null;
        for (Entry<?, ?> entry : fields.entrySet()) {
            String field = String.valueOf(entry.getKey());
            switch (field) {
                case "damageBonus" -> damage = readDrillDamageBonus(entry.getValue());
                case "consumptionMultiplier" -> consumption = readNumber(field, entry.getValue());
                default -> throw new IllegalArgumentException("Unknown drill handler field '" + field + "'.");
            }
        }

        return new AirtightDrillHandlerPatch(damage, consumption);
    }

    public static AirtightCannonHandlerPatch readCannon(@Nullable Object changes) {
        Map<?, ?> fields = readFields(changes);
        if (fields.size() != 1 || !fields.containsKey("consumptionMultiplier")) {
            throw new IllegalArgumentException("Cannon handler changes must contain only 'consumptionMultiplier'.");
        }

        return new AirtightCannonHandlerPatch(readNumber("consumptionMultiplier", fields.get("consumptionMultiplier")));
    }

    static int readDrillDamageBonus(@Nullable Object input) {
        int maximum = Integer.MAX_VALUE - AirtightDrillHandler.BASE_DAMAGE_AMOUNT;
        double value = input instanceof Number number ? number.doubleValue() : Double.NaN;
        if (!(value >= 0 && value <= maximum && value == Math.rint(value))) {
            throw new IllegalArgumentException("Drill handler field 'damageBonus' must be an integer in [0, " + maximum + "]; got " + input + '.');
        }

        return (int) value;
    }

    static double readNumber(String field, @Nullable Object input) {
        if (!(input instanceof Number number) || !GasConsumptionMath.isNonNegativeFinite(number.doubleValue())) {
            throw new IllegalArgumentException("Tool handler field '" + field + "' must be a finite, non-negative number, got " + input + '.');
        }

        return number.doubleValue();
    }

    private static Map<?, ?> readArmFields(@Nullable Object input) {
        Map<?, ?> fields = readFields(input);
        for (Object field : fields.keySet()) {
            if (!(field instanceof String name) || !ARM_FIELDS.contains(name)) {
                throw new IllegalArgumentException("Unknown arm handler field '" + field + "'.");
            }
        }

        return fields;
    }

    private static @Nullable Float readArmField(Map<?, ?> fields, String field) {
        if (!fields.containsKey(field)) {
            return null;
        }

        return readFloat(field, fields.get(field));
    }

    private static float readRequiredArmField(Map<?, ?> fields, String field) {
        Float value = readArmField(fields, field);
        if (value == null) {
            throw new IllegalArgumentException("Airtight arm handler settings must include '" + field + "'.");
        }

        return value;
    }

    private static Map<?, ?> readFields(@Nullable Object changes) {
        if (!(changes instanceof Map<?, ?> fields)) {
            throw new IllegalArgumentException("Tool handler changes must be an object.");
        }

        return fields;
    }

    private static float readFloat(String field, @Nullable Object input) {
        double value = readNumber(field, input);
        float result = (float) value;
        if (!Float.isFinite(result)) {
            throw new IllegalArgumentException("Tool handler field '" + field + "' must fit in a finite float, got " + value + '.');
        }

        return result;
    }
}
