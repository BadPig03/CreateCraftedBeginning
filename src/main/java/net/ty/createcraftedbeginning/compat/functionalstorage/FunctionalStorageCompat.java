package net.ty.createcraftedbeginning.compat.functionalstorage;

import com.buuz135.functionalstorage.FunctionalStorage;
import com.hrznstudio.titanium.nbthandler.NBTManager;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.compat.functionalstorage.registry.CCBFunctionalStorageBlockEntities;
import net.ty.createcraftedbeginning.compat.functionalstorage.registry.CCBFunctionalStorageBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FunctionalStorageCompat {
    private FunctionalStorageCompat() {
    }

    public static void register() {
        CCBFunctionalStorageBlocks.register();
        CCBFunctionalStorageBlockEntities.register();
        NBTManager.getInstance().scanTileClassForAnnotations(GasDrawerBlockEntity.class);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        GasDrawerBlockEntity.registerCapabilities(event);
        ControllerGasHandler.registerCapabilities(event);
    }

    public static boolean supportsAirtightHatch(Block block) {
        return block instanceof GasDrawerBlock || block == FunctionalStorage.DRAWER_CONTROLLER.block().get() || block == FunctionalStorage.FRAMED_DRAWER_CONTROLLER.block().get() || block == FunctionalStorage.CONTROLLER_EXTENSION.block().get() || block == FunctionalStorage.FRAMED_CONTROLLER_EXTENSION.block().get();
    }
}
