package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.type.TypeInfo;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereProvider;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereProviderRegistry;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasRegistries;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AtmosphereProviderEvent implements KubeEvent {
    private static final Set<String> SETTINGS_FIELDS = Set.of("priority", "composition", "pressurePa");

    @Nullable
    private static <T> T readCallback(Context context, Map<?, ?> fields, String field, Class<T> type) {
        if (!fields.containsKey(field)) {
            return null;
        }

        Object value = fields.get(field);
        if (!(value instanceof Function)) {
            throw new IllegalArgumentException("Atmosphere provider field '" + field + "' must be a function; got " + value + '.');
        }

        return type.cast(context.jsToJava(value, TypeInfo.of(type)));
    }

    public void add(Context context, ResourceLocation id, @Nullable Object settings) {
        if (!(settings instanceof Map<?, ?> fields)) {
            throw new IllegalArgumentException("Atmosphere provider settings must be an object.");
        }

        for (Object key : fields.keySet()) {
            if (!(key instanceof String field) || !SETTINGS_FIELDS.contains(field)) {
                throw new IllegalArgumentException("Unknown atmosphere provider field '" + key + "'.");
            }
        }

        int priority = AtmosphereProviderRegistry.DEFAULT_PRIORITY;
        if (fields.containsKey("priority")) {
            Object value = fields.get("priority");
            double number = value instanceof Number priorityValue ? priorityValue.doubleValue() : Double.NaN;
            if (!(number >= Integer.MIN_VALUE && number <= Integer.MAX_VALUE && number == Math.rint(number))) {
                throw new IllegalArgumentException("Atmosphere provider field 'priority' must be a signed 32-bit integer; got " + value + '.');
            }

            priority = (int) number;
        }

        CompositionHandler composition = readCallback(context, fields, "composition", CompositionHandler.class);
        PressureHandler pressure = readCallback(context, fields, "pressurePa", PressureHandler.class);
        if (composition == null && pressure == null) {
            throw new IllegalArgumentException("Atmosphere provider settings must include 'composition' or 'pressurePa'.");
        }

        AtmosphereProviderRegistry.register(id, priority, new AtmosphereProvider() {
            @Override
            public @Nullable Gas resolveComposition(Level level, BlockPos pos) {
                if (composition == null || !level.isLoaded(pos)) {
                    return null;
                }

                ResourceLocation gasId = composition.apply(level, pos);
                if (gasId == null) {
                    return null;
                }

                return GasRegistries.GAS_REGISTRY.getOptional(gasId).orElseThrow(() -> new IllegalArgumentException("Atmosphere provider '" + id + "' must return a registered gas ID; got '" + gasId + "'."));
            }

            @Override
            public OptionalLong resolvePressurePa(Level level, BlockPos pos) {
                if (pressure == null || !level.isLoaded(pos)) {
                    return OptionalLong.empty();
                }

                Object result = pressure.apply(level, pos);
                if (result == null) {
                    return OptionalLong.empty();
                }

                if (!(result instanceof Number number)) {
                    throw new IllegalArgumentException("Atmosphere provider '" + id + "' must return a non-negative safe integer pressure in Pa or null; got " + result + '.');
                }

                double pressurePa = number.doubleValue();
                if (!Double.isFinite(pressurePa) || pressurePa < 0 || pressurePa > KubeJSIntegers.MAX_SAFE_INTEGER || pressurePa != Math.rint(pressurePa)) {
                    throw new IllegalArgumentException("Atmosphere provider '" + id + "' must return a finite integer pressure between 0 and " + KubeJSIntegers.MAX_SAFE_INTEGER + " Pa; got " + result + '.');
                }

                return OptionalLong.of((long) pressurePa);
            }
        });
    }

    @FunctionalInterface
    public interface CompositionHandler {
        @Nullable ResourceLocation apply(Level level, BlockPos pos);
    }

    @FunctionalInterface
    public interface PressureHandler {
        @Nullable Object apply(Level level, BlockPos pos);
    }
}
