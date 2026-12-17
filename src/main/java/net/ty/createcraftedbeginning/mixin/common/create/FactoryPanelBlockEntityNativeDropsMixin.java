package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelBlockEntity.class, remap = false)
public abstract class FactoryPanelBlockEntityNativeDropsMixin {
    @SuppressWarnings("DataFlowIssue")
    @WrapOperation(method = "destroy", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V"))
    private void ccb$destroy(Level level, BlockPos pos, ItemStack extra, Operation<Void> original) {
        FactoryPanelBlockEntity host = (FactoryPanelBlockEntity) (Object) this;
        if (host.panels.values().stream().noneMatch(panel -> panel instanceof GasFactoryGaugeBehaviour && panel.isActive())) {
            original.call(level, pos, extra);
            return;
        }

        boolean first = true;
        for (FactoryPanelBehaviour panel : host.panels.values()) {
            if (!panel.isActive()) {
                continue;
            }

            if (first) {
                first = false;
                continue;
            }

            ItemStack drop = panel instanceof GasFactoryGaugeBehaviour ? CCBItems.GAS_FACTORY_GAUGE.asStack() : AllBlocks.FACTORY_GAUGE.asStack();
            original.call(level, pos, drop);
        }
    }
}
