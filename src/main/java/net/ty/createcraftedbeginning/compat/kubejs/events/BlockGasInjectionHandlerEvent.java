package net.ty.createcraftedbeginning.compat.kubejs.events;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.Wrapper;
import dev.latvian.mods.rhino.type.TypeInfo;
import dev.latvian.mods.rhino.util.HideFromJS;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.arguments.blocks.BlockStateParser.BlockResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.blockgasinjectionhandlers.BlockGasInjectionHandler;
import net.ty.createcraftedbeginning.api.blockgasinjectionhandlers.BlockGasInjectionHandlers;
import net.ty.createcraftedbeginning.api.blockgasinjectionhandlers.BlockGasInjectionHandlers.Rule;
import net.ty.createcraftedbeginning.compat.kubejs.CCBEvents;
import net.ty.createcraftedbeginning.compat.kubejs.recipe.GasRecipeValue;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BlockGasInjectionHandlerEvent implements KubeEvent {
    private final List<Rule> states = new ArrayList<>();
    private final List<Rule> blocks = new ArrayList<>();
    private final List<Rule> tags = new ArrayList<>();

    private BlockGasInjectionHandlerEvent() {
    }

    @HideFromJS
    public static void reload() {
        BlockGasInjectionHandlerEvent event = new BlockGasInjectionHandlerEvent();
        CCBEvents.BLOCK_GAS_INJECTION_HANDLER.post(ScriptType.SERVER, event);
        BlockGasInjectionHandlers.setScriptRules(event.states, event.blocks, event.tags);
    }

    private static BlockResult parseState(String selector) {
        StringReader reader = new StringReader(selector);
        BlockResult result;
        try {
            result = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), reader, false);
        }
        catch (CommandSyntaxException failure) {
            throw new IllegalArgumentException("Invalid block injection state '" + selector + "': " + failure.getMessage(), failure);
        }

        reader.skipWhitespace();
        if (reader.canRead()) {
            throw new IllegalArgumentException("Block injection state '" + selector + "' must contain only a block ID and optional state properties.");
        }

        BlockState state = result.blockState();
        if (state.isAir() || state.hasBlockEntity()) {
            throw new IllegalArgumentException("Block injection state '" + selector + "' must not be air or contain a block entity.");
        }

        return result;
    }

    private static BlockGasInjectionHandler createHandler(Context context, String selector, @Nullable Object result) {
        if (result instanceof Function) {
            StateTransform callback = (StateTransform) context.jsToJava(result, TypeInfo.of(StateTransform.class));
            return new DynamicHandler(selector, callback);
        }
        if (!(result instanceof CharSequence text)) {
            throw new IllegalArgumentException("Block injection result for '" + selector + "' must be a block state string or a function; got " + result + '.');
        }

        BlockState output = parseState(text.toString()).blockState();
        return state -> output;
    }

    public void add(Context context, @Nullable Object target, @Nullable GasRecipeValue gas, @Nullable Object result) {
        if (!(target instanceof CharSequence text)) {
            throw new IllegalArgumentException("Block injection target must be a block ID, a block state selector or a block tag; got " + target + '.');
        }

        String selector = text.toString();
        if (gas == null) {
            throw new IllegalArgumentException("Block injection rule '" + selector + "' requires a gas input from CCBGas.of().");
        }

        GasRecipeRequirement requirement = gas.asIngredient();
        BlockGasInjectionHandler handler = createHandler(context, selector, result);
        if (selector.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(selector.substring(1));
            if (id == null || id.getPath().isEmpty()) {
                throw new IllegalArgumentException("Invalid block injection target tag '" + selector + "'.");
            }

            TagKey<Block> tag = TagKey.create(Registries.BLOCK, id);
            tags.addFirst(new Rule(state -> state.is(tag), requirement, handler));
            return;
        }

        BlockResult parsed = parseState(selector);
        Block block = parsed.blockState().getBlock();
        Map<Property<?>, Comparable<?>> properties = Map.copyOf(parsed.properties());
        if (properties.isEmpty()) {
            blocks.addFirst(new Rule(state -> state.is(block), requirement, handler));
            return;
        }

        states.addFirst(new Rule(state -> state.is(block) && state.getValues().entrySet().containsAll(properties.entrySet()), requirement, handler));
    }

    @FunctionalInterface
    public interface StateTransform {
        @Nullable Object apply(InjectionState state);
    }

    public static final class InjectionState {
        private final BlockState state;

        private InjectionState(BlockState state) {
            this.state = state;
        }

        public String getId() {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        }

        public String getValue(String name) {
            return readValue(requireProperty(name));
        }

        public InjectionState with(String name, String value) {
            return withValue(requireProperty(name), value);
        }

        private Property<?> requireProperty(String name) {
            Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
            if (property == null) {
                throw new IllegalArgumentException("Block '" + getId() + "' has no state property '" + name + "'.");
            }

            return property;
        }

        private <T extends Comparable<T>> String readValue(Property<T> property) {
            return property.getName(state.getValue(property));
        }

        private <T extends Comparable<T>> InjectionState withValue(Property<T> property, String value) {
            T parsed = property.getValue(value).orElseThrow(() -> new IllegalArgumentException("Invalid value '" + value + "' for property '" + property.getName() + "' of block '" + getId() + "'."));
            return new InjectionState(state.setValue(property, parsed));
        }
    }

    private static final class DynamicHandler implements BlockGasInjectionHandler {
        private final String selector;
        private final StateTransform callback;
        private boolean failureReported;

        private DynamicHandler(String selector, StateTransform callback) {
            this.selector = selector;
            this.callback = callback;
        }

        @Override
        public @Nullable BlockState apply(BlockState state) {
            try {
                Object result = Wrapper.unwrapped(callback.apply(new InjectionState(state)));
                return switch (result) {
                    case null -> null;
                    case InjectionState replacement -> replacement.state;
                    case CharSequence text -> parseState(text.toString()).blockState();
                    default -> throw new IllegalArgumentException("Block injection callback must return a block state, a state string or null; got " + result + '.');
                };
            }
            catch (RuntimeException failure) {
                if (!failureReported) {
                    CCBAPI.LOGGER.error("Failed to evaluate block injection rule '{}' for {}. Skipping injection.", selector, state, failure);
                    failureReported = true;
                }

                return null;
            }
        }
    }
}
