package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberBasinIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = BasinBlockEntity.class, remap = false)
public abstract class BasinBlockEntityMixin {
    @SuppressWarnings("ConstantValue")
    @ModifyArg(method = "addBehaviours", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/fluid/SmartFluidTankBehaviour;<init>(Lcom/simibubi/create/foundation/blockEntity/behaviour/BehaviourType;Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;IIZ)V"), index = 3, require = 2)
    private int ccb$addBehaviours(int capacity) {
        if (!((Object) this instanceof AirtightBasinBlockEntity)) {
            return capacity;
        }

        return AirtightBasinBlockEntity.FLUID_TANK_CAPACITY_MB;
    }

    @SuppressWarnings("DataFlowIssue")
    @ModifyExpressionValue(method = "createFluidParticles", at = @At(value = "CONSTANT", args = "floatValue=2000.0"))
    private float ccb$createFluidParticles(float capacity) {
        return AirtightBasinBlockEntity.getFluidSurfaceCapacity((BasinBlockEntity) (Object) this, capacity);
    }

    @SuppressWarnings("DataFlowIssue")
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;getOperator()Ljava/util/Optional;"), require = 0)
    private Optional<BasinOperatingBlockEntity> ccb$tick(Optional<BasinOperatingBlockEntity> operator) {
        BasinOperatingBlockEntity machine = operator.orElse(null);
        if (machine instanceof MechanicalMixerBlockEntity || machine instanceof MechanicalPressBlockEntity) {
            return operator;
        }

        GasInjectionChamberBasinIntegration.onBasinContentsChanged((BasinBlockEntity) (Object) this);
        return operator;
    }
}
