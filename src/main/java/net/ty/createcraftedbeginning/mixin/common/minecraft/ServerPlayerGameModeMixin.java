package net.ty.createcraftedbeginning.mixin.common.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillControls;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillMining;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.DrillMiningProgressAccess;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin implements DrillMiningProgressAccess {
    @Shadow
    protected ServerLevel level;
    @Shadow
    @Final
    protected ServerPlayer player;
    @Shadow
    private boolean isDestroyingBlock;
    @Shadow
    private boolean hasDelayedDestroy;
    @Shadow
    private BlockPos destroyPos;
    @Shadow
    private BlockPos delayedDestroyPos;
    @Shadow
    private int lastSentState;
    @Unique
    private boolean ccb$requiresNewMiningStart;

    @Override
    public void ccb$resetDrillMiningProgress() {
        if (isDestroyingBlock) {
            level.destroyBlockProgress(player.getId(), destroyPos, -1);
        }
        if (hasDelayedDestroy) {
            level.destroyBlockProgress(player.getId(), delayedDestroyPos, -1);
        }
        isDestroyingBlock = false;
        hasDelayedDestroy = false;
        lastSentState = -1;
        ccb$requiresNewMiningStart = true;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ccb$tick(CallbackInfo callback) {
        AirtightHandheldDrillControls.validateServerState(player);
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void ccb$handleBlockBreakAction$head(BlockPos pos, Action action, Direction direction, int maxBuildHeight, int sequence, CallbackInfo callback) {
        if (!ccb$requiresNewMiningStart || action != Action.STOP_DESTROY_BLOCK && action != Action.ABORT_DESTROY_BLOCK) {
            return;
        }

        callback.cancel();
    }

    @Inject(method = "handleBlockBreakAction", at = @At("RETURN"))
    private void ccb$handleBlockBreakAction$return(BlockPos pos, Action action, Direction direction, int maxBuildHeight, int sequence, CallbackInfo callback) {
        if (!ccb$requiresNewMiningStart || action != Action.START_DESTROY_BLOCK || !isDestroyingBlock) {
            return;
        }

        ccb$requiresNewMiningStart = false;
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void ccb$destroyBlock$capture(BlockPos pos, CallbackInfoReturnable<Boolean> callback, @Share("ccb$drill") LocalRef<ItemStack> held, @Share("ccb$level") LocalRef<ServerLevel> source) {
        ItemStack drill = player.getMainHandItem();
        if (player.isCreative() || !drill.is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
            return;
        }

        held.set(drill);
        source.set(level);
    }

    @Inject(method = "destroyBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;playerWillDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/level/block/state/BlockState;"), cancellable = true)
    private void ccb$destroyBlock$harvest(BlockPos pos, CallbackInfoReturnable<Boolean> callback, @Local(ordinal = 0) BlockState state, @Share("ccb$drill") LocalRef<ItemStack> held, @Share("ccb$level") LocalRef<ServerLevel> source) {
        ItemStack drill = held.get();
        if (drill == null) {
            return;
        }

        callback.setReturnValue(AirtightHandheldDrillMining.mineBlock(drill, source.get(), state, pos, player, (actual, canHarvest) -> removeBlock(pos, actual, canHarvest)));
    }

    @SuppressWarnings("MethodMayBeStatic")
    @Shadow
    private boolean removeBlock(BlockPos pos, BlockState state, boolean canHarvest) {
        throw new AssertionError();
    }
}
