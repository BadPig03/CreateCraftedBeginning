package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeSlots;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerBlock;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelBlockEntity.class, remap = false)
public abstract class FactoryPanelBlockEntityMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "lazyTick", at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/BlockEntry;has(Lnet/minecraft/world/level/block/state/BlockState;)Z", ordinal = 1))
    private boolean ccb$lazyTick(BlockEntry<?> entry, BlockState state, Operation<Boolean> original) {
        return original.call(entry, state) || state.getBlock() instanceof GasUnpackagerBlock;
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void ccb$addBehaviours(List<BlockEntityBehaviour> behaviours, CallbackInfo callback) {
        behaviours.add(new CCBAdvancementBehaviour((FactoryPanelBlockEntity) (Object) this, CCBAdvancements.SMART_GAS_COLLECTION));
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "read", at = @At("HEAD"))
    private void ccb$read(CompoundTag tag, Provider registries, boolean clientPacket, CallbackInfo callback) {
        FactoryPanelBlockEntity host = (FactoryPanelBlockEntity) (Object) this;
        for (PanelSlot slot : PanelSlot.values()) {
            GasGaugeSlots.restore(host, slot, tag.getCompound(slot.getSerializedName()));
        }
    }

    @SuppressWarnings("DataFlowIssue")
    @WrapMethod(method = {"remove", "destroy"})
    private void ccb$remove$destroy(Operation<Void> original) {
        FactoryPanelBlockEntity host = (FactoryPanelBlockEntity) (Object) this;
        Level level = host.getLevel();
        if (level == null || host.panels.values().stream().noneMatch(panel -> panel instanceof GasFactoryGaugeBehaviour && panel.isActive())) {
            original.call();
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, host.getBlockPos(), original::call);
    }
}
