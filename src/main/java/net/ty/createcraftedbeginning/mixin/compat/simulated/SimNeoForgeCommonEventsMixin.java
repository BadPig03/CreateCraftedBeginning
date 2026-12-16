package net.ty.createcraftedbeginning.mixin.compat.simulated;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.neoforge.events.SimNeoForgeCommonEvents", remap = false)
public abstract class SimNeoForgeCommonEventsMixin {
    @WrapWithCondition(method = "onLivingEntityUseItem", at = @At(value = "INVOKE", target = "Ldev/simulated_team/simulated/events/SimulatedCommonClientEvents;useItemOnAirEvent(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)V"), require = 0)
    private static boolean ccb$onLivingEntityUseItem$clientOnly(Level level, Player player, ItemStack stack, InteractionHand hand) {
        return level.isClientSide();
    }
}
