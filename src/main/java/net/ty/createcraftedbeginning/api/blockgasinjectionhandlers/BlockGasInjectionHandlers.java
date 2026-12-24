package net.ty.createcraftedbeginning.api.blockgasinjectionhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BlockGasInjectionHandlers {
    private static final List<Rule> REGISTERED = new ArrayList<>();
    private static volatile ScriptRules scripts = new ScriptRules(List.of(), List.of());

    private BlockGasInjectionHandlers() {
    }

    /** Registers a fixed replacement during the airtight handler registration event. */
    public static void register(Block block, GasRecipeRequirement gas, Block result) {
        BlockState replacement = Objects.requireNonNull(result, "The block injection result must not be null.").defaultBlockState();
        register(block, gas, state -> replacement);
    }

    /** Multiple gases may target one block. The most recently registered matching Java rule wins. */
    public static void register(Block block, GasRecipeRequirement gas, BlockGasInjectionHandler handler) {
        Objects.requireNonNull(block, "The block to inject must not be null.");
        REGISTERED.addFirst(new Rule(state -> state.is(block), gas, handler));
    }

    @Internal
    public static void setScriptRules(List<Rule> states, List<Rule> blocks, List<Rule> tags) {
        scripts = new ScriptRules(Stream.concat(states.stream(), blocks.stream()).toList(), List.copyOf(tags));
    }

    @Internal
    public static @Nullable Rule resolve(BlockState state, GasStack gas, long pressurePa) {
        return resolve(state, gas, pressurePa, null);
    }

    @Internal
    public static @Nullable Rule resolve(BlockState state, GasStack gas, long pressurePa, @Nullable Consumer<Rule> onBlocked) {
        ScriptRules current = scripts;
        Rule specific = find(current.specific(), state, gas, pressurePa, onBlocked);
        if (specific != null) {
            return specific;
        }

        Rule registered = find(REGISTERED, state, gas, pressurePa, onBlocked);
        if (registered != null) {
            return registered;
        }

        return find(current.tags(), state, gas, pressurePa, onBlocked);
    }

    private static @Nullable Rule find(List<Rule> rules, BlockState state, GasStack gas, long pressurePa, @Nullable Consumer<Rule> onBlocked) {
        for (Rule rule : rules) {
            if (!rule.target().test(state)) {
                continue;
            }

            if (rule.gas().test(gas, pressurePa)) {
                return rule;
            }

            if (onBlocked == null || !rule.gas().ingredient().test(gas)) {
                continue;
            }

            onBlocked.accept(rule);
        }

        return null;
    }

    @Internal
    public record Rule(Predicate<BlockState> target, GasRecipeRequirement gas, BlockGasInjectionHandler handler) {
        public Rule {
            Objects.requireNonNull(target, "The block injection selector must not be null.");
            Objects.requireNonNull(gas, "The block injection gas requirement must not be null.");
            Objects.requireNonNull(handler, "The block injection handler must not be null.");
        }
    }

    private record ScriptRules(List<Rule> specific, List<Rule> tags) {}
}
