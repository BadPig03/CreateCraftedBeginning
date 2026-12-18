package net.ty.createcraftedbeginning.mixin.common.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerPlayer;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightboots.upgrades.StompUpgrade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @SuppressWarnings("DataFlowIssue")
    @ModifyArg(method = "doCheckFallDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;checkFallDamage(DZLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)V"), index = 0)
    private double ccb$doCheckFallDamage(double dy, @Local(argsOnly = true, ordinal = 0) double dx, @Local(argsOnly = true, ordinal = 2) double dz) {
        if (StompUpgrade.INSTANCE.tryStomp((ServerPlayer) (Object) this, dx, dy, dz)) {
            return 0;
        }

        return dy;
    }
}
