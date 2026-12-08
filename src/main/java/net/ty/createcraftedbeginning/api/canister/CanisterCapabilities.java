package net.ty.createcraftedbeginning.api.canister;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CanisterCapabilities {
    /**
     * Exposes a gas container on an item stack. Hatches recognize the stack only if this capability
     * returns an {@link AirtightHatchCanister}; installation also depends on the hatch and the canister contents.
     */
    public static final ItemCapability<GasCanisterContainer, @Nullable Void> ITEM = ItemCapability.createVoid(CCBAPI.asResource("gas_canister_container"), GasCanisterContainer.class);

    private CanisterCapabilities() {
    }
}
