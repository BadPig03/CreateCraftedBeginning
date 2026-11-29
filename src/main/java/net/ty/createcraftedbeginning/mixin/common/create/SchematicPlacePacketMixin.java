package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.SchematicPrinter.BlockTargetHandler;
import com.simibubi.create.content.schematics.SchematicPrinter.EntityTargetHandler;
import com.simibubi.create.content.schematics.packet.SchematicPlacePacket;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlock;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicLanding;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicPlacement;
import net.ty.createcraftedbeginning.mixin.common.accessor.SchematicPrinterAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = SchematicPlacePacket.class, remap = false)
public abstract class SchematicPlacePacketMixin {
    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "handle(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/SchematicPrinter;isLoaded()Z"), cancellable = true)
    private void ccb$handle$beforePlacement(ServerPlayer player, CallbackInfo callback, @Local SchematicPrinter printer) {
        if (!printer.isLoaded() || printer.isErrored()) {
            return;
        }

        Level level = player.level();
        BlockPos obstruction = AirtightSchematicPlacement.findCreativeObstruction(level, ((SchematicPrinterAccessor) printer).ccb$getBlockReader(), printer.getAnchor(), target -> printer.shouldPlaceBlock(level, (pos, state, entity, current, other, solid) -> true, target));
        if (obstruction == null) {
            return;
        }

        player.displayClientMessage(Component.translatable("createcraftedbeginning.schematic.machine_blocked", obstruction.toShortString()), true);
        callback.cancel();
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "handle(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/SchematicPrinter;handleCurrentTarget(Lcom/simibubi/create/content/schematics/SchematicPrinter$BlockTargetHandler;Lcom/simibubi/create/content/schematics/SchematicPrinter$EntityTargetHandler;)V"))
    private void ccb$handle$placeTower(SchematicPrinter printer, BlockTargetHandler blocks, EntityTargetHandler entities, Operation<Void> original, @Local(argsOnly = true) ServerPlayer player) {
        original.call(printer, (BlockTargetHandler) (pos, state, plan) -> {
            if (!(state.getBlock() instanceof AirtightFractionationTowerBlock)) {
                blocks.handle(pos, state, plan);
                return;
            }
            if (AirtightSchematicLanding.placeCreativeTower(player.level(), pos, state, plan)) {
                return;
            }

            player.displayClientMessage(Component.translatable("createcraftedbeginning.schematic.machine_blocked", pos.toShortString()), true);
        }, entities);
    }
}
