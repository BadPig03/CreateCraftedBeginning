package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import net.minecraft.MethodsReturnNonnullByDefault;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshState extends FilterMeshSlot {
    private boolean clientLocked;

    public boolean isClientLocked() {
        return clientLocked;
    }

    public void setClientLocked(boolean clientLocked) {
        this.clientLocked = clientLocked;
    }
}
