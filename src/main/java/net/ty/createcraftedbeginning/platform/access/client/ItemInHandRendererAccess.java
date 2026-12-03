package net.ty.createcraftedbeginning.platform.access.client;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface ItemInHandRendererAccess {
    @SuppressWarnings("EmptyMethod")
    ItemStack ccb$getMainHandItem();

    @SuppressWarnings("EmptyMethod")
    ItemStack ccb$getOffHandItem();
}
