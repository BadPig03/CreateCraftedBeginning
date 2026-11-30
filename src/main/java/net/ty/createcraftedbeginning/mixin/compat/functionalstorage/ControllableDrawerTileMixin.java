package net.ty.createcraftedbeginning.mixin.compat.functionalstorage;

import com.buuz135.functionalstorage.block.tile.ControllableDrawerTile;
import com.buuz135.functionalstorage.block.tile.StorageControllerExtensionTile;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.gas.network.GasContactDependencies;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = ControllableDrawerTile.class, remap = false)
public abstract class ControllableDrawerTileMixin implements GasContactDependencies {
    @SuppressWarnings("ConstantValue")
    @Override
    public void collectGasContactDependencies(Consumer<BlockPos> watch) {
        if (!((Object) this instanceof StorageControllerExtensionTile<?> extension)) {
            return;
        }

        BlockPos controller = extension.getControllerPos();
        if (controller == null) {
            return;
        }

        watch.accept(controller);
        if (!(extension.getLevel() instanceof ServerLevel server) || !GasNetworkChunks.isLoaded(server, controller) || !(server.getBlockEntity(controller) instanceof GasContactDependencies dependencies)) {
            return;
        }

        dependencies.collectGasContactDependencies(watch);
    }

    @SuppressWarnings("ConstantValue")
    @Inject(method = {"setControllerPos", "clearControllerPos"}, at = @At("RETURN"))
    private void ccb$controllerChanged(CallbackInfo callback) {
        if (!((Object) this instanceof StorageControllerExtensionTile<?> extension) || !(extension.getLevel() instanceof ServerLevel server)) {
            return;
        }

        SegmentGasNetworkRuntime.connectionChanged(server, extension.getBlockPos());
    }
}
