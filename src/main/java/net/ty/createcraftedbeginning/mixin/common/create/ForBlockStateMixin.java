package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForBlockState;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.content.airtights.schematic.CheckedSchematicShotAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = ForBlockState.class, remap = false)
public abstract class ForBlockStateMixin implements CheckedSchematicShotAccess {
    @Unique
    private static final String COMPOUND_KEY_CCB_DEFERRED_PAYMENT = "CcbDeferredPayment";

    @Unique
    private boolean ccb$deferredPayment;

    @Override
    public void ccb$deferPayment() {
        ccb$deferredPayment = true;
    }

    @Override
    public boolean ccb$isPaymentDeferred() {
        return ccb$deferredPayment;
    }

    @Inject(method = "serializeNBT", at = @At("RETURN"))
    private void ccb$serializeNBT(Provider registries, CallbackInfoReturnable<CompoundTag> callback) {
        if (!ccb$deferredPayment) {
            return;
        }

        callback.getReturnValue().putBoolean(COMPOUND_KEY_CCB_DEFERRED_PAYMENT, true);
    }

    @Inject(method = "readNBT", at = @At("TAIL"))
    private void ccb$readNBT(CompoundTag tag, Provider registries, HolderGetter<Block> blocks, CallbackInfo callback) {
        ccb$deferredPayment = tag.getBoolean(COMPOUND_KEY_CCB_DEFERRED_PAYMENT);
    }
}
