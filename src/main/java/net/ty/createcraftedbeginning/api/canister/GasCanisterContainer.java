package net.ty.createcraftedbeginning.api.canister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

/**
 * An item-backed gas container. Gas amounts are in GU, tank volumes in liters and pressures in pascals.
 * Fill operations return the amount accepted; drain operations return the gas extracted.
 * With {@link GasAction#SIMULATE}, both report what would be transferred without changing the container.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface GasCanisterContainer {
    int NON_EMPTY_PACK = 1;
    int NON_EMPTY_CANISTER = 0;
    int EMPTY_PACK = -1;
    int EMPTY_CANISTER = -2;

    boolean isEmpty();

    @SuppressWarnings("unused")
    boolean isFull();

    boolean isGasValid(int tank, GasStack stack);

    GasStack drain(int tank, GasStack resource, GasAction action);

    GasStack drain(int tank, long maxDrain, GasAction action);

    GasStack getGasInTank(int tank);

    /** Higher values are tried first within sources ordered by container priority, not ahead of equipped-slot sources. */
    int getPriority();

    int getTanks();

    /** Returns the backing stack itself. Supply lookups use stack identity to avoid counting the same item twice. */
    ItemStack getContainer();

    /** Returns item representations of the stored gas for filters and logistics requests, not items to extract. */
    List<ItemStack> createVirtualItems();

    /** Controls whether the gas injection chamber may fill this container. Other fill operations use their own rules. */
    default InjectionMode getInjectionMode() {
        return InjectionMode.ALLOW;
    }

    long fill(int tank, GasStack resource, GasAction action);

    /**
     * Return true only if this tank can undo a drain through {@link #restoreDrainedGas(int, GasStack, GasAction)},
     * restoring the original gas, components and amount. Accepting ordinary fills alone does not guarantee recovery.
     */
    default boolean supportsExactDrainRecovery(int tank) {
        return false;
    }

    /** Returns the amount restored to the same tank when undoing a drain. The default uses an ordinary fill. */
    default long restoreDrainedGas(int tank, GasStack resource, GasAction action) {
        return fill(tank, resource, action);
    }

    long getTankVolume(int tank);

    long getTankMaxPressurePa(int tank);

    default long getTankPressurePa(int tank) {
        return GasPressure.pressure(getGasInTank(tank).getAmount(), getTankVolume(tank));
    }

    default PressureModel getTankPressureModel(int tank) {
        return PressureModel.VARIABLE;
    }

    default long getTankMaxAmount(int tank) {
        return GasPressure.amount(getTankVolume(tank), getTankMaxPressurePa(tank));
    }

    /** Writes pending changes to the backing stack so that a fresh capability lookup sees the updated contents. */
    void save();

    enum InjectionMode {
        ALLOW,
        DENY
    }
}
