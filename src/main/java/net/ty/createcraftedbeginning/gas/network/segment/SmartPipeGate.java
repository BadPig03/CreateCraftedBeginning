package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.behaviour.GasFilteringBehaviour;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SmartPipeGate implements Predicate<GasStack> {
    private final GasFilteringBehaviour filter;
    private final LocalGasNode lower;
    private final LocalGasNode upper;
    private @Nullable GasPressureTransferEndpoint lowerPort;
    private @Nullable GasPressureTransferEndpoint upperPort;
    private @Nullable GasPressureTransferEndpoint sharedPort;
    private boolean retired;

    SmartPipeGate(GasFilteringBehaviour filter, LocalGasNode lower, LocalGasNode upper) {
        this.filter = filter;
        this.lower = lower;
        this.upper = upper;
    }

    private static boolean compatible(LocalGasNode chamber, GasStack gas) {
        PipeTank stock = (PipeTank) chamber.contents();
        return stock.isEmpty() || stock.matchesGas(gas);
    }

    @Override
    public boolean test(GasStack gas) {
        return filter.test(gas) && !retired && compatible(lower, gas) && (lower.spans != null || compatible(upper, gas));
    }

    void retire() {
        retired = true;
    }

    boolean canJoin() {
        GasStack stored = lower.contents().getGasStack();
        if (stored.isEmpty()) {
            stored = upper.contents().getGasStack();
        }

        return stored.isEmpty() || test(stored);
    }

    GasPressureTransferEndpoint port(LocalGasNode node, GasPressureTransferEndpoint inventory) {
        if (node.spans != null) {
            if (sharedPort == null) {
                sharedPort = inventory.filteredPipe(this);
            }

            return sharedPort;
        }

        if (node == lower) {
            if (lowerPort == null) {
                lowerPort = inventory.filteredPipe(this);
            }

            return lowerPort;
        }

        if (upperPort == null) {
            upperPort = inventory.filteredPipe(this);
        }

        return upperPort;
    }
}
