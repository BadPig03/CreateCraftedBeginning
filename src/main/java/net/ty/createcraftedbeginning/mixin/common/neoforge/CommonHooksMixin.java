package net.ty.createcraftedbeginning.mixin.common.neoforge;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags.Items;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerInstrumentPanelItem;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerPlacement;
import net.ty.createcraftedbeginning.content.airtights.airtighthatch.AirtightHatchBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentBlock;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletBlock;
import net.ty.createcraftedbeginning.content.airtights.creativeairtighttank.CreativeAirtightTankBlock;
import net.ty.createcraftedbeginning.content.airtights.creativegascanister.CreativeGasCanisterBlock;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterBlock;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBlock;
import net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber.GasInjectionChamberBlock;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackageMachineBlock;
import net.ty.createcraftedbeginning.content.airtights.portablegasinterface.PortableGasInterfaceBlock;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineBlock;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineNozzleBlock;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineStructuralBlock;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsBlock;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlock;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.EmptyBreezeCoolerBlock;
import net.ty.createcraftedbeginning.content.crates.CrateBlock;
import net.ty.createcraftedbeginning.content.opticalpower.amethystantenna.AmethystAntennaBlock;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageBlock;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelBlock;
import net.ty.createcraftedbeginning.content.opticalpower.amethystlens.AmethystLensBlock;
import net.ty.createcraftedbeginning.content.opticalpower.amethystmirror.AmethystMirrorBlock;
import net.ty.createcraftedbeginning.content.opticalpower.amethystsoundsuppressor.AmethystSoundSuppressorBlock;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.ChunkStabilizerBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlock;
import net.ty.createcraftedbeginning.content.opticalpower.opticalfiber.OpticalFiberBlock;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberBlock;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = CommonHooks.class, remap = false)
public abstract class CommonHooksMixin {
    @WrapMethod(method = "onPlaceItemIntoWorld")
    private static InteractionResult ccb$onPlaceItemIntoWorld$settlement(UseOnContext context, Operation<InteractionResult> original) {
        if (context.getItemInHand().getItem() instanceof AirtightFractionationTowerInstrumentPanelItem) {
            return AirtightFractionationTowerPlacement.usePanel(context, () -> original.call(context));
        }

        Player player = context.getPlayer();
        if (player == null) {
            return original.call(context);
        }

        boolean sneaking = player.isShiftKeyDown();
        if (!sneaking && !context.getItemInHand().is(Items.TOOLS_WRENCH)) {
            return original.call(context);
        }

        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        Block block = state.getBlock();
        if (block instanceof SmartAirtightPipeBlock) {
            return WrenchRemoval.useItem(context, () -> original.call(context));
        }
        if (!sneaking) {
            return original.call(context);
        }

        if (block instanceof ChunkStabilizerBlock || block instanceof LaserEmitterBlock || block instanceof OpticalFiberBlock || block instanceof PhotothermalChamberBlock || block instanceof TeslaTurbineBlock || block instanceof TeslaTurbineStructuralBlock || block instanceof TeslaTurbineNozzleBlock) {
            return WrenchRemoval.useItem(context, () -> original.call(context));
        }
        if (block instanceof CrateBlock<?> || block instanceof AmethystAntennaBlock || block instanceof AmethystCaptureCageBlock || block instanceof AmethystCollectorPanelBlock || block instanceof AmethystLensBlock || block instanceof AmethystMirrorBlock || block instanceof AmethystSoundSuppressorBlock || block instanceof PortableGasInterfaceBlock || block instanceof AirVentBlock || block instanceof AirtightBasinBlock || block instanceof AirtightTankBlock || block instanceof CreativeAirtightTankBlock || block instanceof GasCanisterBlock || block instanceof GasPackageMachineBlock || block instanceof GasFactoryGaugeBlock || block instanceof CreativeGasCanisterBlock || block instanceof GasInjectionChamberBlock || block instanceof BellowsBlock || block instanceof BreezeChamberBlock || block instanceof BreezeCoolerBlock || block instanceof EmptyBreezeCoolerBlock || block instanceof AirtightHatchBlock || block instanceof AirtightValveBlock || block instanceof BoilerSteamOutletBlock || block instanceof AirtightPressureReducingValveBlock || block instanceof AirtightRegulatorPumpBlock || AirtightPumpBlock.isMechanicalPump(block) || block instanceof AirtightPipeBlock && !state.getValue(AirtightPipeBlock.CASED)) {
            return WrenchRemoval.useItem(context, () -> original.call(context));
        }

        return original.call(context);
    }

    @WrapOperation(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/util/BlockSnapshot;restore(I)Z"))
    private static boolean ccb$onPlaceItemIntoWorld$restore(BlockSnapshot snapshot, int flags, Operation<Boolean> original, @Local(argsOnly = true) UseOnContext context) {
        return AirtightFractionationTowerPlacement.ownsRestore(context, snapshot) || original.call(snapshot, flags);
    }

    @Inject(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V", ordinal = 0, shift = Shift.AFTER))
    private static void ccb$onPlaceItemIntoWorld$restoreEventCount(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        AirtightFractionationTowerPlacement.useEventCount(context, true);
    }

    @Inject(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V", ordinal = 1, shift = Shift.AFTER))
    private static void ccb$onPlaceItemIntoWorld$applyAcceptedCount(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        AirtightFractionationTowerPlacement.useEventCount(context, false);
    }
}
