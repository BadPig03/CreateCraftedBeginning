package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.contraptions.render.ClientContraption;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.crates.FilteredCrateMountedItemStorage;
import net.ty.createcraftedbeginning.content.end.endwarpgate.trains.GateCarriageAccess;
import net.ty.createcraftedbeginning.content.end.endwarpgate.trains.GateCarriagePivot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = CarriageContraption.class, remap = false)
abstract class CarriageContraptionMixin {
    @Unique
    private static final String COMPOUND_KEY_END_GATE = "CCBEndGateSeam";

    @Unique
    private boolean ccb$spawnedAtEndGate;

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "writeNBT", at = @At("RETURN"))
    private void ccb$writeNBT(Provider registries, boolean spawnPacket, CallbackInfoReturnable<CompoundTag> callback) {
        CarriageContraption contraption = (CarriageContraption) (Object) this;
        if (!spawnPacket || !(contraption.entity instanceof CarriageContraptionEntity entity) || !(entity.level() instanceof ServerLevel) || !Boolean.TRUE.equals(GateCarriagePivot.isEndGate(entity))) {
            return;
        }

        callback.getReturnValue().putBoolean(COMPOUND_KEY_END_GATE, true);
    }

    @Inject(method = "readNBT", at = @At("RETURN"))
    private void ccb$readNBT(Level level, CompoundTag tag, boolean spawnData, CallbackInfo callback) {
        ccb$spawnedAtEndGate = spawnData && tag.getBoolean(COMPOUND_KEY_END_GATE);
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "createClientContraption", at = @At("HEAD"), cancellable = true)
    private void ccb$createClientContraption(CallbackInfoReturnable<ClientContraption> callback) {
        CarriageContraption contraption = (CarriageContraption) (Object) this;
        if (!(contraption.entity instanceof GateCarriageAccess access)) {
            return;
        }

        callback.setReturnValue(access.ccb$createCarriageView(contraption, ccb$spawnedAtEndGate));
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "swapStorageAfterAssembly", at = @At("RETURN"))
    private void ccb$swapStorageAfterAssembly(CarriageContraptionEntity entity, CallbackInfo callback) {
        CarriageContraption contraption = (CarriageContraption) (Object) this;
        FilteredCrateMountedItemStorage.bindLevel(contraption.getStorage(), entity.level());
    }
}
