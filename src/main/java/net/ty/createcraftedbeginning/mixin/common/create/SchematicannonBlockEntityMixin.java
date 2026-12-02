package net.ty.createcraftedbeginning.mixin.common.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.SchematicPrinter.PrintStage;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForBlockState;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity.State;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerSchematic;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicLanding;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicLanding.Pause;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicPlacement;
import net.ty.createcraftedbeginning.content.airtights.schematic.CheckedSchematicShotAccess;
import net.ty.createcraftedbeginning.mixin.common.accessor.SchematicPrinterAccessor;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = SchematicannonBlockEntity.class, remap = false)
public abstract class SchematicannonBlockEntityMixin {
    @Unique
    private static final String COMPOUND_KEY_STATUS = "Status";

    @Unique
    private boolean ccb$waitingForCheckedShot;
    @Unique
    private boolean ccb$retryCurrentTarget;

    @Unique
    private static boolean ccb$isStructureBlockedStatus(String status) {
        return AirtightSchematicLanding.BLOCKED_STATUS.equals(status) || AirtightSchematicLanding.TOWER_FINISHER_BLOCKED_STATUS.equals(status);
    }

    @Shadow
    protected abstract boolean grabItemsFromAttachedInventories(StackRequirement requirement, boolean simulate);

    @SuppressWarnings("MethodMayBeStatic")
    @Inject(method = "write", at = @At("RETURN"))
    private void ccb$write(CompoundTag compoundTag, Provider provider, boolean clientPacket, CallbackInfo callback) {
        if (!clientPacket || !ccb$isStructureBlockedStatus(compoundTag.getString(COMPOUND_KEY_STATUS))) {
            return;
        }

        compoundTag.putString(COMPOUND_KEY_STATUS, "paused");
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "tickPrinter", at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/schematics/cannon/SchematicannonBlockEntity;blockSkipped:Z", opcode = Opcodes.PUTFIELD, ordinal = 0, shift = Shift.AFTER), cancellable = true)
    private void ccb$tickPrinter$beforeAdvance(CallbackInfo callback) {
        SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
        boolean waitingForClearance = cannon.state == State.PAUSED && ccb$isStructureBlockedStatus(cannon.statusMsg) && !cannon.inventory.getStackInSlot(0).isEmpty();
        if (!ccb$waitingForCheckedShot && !waitingForClearance) {
            return;
        }

        callback.cancel();
    }

    @WrapOperation(method = "tickPrinter", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/SchematicPrinter;advanceCurrentPos()Z"))
    private boolean ccb$tickPrinter$advance(SchematicPrinter printer, Operation<Boolean> original) {
        if (!ccb$retryCurrentTarget) {
            return original.call(printer);
        }

        ccb$retryCurrentTarget = false;
        return true;
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "tickPrinter", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/SchematicPrinter;getCurrentRequirement()Lcom/simibubi/create/content/schematics/requirement/ItemRequirement;"), cancellable = true)
    private void ccb$tickPrinter$beforeTargetSkip(CallbackInfo callback) {
        SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
        SchematicPrinter printer = cannon.printer;
        if (printer.getPrintStage() == PrintStage.ENTITIES) {
            return;
        }

        BlockPos target = Objects.requireNonNull(printer.getCurrentTarget());
        SchematicLevel layout = ((SchematicPrinterAccessor) printer).ccb$getBlockReader();
        Level level = Objects.requireNonNull(cannon.getLevel());
        if (!AirtightFractionationTowerSchematic.hasUnformedShellAtFinisher(level, target, layout.getBlockEntity(target))) {
            return;
        }

        ccb$pauseAtTarget(cannon, AirtightSchematicLanding.TOWER_FINISHER_BLOCKED_STATUS, ItemStack.EMPTY);
        callback.cancel();
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "tickPrinter", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/requirement/ItemRequirement;getRequiredItems()Ljava/util/List;"), cancellable = true)
    private void ccb$tickPrinter$beforeMaterials(CallbackInfo callback, @Share("checkedShot") LocalBooleanRef checkedShot) {
        ccb$retryCurrentTarget = false;
        SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
        SchematicPrinter printer = cannon.printer;
        if (printer.getPrintStage() == PrintStage.ENTITIES) {
            return;
        }

        BlockPos target = Objects.requireNonNull(printer.getCurrentTarget());
        SchematicLevel layout = ((SchematicPrinterAccessor) printer).ccb$getBlockReader();
        BlockState state = layout.getBlockState(target);
        if (!AirtightSchematicPlacement.requiresStructureCheck(state.getBlock())) {
            return;
        }

        Level level = Objects.requireNonNull(cannon.getLevel());
        BlockEntity plan = layout.getBlockEntity(target);
        if (AirtightSchematicPlacement.findCannonObstruction(level, target, state, plan) != null) {
            ccb$pauseAtTarget(cannon, AirtightSchematicLanding.BLOCKED_STATUS, ItemStack.EMPTY);
            callback.cancel();
            return;
        }

        checkedShot.set(true);
    }

    @SuppressWarnings("MethodMayBeStatic")
    @WrapOperation(method = "tickPrinter", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/cannon/SchematicannonBlockEntity;grabItemsFromAttachedInventories(Lcom/simibubi/create/content/schematics/requirement/ItemRequirement$StackRequirement;Z)Z", ordinal = 1))
    private boolean ccb$tickPrinter$consumeMaterials(SchematicannonBlockEntity cannon, StackRequirement requirement, boolean simulate, Operation<Boolean> original, @Share("checkedShot") LocalBooleanRef checkedShot) {
        return checkedShot.get() || original.call(cannon, requirement, simulate);
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "tickPrinter", at = @At("TAIL"))
    private void ccb$tickPrinter$afterLaunch(CallbackInfo callback, @Share("checkedShot") LocalBooleanRef checkedShot) {
        if (!checkedShot.get()) {
            return;
        }

        SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
        LaunchedItem launched = cannon.flyingBlocks.getLast();
        CheckedSchematicShotAccess access = (CheckedSchematicShotAccess) launched;
        access.ccb$deferPayment();
        cannon.remainingFuel++;
        cannon.blocksPlaced--;
        cannon.setChanged();
    }

    @SuppressWarnings("DataFlowIssue")
    @Inject(method = "tickFlyingBlocks", at = @At("HEAD"))
    private void ccb$tickFlyingBlocks$beforeUpdate(CallbackInfo callback) {
        SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
        ccb$waitingForCheckedShot = cannon.flyingBlocks.stream().anyMatch(shot -> shot instanceof CheckedSchematicShotAccess access && access.ccb$isPaymentDeferred());
    }

    @SuppressWarnings("DataFlowIssue")
    @WrapOperation(method = "tickFlyingBlocks", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/schematics/cannon/LaunchedItem;update(Lnet/minecraft/world/level/Level;)Z"))
    private boolean ccb$tickFlyingBlocks$landing(LaunchedItem launched, Level level, Operation<Boolean> original) {
        if (level.isClientSide || launched.ticksRemaining > 0 || !(launched instanceof ForBlockState shot) || !(launched instanceof CheckedSchematicShotAccess access) || !access.ccb$isPaymentDeferred()) {
            return original.call(launched, level);
        }

        SchematicannonBlockEntity cannon = (SchematicannonBlockEntity) (Object) this;
        cannon.sendUpdate = true;
        cannon.setChanged();
        if (cannon.state == State.STOPPED || cannon.inventory.getStackInSlot(0).isEmpty()) {
            return true;
        }

        Pause pause = AirtightSchematicLanding.landCheckedShot(cannon, level, shot, material -> grabItemsFromAttachedInventories(material, true));
        if (pause != null) {
            ccb$pauseAtTarget(cannon, pause.status(), pause.missingItem());
        }

        return true;
    }

    @Inject(method = "resetPrinter", at = @At("HEAD"))
    private void ccb$resetPrinter(CallbackInfo callback) {
        ccb$retryCurrentTarget = false;
    }

    @Unique
    private void ccb$pauseAtTarget(SchematicannonBlockEntity cannon, String status, ItemStack missing) {
        ccb$retryCurrentTarget = cannon.printer.isLoaded();
        cannon.missingItem = null;
        if (ccb$retryCurrentTarget && !missing.isEmpty()) {
            cannon.missingItem = missing;
        }
        cannon.state = State.PAUSED;
        cannon.statusMsg = status;
        cannon.sendUpdate = true;
        cannon.setChanged();
    }
}
