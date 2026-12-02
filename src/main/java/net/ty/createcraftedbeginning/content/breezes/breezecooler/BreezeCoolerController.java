package net.ty.createcraftedbeginning.content.breezes.breezecooler;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.createmod.ponder.api.level.PonderLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlock.FrostLevel;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerBlockEntity.CoolantType;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.coolerstates.CreativeCoolerState;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.coolerstates.InactiveCoolerState;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBItemTags;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BreezeCoolerController {
    private static final int COOLING_STATE_SYNC_INTERVAL = 20;
    private static final int COOLING_EFFECT_INTERVAL = 10;
    private final BreezeCoolerBlockEntity cooler;
    private boolean stockKeeper;
    private long lastCoolingEffectTime = Long.MIN_VALUE;

    BreezeCoolerController(BreezeCoolerBlockEntity cooler) {
        this.cooler = cooler;
    }

    static @Nullable StockTickerBlockEntity findStockTicker(@Nullable Level level, BlockPos pos) {
        if (level == null) {
            return null;
        }

        for (Direction direction : Iterate.horizontalDirections) {
            BlockPos neighbor = pos.relative(direction);
            if (!level.isLoaded(neighbor) || !AllBlocks.STOCK_TICKER.has(level.getBlockState(neighbor))) {
                continue;
            }

            if (!(level.getBlockEntity(neighbor) instanceof StockTickerBlockEntity ticker)) {
                continue;
            }

            return ticker;
        }
        return null;
    }

    void tick() {
        Level level = cooler.getLevel();
        if (level == null) {
            return;
        }

        if (level.isClientSide && !cooler.isVirtual()) {
            cooler.runClientTicker();
            return;
        }

        if (!cooler.getCurrentState().tick(cooler) || !level.isClientSide) {
            return;
        }

        cooler.runClientTicker();
    }

    void lazyTick() {
        stockKeeper = findStockTicker(cooler.getLevel(), cooler.getBlockPos()) != null;
    }

    void onLoad() {
        Level level = cooler.getLevel();
        if (level == null) {
            return;
        }

        if (level.isClientSide) {
            cooler.refreshClientCoolingPredictionBase();
            return;
        }

        syncFrostLevelBlockState();
    }

    void onStateChanged() {
        cooler.setChanged();
        Level level = cooler.getLevel();
        if (level == null || level.isClientSide && !cooler.isVirtual()) {
            return;
        }

        syncFrostLevelBlockState();
        cooler.notifyUpdate();
    }

    boolean tryUpdateCoolantByItem(ItemStack stack, boolean forceOverflow, boolean simulate) {
        Level level = cooler.getLevel();
        boolean isClientPrediction = level != null && level.isClientSide && !cooler.isVirtual();
        if (stack.is(CCBItems.CREATIVE_ICE_CREAM)) {
            if (simulate || isClientPrediction) {
                return true;
            }

            CoolantType nextCoolantType = CreativeCoolerState.getNextCoolantType(cooler.getCurrentState().getCoolantType());
            cooler.setCoolerState(nextCoolantType == CoolantType.NONE ? new InactiveCoolerState() : new CreativeCoolerState(nextCoolantType));
            cooler.spawnParticleBurst();
            cooler.playSound();
            return true;
        }

        InteractionResult insertResult = cooler.getCurrentState().onItemInsert(cooler, stack, forceOverflow, simulate || isClientPrediction);
        if (insertResult != InteractionResult.SUCCESS) {
            return false;
        }

        if (simulate || isClientPrediction) {
            return true;
        }

        if (level != null && !level.isClientSide && stack.is(CCBItemTags.ICE_CREAMS.tag)) {
            cooler.getAdvancementBehaviour().awardPlayer(CCBAdvancements.FROZEN_AMBROSIA);
        }
        return true;
    }

    void onCoolingTimeChanged(CoolingSyncMode syncMode) {
        if (syncMode == CoolingSyncMode.IMMEDIATE) {
            cooler.notifyUpdate();
            return;
        }

        syncCoolingProgress();
    }

    void playCoolingEffects() {
        Level level = cooler.getLevel();
        if (level == null) {
            return;
        }

        long gameTime = level.getGameTime();
        if (lastCoolingEffectTime != Long.MIN_VALUE && gameTime - lastCoolingEffectTime < COOLING_EFFECT_INTERVAL) {
            return;
        }

        lastCoolingEffectTime = gameTime;
        cooler.playSound();
        cooler.spawnParticleBurst();
    }

    void switchToChilledState() {
        if (!(cooler.getLevel() instanceof PonderLevel)) {
            return;
        }

        cooler.setCoolerState(new CreativeCoolerState(CoolantType.NORMAL));
        cooler.spawnParticleBurst();
    }

    boolean isStockKeeper() {
        return stockKeeper;
    }

    void syncFrostLevelBlockState() {
        Level level = cooler.getLevel();
        if (level == null) {
            return;
        }

        BlockState currentState = cooler.getBlockState();
        FrostLevel frostLevel = cooler.getCurrentState().getFrostLevel();
        if (currentState.getValue(BreezeCoolerBlock.FROST_LEVEL) == frostLevel) {
            return;
        }

        BlockPos pos = cooler.getBlockPos();
        level.setBlockAndUpdate(pos, currentState.setValue(BreezeCoolerBlock.FROST_LEVEL, frostLevel));
        if (level.isClientSide || !(level.getBlockEntity(pos.above()) instanceof BasinBlockEntity basin)) {
            return;
        }

        basin.notifyChangeOfContents();
    }

    private void syncCoolingProgress() {
        Level level = cooler.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }

        cooler.setChanged();
        long syncPhase = level.getGameTime() + cooler.getBlockPos().asLong();
        if (syncPhase % COOLING_STATE_SYNC_INTERVAL != 0) {
            return;
        }

        cooler.sendData();
    }

    public enum CoolingSyncMode {
        IMMEDIATE,
        PERIODIC
    }
}
