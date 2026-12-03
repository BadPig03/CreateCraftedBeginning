package net.ty.createcraftedbeginning.foundation.transaction;

import net.minecraft.MethodsReturnNonnullByDefault;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SettlementFailures {
    private @Nullable Throwable first;

    public void run(Runnable step) {
        attempt(() -> {
            step.run();
            return true;
        });
    }

    public boolean attempt(BooleanSupplier step) {
        try {
            return step.getAsBoolean();
        }
        catch (RuntimeException | Error failure) {
            if (first == null) {
                first = failure;
            }
            else if (first != failure) {
                first.addSuppressed(failure);
            }
            return false;
        }
    }

    public void throwIfPresent() {
        if (first == null) {
            return;
        }

        if (first instanceof RuntimeException failure) {
            throw failure;
        }

        throw (Error) first;
    }
}
