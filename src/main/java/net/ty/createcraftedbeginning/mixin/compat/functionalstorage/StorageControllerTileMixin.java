package net.ty.createcraftedbeginning.mixin.compat.functionalstorage;

import com.buuz135.functionalstorage.block.tile.StorageControllerTile;
import com.buuz135.functionalstorage.util.ConnectedDrawers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.compat.functionalstorage.ControllerGasHandler;
import net.ty.createcraftedbeginning.compat.functionalstorage.access.GasConnectedDrawersAccess;
import net.ty.createcraftedbeginning.compat.functionalstorage.access.GasControllerAccess;
import net.ty.createcraftedbeginning.gas.network.GasContactDependencies;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = StorageControllerTile.class, remap = false)
public abstract class StorageControllerTileMixin implements GasControllerAccess, GasContactDependencies {
    @Shadow
    protected ConnectedDrawers connectedDrawers;

    @Unique
    private final ControllerGasHandler ccb$gasHandler = new ControllerGasHandler();

    @Override
    public GasHandler ccb$getGasHandler() {
        return ccb$gasHandler;
    }

    @Override
    public void collectGasContactDependencies(Consumer<BlockPos> watch) {
        for (long packed : connectedDrawers.getConnectedDrawers()) {
            watch.accept(BlockPos.of(packed));
        }
    }

    @ModifyExpressionValue(method = "serverTick", at = @At(value = "INVOKE", target = "Lcom/buuz135/functionalstorage/util/ConnectedDrawers;getExtensions()I"))
    private int ccb$serverTick(int original) {
        return original + ((GasConnectedDrawersAccess) connectedDrawers).ccb$getGasHandlers().size();
    }
}
