package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletBlock;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletIntegration;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletUpdates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = BoilerData.class, remap = false)
public abstract class BoilerDataMixin {
    @Unique
    private int ccb$attachedSteamOutlets;

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "evaluate", at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/BlockEntry;has(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 0))
    private boolean ccb$evaluate$hasSteamEngine(BlockEntry<?> entry, BlockState state, Operation<Boolean> original, @Local Direction direction, @Local Level level, @Local(ordinal = 1) BlockPos tankPos, @Share("ccb$outlets") LocalIntRef outlets) {
        boolean originalResult = original.call(entry, state);
        if (entry != AllBlocks.STEAM_ENGINE) {
            return originalResult;
        }

        BoilerSteamOutletIntegration.markVerified();
        if (!BoilerSteamOutletBlock.isActive(state)) {
            return originalResult;
        }

        if (SteamEngineBlock.getFacing(state) == direction) {
            outlets.set(outlets.get() + 1);
            BoilerSteamOutletUpdates.confirmCountedOutlet(level, tankPos, direction);
        }

        return true;
    }

    @ModifyReturnValue(method = "evaluate", at = @At("RETURN"))
    private boolean ccb$evaluate$return(boolean original, @Share("ccb$outlets") LocalIntRef outlets) {
        int count = outlets.get();
        boolean changed = count != ccb$attachedSteamOutlets;
        ccb$attachedSteamOutlets = BoilerSteamOutletIntegration.isVerified() ? count : 0;
        return original || changed;
    }
}
