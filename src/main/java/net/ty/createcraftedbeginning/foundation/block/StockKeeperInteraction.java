package net.ty.createcraftedbeginning.foundation.block;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import com.simibubi.create.content.logistics.stockTicker.StockTickerInteractionHandler;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class StockKeeperInteraction {
    private StockKeeperInteraction() {
    }

    public static boolean hasTicker(@Nullable Level level, BlockPos pos) {
        return findTicker(level, pos) != null;
    }

    public static boolean tryInteract(Player player, Level level, BlockPos pos) {
        StockTickerBlockEntity ticker = findTicker(level, pos);
        if (ticker == null) {
            return false;
        }

        StockTickerInteractionHandler.interactWithLogisticsManagerAt(player, level, ticker.getBlockPos());
        return true;
    }

    private static @Nullable StockTickerBlockEntity findTicker(@Nullable Level level, BlockPos pos) {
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
}
