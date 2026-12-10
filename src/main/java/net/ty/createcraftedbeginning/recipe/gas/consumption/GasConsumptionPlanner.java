package net.ty.createcraftedbeginning.recipe.gas.consumption;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.gas.consumption.GasConsumptionPlan.TankDrain;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasConsumptionPlanner {
    private static final int SOURCE_NODE = 0;

    private GasConsumptionPlanner() {
    }

    public static Optional<GasConsumptionPlan> plan(List<GasRecipeRequirement> requirements, GasStorageHandler storage) {
        return plan(requirements, storage, 1);
    }

    public static Optional<GasConsumptionPlan> plan(List<GasRecipeRequirement> requirements, GasStorageHandler storage, long multiplier) {
        if (multiplier <= 0) {
            return Optional.empty();
        }

        int tankCount = storage.getTanks();
        List<Source> sources = new ArrayList<>(tankCount);
        for (int tankIndex = 0; tankIndex < tankCount; tankIndex++) {
            sources.add(new Source(tankIndex, storage.getPressureCompartment(tankIndex)));
        }
        return planBatch(requirements, sources, multiplier);
    }

    public static Optional<GasConsumptionPlan> plan(GasRecipeRequirement requirement, GasPressureCompartment compartment) {
        return plan(requirement, compartment, 1);
    }

    public static Optional<GasConsumptionPlan> plan(GasRecipeRequirement requirement, GasPressureCompartment compartment, long multiplier) {
        if (multiplier <= 0) {
            return Optional.empty();
        }

        return planBatch(List.of(requirement), List.of(new Source(0, compartment)), multiplier);
    }

    public static int findMaximumMultiplier(GasRecipeRequirement requirement, GasPressureCompartment compartment, int maximumMultiplier) {
        return (int) findMaximumMultiplier(requirement, compartment, (long) maximumMultiplier);
    }

    public static long findMaximumMultiplier(GasRecipeRequirement requirement, GasPressureCompartment compartment, long maximumMultiplier) {
        if (maximumMultiplier <= 0) {
            return 0;
        }

        long low = 1;
        long high = maximumMultiplier;
        long best = 0;
        while (low <= high) {
            long candidate = low + (high - low) / 2;
            if (plan(requirement, compartment, candidate).isEmpty()) {
                high = candidate - 1;
                continue;
            }

            best = candidate;
            if (candidate == Long.MAX_VALUE) {
                break;
            }

            low = candidate + 1;
        }
        return best;
    }

    private static Optional<GasConsumptionPlan> planBatch(List<GasRecipeRequirement> requirements, List<Source> sources, long crafts) {
        if (requirements.isEmpty()) {
            return Optional.of(GasConsumptionPlan.empty(sources.size()));
        }

        long perCraft = 0;
        for (GasRecipeRequirement requirement : requirements) {
            long amount = requirement.amount();
            if (amount <= 0 || amount > Long.MAX_VALUE / crafts - perCraft) {
                return Optional.empty();
            }

            perCraft += amount;
        }

        for (Source source : sources) {
            source.measureCapacity(perCraft * crafts);
        }

        List<TankDrain> drains = new ArrayList<>();
        long remaining = crafts;
        while (remaining > 0) {
            long count = allocateCrafts(requirements, sources, perCraft, remaining, drains);
            if (count == 0) {
                return Optional.empty();
            }

            remaining -= count;
        }

        GasConsumptionPlan plan = new GasConsumptionPlan(sources.size(), drains);
        if (!plan.canExecute()) {
            return Optional.empty();
        }

        return Optional.of(plan);
    }

    private static long allocateCrafts(List<GasRecipeRequirement> requirements, List<Source> sources, long perCraft, long remaining, List<TankDrain> drains) {
        int firstIngredient = 1 + sources.size();
        int sink = firstIngredient + requirements.size();
        long[][] residual = new long[sink + 1][sink + 1];
        for (int i = 0; i < requirements.size(); i++) {
            residual[firstIngredient + i][sink] = requirements.get(i).amount();
        }

        for (Source source : sources) {
            int tank = 1 + source.tankIndex;
            long capacity = Math.min(source.capacity - source.planned, perCraft);
            residual[SOURCE_NODE][tank] = capacity;
            if (capacity == 0) {
                continue;
            }

            long pressure = TankDrain.pressureBeforeDraw(source.compartment, source.planned);
            for (int i = 0; i < requirements.size(); i++) {
                GasRecipeRequirement requirement = requirements.get(i);
                if (!requirement.ingredient().test(source.gas) || !requirement.pressure().allowsPressure(pressure)) {
                    continue;
                }

                residual[tank][firstIngredient + i] = requirement.amount();
            }
        }

        if (findMaximumFlow(residual, sink, perCraft) != perCraft) {
            return 0;
        }

        long count = remaining;
        for (Source source : sources) {
            long draw = residual[1 + source.tankIndex][SOURCE_NODE];
            if (count == 1) {
                break;
            }
            if (draw == 0) {
                continue;
            }

            count = Math.min(count, source.repeatLimit(requirements, draw));
        }
        for (Source source : sources) {
            int tank = 1 + source.tankIndex;
            long draw = residual[tank][SOURCE_NODE];
            if (draw == 0) {
                continue;
            }

            long minimum = GasPressure.VACUUM_PA;
            long maximum = Long.MAX_VALUE;
            for (int i = 0; i < requirements.size(); i++) {
                if (residual[firstIngredient + i][tank] == 0) {
                    continue;
                }

                GasRecipeRequirement requirement = requirements.get(i);
                minimum = Math.max(minimum, requirement.pressure().minimumPressurePaOrVacuum());
                maximum = Math.min(maximum, requirement.pressure().maximumPressurePaOrUnbounded());
            }
            long amount = draw * count;
            drains.add(new TankDrain(source.tankIndex, source.compartment, source.gas, source.planned, draw, amount, minimum, maximum));
            source.planned += amount;
        }
        return count;
    }

    private static long findMaximumFlow(long[][] residual, int sinkNode, long targetFlow) {
        long totalFlow = 0;
        int[] parent = new int[residual.length];
        while (totalFlow < targetFlow) {
            Arrays.fill(parent, -1);
            parent[SOURCE_NODE] = SOURCE_NODE;
            ArrayDeque<Integer> pendingNodes = new ArrayDeque<>();
            pendingNodes.add(SOURCE_NODE);
            while (!pendingNodes.isEmpty() && parent[sinkNode] == -1) {
                int currentNode = pendingNodes.removeFirst();
                for (int nextNode = 0; nextNode < residual.length; nextNode++) {
                    if (parent[nextNode] != -1 || residual[currentNode][nextNode] <= 0) {
                        continue;
                    }

                    parent[nextNode] = currentNode;
                    pendingNodes.addLast(nextNode);
                }
            }
            if (parent[sinkNode] == -1) {
                break;
            }

            long pathFlow = targetFlow - totalFlow;
            for (int node = sinkNode; node != SOURCE_NODE; node = parent[node]) {
                pathFlow = Math.min(pathFlow, residual[parent[node]][node]);
            }
            for (int node = sinkNode; node != SOURCE_NODE; node = parent[node]) {
                int previousNode = parent[node];
                residual[previousNode][node] -= pathFlow;
                residual[node][previousNode] += pathFlow;
            }
            totalFlow += pathFlow;
        }
        return totalFlow;
    }

    private static final class Source {
        private final int tankIndex;
        private final GasPressureCompartment compartment;
        private final GasStack gas;
        private long capacity;
        private long planned;

        private Source(int tankIndex, GasPressureCompartment compartment) {
            this.tankIndex = tankIndex;
            this.compartment = compartment;
            gas = compartment.getGasStack();
        }

        private void measureCapacity(long requested) {
            if (gas.isEmpty()) {
                return;
            }

            if (compartment.getPressureModel() != PressureModel.FIXED) {
                requested = Math.min(requested, Math.min(gas.getAmount(), compartment.getStoredAmount()));
            }
            GasStack simulated = compartment.drain(gas.copyWithAmount(requested), GasAction.SIMULATE);
            if (simulated.isEmpty() || !GasStack.isSameGasSameComponents(gas, simulated)) {
                return;
            }

            capacity = Math.min(requested, simulated.getAmount());
        }

        private long repeatLimit(List<GasRecipeRequirement> requirements, long draw) {
            long capacityLimit = (capacity - planned) / draw;
            if (compartment.getPressureModel() == PressureModel.FIXED) {
                return capacityLimit;
            }

            long currentPressure = TankDrain.pressureBeforeDraw(compartment, planned);
            long unchangedAbove = GasPressure.VACUUM_PA;
            for (GasRecipeRequirement requirement : requirements) {
                if (!requirement.ingredient().test(gas)) {
                    continue;
                }

                long minimum = requirement.pressure().minimumPressurePaOrVacuum();
                long maximum = requirement.pressure().maximumPressurePaOrUnbounded();
                if (currentPressure > maximum) {
                    unchangedAbove = Math.max(unchangedAbove, maximum + 1);
                    continue;
                }
                if (currentPressure < minimum) {
                    continue;
                }

                unchangedAbove = Math.max(unchangedAbove, minimum);
            }

            if (unchangedAbove == GasPressure.VACUUM_PA) {
                return capacityLimit;
            }

            long thresholdAmount = GasPressure.minimumAmountForPressure(compartment.getVolume(), unchangedAbove);
            long excess = Math.max(0, compartment.getStoredAmount() - planned - thresholdAmount);
            return Math.min(capacityLimit, 1 + excess / draw);
        }
    }
}
