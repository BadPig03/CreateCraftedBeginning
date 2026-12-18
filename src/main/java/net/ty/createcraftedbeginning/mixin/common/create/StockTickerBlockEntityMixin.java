package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlockEntity;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = StockTickerBlockEntity.class, remap = false)
public abstract class StockTickerBlockEntityMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "isKeeperPresent", at = @At(value = "INVOKE", target = "Lcom/tterrag/registrate/util/entry/BlockEntityEntry;is(Lnet/minecraft/world/level/block/entity/BlockEntity;)Z"))
    private boolean ccb$isKeeperPresent(BlockEntityEntry<?> entry, @Nullable BlockEntity blockEntity, Operation<Boolean> original) {
        return original.call(entry, blockEntity) || entry == AllBlockEntityTypes.HEATER && (blockEntity instanceof BreezeCoolerBlockEntity || blockEntity instanceof MagmaCubeBurnerBlockEntity);
    }
}
