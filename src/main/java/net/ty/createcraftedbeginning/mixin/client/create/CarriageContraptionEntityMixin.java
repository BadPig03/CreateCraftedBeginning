package net.ty.createcraftedbeginning.mixin.client.create;

import com.simibubi.create.content.contraptions.render.ClientContraption;
import com.simibubi.create.content.trains.entity.Carriage.DimensionalCarriageEntity;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.FastColor.ARGB32;
import net.ty.createcraftedbeginning.content.end.endwarpgate.trains.GateCarriageAccess;
import net.ty.createcraftedbeginning.content.end.endwarpgate.trains.GateCarriagePivot;
import net.ty.createcraftedbeginning.content.end.endwarpgate.trains.GateCarriageView;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = CarriageContraptionEntity.class, remap = false)
abstract class CarriageContraptionEntityMixin implements GateCarriageAccess {
    @Unique
    private static final int GATE_PARTICLE_COLOR = 0x164C49;

    @Unique
    private volatile @Nullable Boolean ccb$endGateSeam;

    @Override
    public ClientContraption ccb$createCarriageView(CarriageContraption contraption, boolean spawnedAtEndGate) {
        return new GateCarriageView(contraption, () -> Objects.requireNonNullElse(ccb$endGateSeam, spawnedAtEndGate));
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "updateRenderedPortalCutoff", at = @At("RETURN"))
    private void ccb$updateRenderedPortalCutoff(CallbackInfo callback) {
        CarriageContraptionEntity entity = (CarriageContraptionEntity) (Object) this;
        if (entity.validForRender && entity.getContraption() instanceof CarriageContraption contraption && contraption.notInPortal()) {
            ccb$endGateSeam = false;
            return;
        }

        Boolean gate = GateCarriagePivot.isEndGate(entity);
        if (gate == null) {
            return;
        }

        ccb$endGateSeam = gate;
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "spawnPortalParticles", at = @At("HEAD"))
    private void ccb$spawnPortalParticles$head(DimensionalCarriageEntity dimensional, CallbackInfo callback) {
        CarriageContraptionEntity entity = (CarriageContraptionEntity) (Object) this;
        Boolean gate = GateCarriagePivot.isEndGate(entity.level(), dimensional.pivot);
        if (gate == null || gate.equals(ccb$endGateSeam)) {
            return;
        }

        ccb$endGateSeam = gate;
        if (!(entity.getContraption() instanceof CarriageContraption contraption) || contraption.notInPortal()) {
            return;
        }

        contraption.invalidateClientContraptionStructure();
    }

    @ModifyArgs(method = "spawnPortalParticles", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/trains/CubeParticleData;<init>(FFFFIZ)V"))
    private void ccb$spawnPortalParticles$color(Args args) {
        if (!Boolean.TRUE.equals(ccb$endGateSeam)) {
            return;
        }

        args.set(0, ARGB32.red(GATE_PARTICLE_COLOR) / 255.0f);
        args.set(1, ARGB32.green(GATE_PARTICLE_COLOR) / 255.0f);
        args.set(2, ARGB32.blue(GATE_PARTICLE_COLOR) / 255.0f);
    }
}
