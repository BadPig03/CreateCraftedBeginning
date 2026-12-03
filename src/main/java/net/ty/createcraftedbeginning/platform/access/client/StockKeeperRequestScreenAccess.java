package net.ty.createcraftedbeginning.platform.access.client;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface StockKeeperRequestScreenAccess {
    @SuppressWarnings("EmptyMethod")
    StockTickerBlockEntity ccb$getBlockEntity();

    @SuppressWarnings("EmptyMethod")
    @Nullable BigItemStack ccb$getOrderForItem(ItemStack stack);
}
