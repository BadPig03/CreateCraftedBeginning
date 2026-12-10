package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeItem;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeRemoval;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeSlots;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelBlock.class, remap = false)
public abstract class FactoryPanelBlockMixin {
    @WrapOperation(method = "lambda$setPlacedBy$1", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlockEntity;addPanel(Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlock$PanelSlot;Ljava/util/UUID;)Z"))
    private static boolean ccb$setPlacedBy$addPanel(FactoryPanelBlockEntity host, PanelSlot slot, UUID network, Operation<Boolean> original, @Local ItemStack stack) {
        GasGaugeSlots.preparePlacement(host, slot, stack.getItem() instanceof GasGaugeItem);
        return original.call(host, slot, network);
    }

    @WrapOperation(method = "lambda$tryDestroySubPanelFirst$3", at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/BlockEntry;asStack()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack ccb$tryDestroySubPanelFirst$drop(BlockEntry<?> entry, Operation<ItemStack> original, @Local(argsOnly = true) FactoryPanelBlockEntity host, @Local(argsOnly = true) PanelSlot slot) {
        if (host.panels.get(slot) instanceof GasFactoryGaugeBehaviour) {
            return CCBItems.GAS_FACTORY_GAUGE.asStack();
        }

        return original.call(entry);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = {"useItemOn", "canBeReplaced"}, at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/BlockEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean ccb$useItemOn$canBeReplaced(BlockEntry<?> entry, ItemStack stack, Operation<Boolean> original) {
        return stack.getItem() instanceof GasGaugeItem || original.call(entry, stack);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = {"lambda$useItemOn$2", "getStateForPlacement"}, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlockEntity;addPanel(Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBlock$PanelSlot;Ljava/util/UUID;)Z"))
    private boolean ccb$getStateForPlacement$addPanel(FactoryPanelBlockEntity host, PanelSlot slot, UUID network, Operation<Boolean> original, @Local ItemStack stack) {
        GasGaugeSlots.preparePlacement(host, slot, stack.getItem() instanceof GasGaugeItem);
        return original.call(host, slot, network);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "onSneakWrenched", at = @At("HEAD"), cancellable = true)
    private void ccb$onSneakWrenched(BlockState state, UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
        if (!GasGaugeRemoval.targetsGas(context)) {
            return;
        }

        callback.setReturnValue(GasGaugeRemoval.remove(state, context));
    }

    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "setPlacedBy", at = @At("TAIL"))
    private void ccb$setPlacedBy$owner(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity owner, ItemStack stack, CallbackInfo callback) {
        CCBAdvancementBehaviour.setPlacedBy(level, pos, owner);
    }
}
