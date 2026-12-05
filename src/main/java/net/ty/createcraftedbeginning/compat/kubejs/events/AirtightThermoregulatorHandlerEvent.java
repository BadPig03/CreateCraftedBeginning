package net.ty.createcraftedbeginning.compat.kubejs.events;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.kubejs.util.RegistryAccessContainer;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.type.TypeInfo;
import dev.latvian.mods.rhino.util.HideFromJS;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.arguments.blocks.BlockStateParser.BlockResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.thermoregulatorhandlers.AirtightThermoregulatorHandler;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightThermoregulatorHandlerEvent implements KubeEvent {
    private final Map<Block, AirtightThermoregulatorHandler> blockRules = new HashMap<>();
    private final Map<Block, List<StateRule>> stateRules = new HashMap<>();
    private final LinkedHashMap<TagKey<Block>, AirtightThermoregulatorHandler> tagRules = new LinkedHashMap<>();

    private static BlockResult parseBlockSelector(Context context, String selector) {
        StringReader reader = new StringReader(selector);
        BlockResult result;
        try {
            result = BlockStateParser.parseForBlock(RegistryAccessContainer.of(context).access().lookupOrThrow(Registries.BLOCK), reader, false);
        }
        catch (CommandSyntaxException failure) {
            throw new IllegalArgumentException("Invalid airtight thermoregulator selector '" + selector + "': " + failure.getMessage(), failure);
        }

        reader.skipWhitespace();
        if (reader.canRead()) {
            throw new IllegalArgumentException("Airtight thermoregulator selector '" + selector + "' must contain only a block ID and optional state properties.");
        }

        return result;
    }

    private static AirtightThermoregulatorHandler createHandler(Context context, String selector, @Nullable Object value) {
        if (value instanceof Function) {
            ThermoregulatorHandler callback = (ThermoregulatorHandler) context.jsToJava(value, TypeInfo.of(ThermoregulatorHandler.class));
            return new DynamicHeatSource(selector, callback);
        }

        float contribution = parseContribution(value);
        if (!Float.isFinite(contribution)) {
            throw new IllegalArgumentException("Airtight thermoregulator rule '" + selector + "' must use a finite number, a temperature name, or a callback; got " + value + '.');
        }

        return (level, pos, state) -> contribution;
    }

    private static float parseContribution(@Nullable Object value) {
        if (value instanceof Number number) {
            return number.floatValue();
        }

        if (!(value instanceof CharSequence name)) {
            return Float.NaN;
        }

        return switch (name.toString()) {
            case "superchilled" -> AirtightThermoregulatorHandler.SUPERCHILLED;
            case "chilled" -> AirtightThermoregulatorHandler.CHILLED;
            case "none" -> AirtightThermoregulatorHandler.NONE;
            case "heated" -> AirtightThermoregulatorHandler.HEATED;
            case "superheated" -> AirtightThermoregulatorHandler.SUPERHEATED;
            default -> Float.NaN;
        };
    }

    private static IllegalArgumentException duplicateSelector(String selector) {
        return new IllegalArgumentException("Airtight thermoregulator selector '" + selector + "' is already registered.");
    }

    public void add(Context context, @Nullable Object filter, @Nullable Object temperature) {
        if (!(filter instanceof CharSequence text)) {
            throw new IllegalArgumentException("Airtight thermoregulator selector must be a block ID, a block state selector, or a block tag; got " + filter + '.');
        }

        String selector = text.toString();
        AirtightThermoregulatorHandler handler = createHandler(context, selector, temperature);
        if (selector.startsWith("#")) {
            ResourceLocation tagId = ResourceLocation.tryParse(selector.substring(1));
            if (tagId == null || tagId.getPath().isEmpty()) {
                throw new IllegalArgumentException("Invalid airtight thermoregulator block tag '" + selector + "'.");
            }

            if (tagRules.putIfAbsent(TagKey.create(Registries.BLOCK, tagId), handler) != null) {
                throw duplicateSelector(selector);
            }

            return;
        }

        BlockResult parsed = parseBlockSelector(context, selector);
        Block block = parsed.blockState().getBlock();
        Map<Property<?>, Comparable<?>> properties = parsed.properties();
        if (properties.isEmpty()) {
            if (blockRules.putIfAbsent(block, handler) != null) {
                throw duplicateSelector(selector);
            }

            return;
        }

        List<StateRule> rules = stateRules.computeIfAbsent(block, ignored -> new ArrayList<>());
        for (StateRule rule : rules) {
            if (rule.properties().equals(properties)) {
                throw duplicateSelector(selector);
            }
        }
        rules.add(new StateRule(Map.copyOf(properties), handler));
    }

    @HideFromJS
    public @Nullable AirtightThermoregulatorHandler findHandler(BlockState state) {
        Block block = state.getBlock();
        List<StateRule> rules = stateRules.get(block);
        if (rules != null) {
            Map<Property<?>, Comparable<?>> values = state.getValues();
            for (int index = rules.size() - 1; index >= 0; index--) {
                StateRule rule = rules.get(index);
                if (values.entrySet().containsAll(rule.properties().entrySet())) {
                    return rule.handler();
                }
            }
        }

        AirtightThermoregulatorHandler handler = blockRules.get(block);
        if (handler != null) {
            return handler;
        }

        for (Entry<TagKey<Block>, AirtightThermoregulatorHandler> rule : tagRules.reversed().entrySet()) {
            if (state.is(rule.getKey())) {
                return rule.getValue();
            }
        }
        return null;
    }

    @FunctionalInterface
    public interface ThermoregulatorHandler {
        @Nullable Object apply(Level level, BlockPos pos, BlockState state);
    }

    private record StateRule(Map<Property<?>, Comparable<?>> properties, AirtightThermoregulatorHandler handler) {}

    private static final class DynamicHeatSource implements AirtightThermoregulatorHandler {
        private final String selector;
        private final ThermoregulatorHandler callback;
        private boolean invalidContributionReported;

        private DynamicHeatSource(String selector, ThermoregulatorHandler callback) {
            this.selector = selector;
            this.callback = callback;
        }

        @Override
        public float getHeat(Level level, BlockPos pos, BlockState state) {
            Object value = callback.apply(level, pos, state);
            float contribution = parseContribution(value);
            if (Float.isFinite(contribution) || invalidContributionReported) {
                return contribution;
            }

            CCBAPI.LOGGER.error("Airtight thermoregulator rule '{}' returned an invalid temperature contribution at {}: {}. Expected a finite number or a temperature name.", selector, pos, value);
            invalidContributionReported = true;
            return contribution;
        }
    }
}
