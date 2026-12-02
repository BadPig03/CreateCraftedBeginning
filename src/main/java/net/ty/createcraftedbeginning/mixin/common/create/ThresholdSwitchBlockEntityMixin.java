package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressStructuralShaftBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = ThresholdSwitchBlockEntity.class, remap = false)
public abstract class ThresholdSwitchBlockEntityMixin extends SmartBlockEntity {
    private ThresholdSwitchBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    protected abstract BlockPos getTargetPos();

    @Inject(method = "getDisplayItemForScreen", at = @At("HEAD"), cancellable = true)
    private void ccb$getDisplayItemForScreen(CallbackInfoReturnable<ItemStack> callback) {
        Level level = getLevel();
        if (level == null) {
            return;
        }

        BlockPos pos = getTargetPos();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        switch (blockEntity) {
            case AirtightReactorKettleStructuralBlockEntity ignored when AirtightReactorKettleStructuralBlockEntity.canStore(level.getBlockState(pos)) -> callback.setReturnValue(new ItemStack(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK));
            case AirtightForgingPressStructuralBlockEntity ignored when AirtightForgingPressStructuralBlockEntity.isLowerStore(level.getBlockState(pos)) -> callback.setReturnValue(new ItemStack(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK));
            case AirtightForgingPressStructuralShaftBlockEntity ignored when AirtightForgingPressStructuralShaftBlockEntity.isUpperStore(level.getBlockState(pos)) -> callback.setReturnValue(new ItemStack(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK));
            case null, default -> {
            }
        }
    }
}
