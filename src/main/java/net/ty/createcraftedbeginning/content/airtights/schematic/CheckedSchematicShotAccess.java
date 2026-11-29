package net.ty.createcraftedbeginning.content.airtights.schematic;

import net.minecraft.MethodsReturnNonnullByDefault;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public interface CheckedSchematicShotAccess {
    void ccb$deferPayment();

    boolean ccb$isPaymentDeferred();
}
