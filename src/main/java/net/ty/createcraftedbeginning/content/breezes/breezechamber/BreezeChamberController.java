package net.ty.createcraftedbeginning.content.breezes.breezechamber;

import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlock;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock.WindLevel;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlockEntity.ChargerType;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberGasProcessor.PortState;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.chamberstates.CreativeChamberState;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipeLookup;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipeLookup.WindChargingData;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BreezeChamberController {
    private static final int WIND_STATE_SYNC_INTERVAL = 20;
    private final BreezeChamberBlockEntity chamber;
    private @Nullable PortState lastPortState;
    private int previousWindLevel = -1;

    BreezeChamberController(BreezeChamberBlockEntity chamber) {
        this.chamber = chamber;
    }

    void tick() {
        Level level = chamber.getLevel();
        if (level == null) {
            return;
        }

        chamber.getChamberStateInternal().tick(chamber);
        if (!level.isClientSide) {
            chamber.getFluidTankInternal().feed(level);
            updateAirtightAssemblyDriver();
            updateGasCapabilityState();
            return;
        }

        chamber.runClientTicker();
    }

    void lazyTick() {
        Level level = chamber.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        BlockState blockState = chamber.getBlockState();
        if (!(blockState.getBlock() instanceof BreezeChamberBlock block)) {
            return;
        }

        BlockPos pos = chamber.getBlockPos();
        if (block.canSurvive(blockState, level, pos)) {
            return;
        }

        level.destroyBlock(pos, true);
    }

    void onLoad() {
        Level level = chamber.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        syncWindLevelBlockState();
        updateAirtightAssemblyDriver();
        updateGasCapabilityState();
    }

    void onStateChanged() {
        chamber.setChanged();
        Level level = chamber.getLevel();
        if (level == null || level.isClientSide && !chamber.isVirtual()) {
            return;
        }

        syncWindLevelBlockState();
        updateAirtightAssemblyDriver();
        chamber.notifyUpdate();
    }

    InteractionResultHolder<ItemStack> tryUpdateChargerByItem(ItemStack stack, boolean forceOverflow, boolean simulate) {
        Level level = chamber.getLevel();
        if (level == null) {
            return InteractionResultHolder.fail(ItemStack.EMPTY);
        }

        WindChargingData chargingData = WindChargingRecipeLookup.resolveWindChargingData(level, stack);
        InteractionResult interactionResult = chamber.getChamberStateInternal().onItemInsert(chamber, stack, chargingData, forceOverflow, simulate);
        if (interactionResult != InteractionResult.SUCCESS) {
            return InteractionResultHolder.fail(ItemStack.EMPTY);
        }

        return InteractionResultHolder.success(chargingData.recipeResult().copy());
    }

    void syncWindProgress() {
        Level level = chamber.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        chamber.setChanged();
        long syncPhase = level.getGameTime() + chamber.getBlockPos().asLong();
        if (Mth.positiveModulo(syncPhase, WIND_STATE_SYNC_INTERVAL) != 0) {
            return;
        }

        chamber.notifyUpdate();
    }

    void switchToGaleState() {
        if (!(chamber.getLevel() instanceof PonderLevel)) {
            return;
        }

        chamber.setChamberState(new CreativeChamberState(ChargerType.NORMAL));
        chamber.spawnParticleBurst(false);
    }

    void switchToIllState() {
        if (!(chamber.getLevel() instanceof PonderLevel)) {
            return;
        }

        chamber.setChamberState(new CreativeChamberState(ChargerType.BAD));
        chamber.spawnParticleBurst(true);
    }

    private void syncWindLevelBlockState() {
        Level level = chamber.getLevel();
        if (level == null) {
            return;
        }

        BlockState blockState = chamber.getBlockState();
        WindLevel windLevel = chamber.getChamberStateInternal().getWindLevel();
        if (blockState.getValue(BreezeChamberBlock.WIND_LEVEL) == windLevel) {
            return;
        }

        level.setBlockAndUpdate(chamber.getBlockPos(), blockState.setValue(BreezeChamberBlock.WIND_LEVEL, windLevel));
    }

    private void updateGasCapabilityState() {
        if (!(chamber.getLevel() instanceof ServerLevel level)) {
            return;
        }

        PortState state = chamber.getGasProcessorInternal().portState();
        PortState previous = lastPortState;
        lastPortState = state;
        if (previous == null || previous == state) {
            return;
        }
        level.invalidateCapabilities(chamber.getBlockPos());
        SegmentGasNetworkRuntime.connectionChanged(level, chamber.getBlockPos());
    }

    private void updateAirtightAssemblyDriver() {
        Level level = chamber.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        int windLevel = chamber.getWindRemainingLevel();
        if (windLevel == previousWindLevel) {
            return;
        }

        previousWindLevel = windLevel;
        AirtightTankBlock.updateTankState(level, chamber.getBlockPos().below());
    }
}
