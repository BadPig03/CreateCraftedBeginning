package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.schematics.SchematicPrinter;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerSchematic;
import net.ty.createcraftedbeginning.content.airtights.teslaturbinenozzle.TeslaTurbineNozzleBlock;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = SchematicPrinter.class, remap = false)
public abstract class SchematicPrinterMixin {
    @Inject(method = "shouldDeferBlock", at = @At("HEAD"), cancellable = true)
    private static void ccb$shouldDeferBlock(BlockState state, CallbackInfoReturnable<Boolean> callback) {
        if (!(state.getBlock() instanceof TeslaTurbineNozzleBlock)) {
            return;
        }

        callback.setReturnValue(true);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "loadSchematic", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z"))
    private boolean ccb$loadSchematic(StructureTemplate template, ServerLevelAccessor world, BlockPos anchor, BlockPos pivot, StructurePlaceSettings settings, RandomSource random, int flags, Operation<Boolean> original) {
        boolean placed = original.call(template, world, anchor, pivot, settings, random, flags);
        if (!placed || !(world instanceof SchematicLevel layout)) {
            return placed;
        }

        AirtightFractionationTowerSchematic.prepare(layout, template.filterBlocks(anchor, settings, CCBBlocks.AIRTIGHT_FRACTIONATION_TOWER_BLOCK.get()));
        return true;
    }
}
