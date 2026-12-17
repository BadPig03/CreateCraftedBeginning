package net.ty.createcraftedbeginning.mixin.compat.deployer;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Pseudo
@Mixin(targets = "net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour", remap = false)
public interface AbstractPanelBehaviourAccessor {
    @Invoker("getItem")
    Item ccb$getItem();
}
