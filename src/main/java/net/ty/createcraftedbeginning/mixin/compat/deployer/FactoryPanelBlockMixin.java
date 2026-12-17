package net.ty.createcraftedbeginning.mixin.compat.deployer;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.ty.createcraftedbeginning.compat.CCBCompatBootstrap;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidLogisticsGaugeCompat;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelBlock.class, priority = 1100, remap = false)
public abstract class FactoryPanelBlockMixin {
    @Unique
    private static ItemStack ccb$resolveGaugeStack(FactoryPanelBehaviour panel, ItemStack original) {
        if (panel instanceof GasFactoryGaugeBehaviour) {
            return original.transmuteCopy(CCBItems.GAS_FACTORY_GAUGE.get(), 1);
        }
        if (!CCBCompatBootstrap.hasFactoryGaugeApi()) {
            return original;
        }

        return FluidLogisticsGaugeCompat.resolveResourceGaugeStack(panel, original);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @ModifyExpressionValue(method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)Ljava/util/List;", at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/BlockEntry;asStack()Lnet/minecraft/world/item/ItemStack;"), require = 1, allow = 1)
    private ItemStack ccb$getDrops(ItemStack original, @Local FactoryPanelBehaviour panel) {
        return ccb$resolveGaugeStack(panel, original);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @ModifyReturnValue(method = "getCloneItemStack(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private ItemStack ccb$getCloneItemStack(ItemStack original, BlockState state, @Nullable HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (target == null || !AllBlocks.FACTORY_GAUGE.isIn(original) || !(level.getBlockEntity(pos) instanceof FactoryPanelBlockEntity host)) {
            return original;
        }

        FactoryPanelBehaviour panel = host.panels.get(FactoryPanelBlock.getTargetedSlot(pos, state, target.getLocation()));
        if (panel == null || !panel.isActive()) {
            return original;
        }
        if (panel instanceof AbstractPanelBehaviourAccessor custom && CCBCompatBootstrap.hasFactoryGaugeApi()) {
            return custom.ccb$getItem().getDefaultInstance();
        }

        return ccb$resolveGaugeStack(panel, original);
    }
}
