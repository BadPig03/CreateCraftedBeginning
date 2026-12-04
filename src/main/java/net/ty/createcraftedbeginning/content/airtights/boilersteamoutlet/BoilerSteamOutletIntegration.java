package net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BoilerSteamOutletIntegration {
    public static final int INCOMPLETE_SCAN = -1;
    public static final int FULL_LOAD_STEAM_PER_TICK = 256;

    private static volatile boolean verified;
    private static volatile boolean verificationAttempted;

    private BoilerSteamOutletIntegration() {
    }

    public static void markVerified() {
        verified = true;
    }

    public static boolean isVerified() {
        return verified;
    }

    public static int scanAttachedSteamOutlets(FluidTankBlockEntity controllerTank) {
        Level level = controllerTank.getLevel();
        if (level == null) {
            return 0;
        }

        int attachedSteamOutletCount = 0;
        BlockPos controllerPos = controllerTank.getBlockPos();
        int height = controllerTank.getHeight();
        int width = controllerTank.getWidth();
        for (int yOffset = 0; yOffset < height; yOffset++) {
            for (int xOffset = 0; xOffset < width; xOffset++) {
                for (int zOffset = 0; zOffset < width; zOffset++) {
                    BlockPos tankPos = controllerPos.offset(xOffset, yOffset, zOffset);
                    if (!level.isOutsideBuildHeight(tankPos) && !level.isLoaded(tankPos)) {
                        return INCOMPLETE_SCAN;
                    }

                    if (!FluidTankBlock.isTank(level.getBlockState(tankPos))) {
                        continue;
                    }

                    for (Direction outletDirection : Iterate.directions) {
                        BlockPos neighbor = tankPos.relative(outletDirection);
                        if (!level.isOutsideBuildHeight(neighbor) && !level.isLoaded(neighbor)) {
                            return INCOMPLETE_SCAN;
                        }

                        BlockState adjacentState = level.getBlockState(neighbor);
                        if (!BoilerSteamOutletBlock.isActive(adjacentState) || BoilerSteamOutletBlock.getFacing(adjacentState) != outletDirection) {
                            continue;
                        }

                        attachedSteamOutletCount++;
                    }
                }
            }
        }
        return attachedSteamOutletCount;
    }

    static @Nullable FluidTankBlockEntity findControllerTank(Level level, BlockPos tankPos) {
        if (!level.isLoaded(tankPos) || !(level.getBlockEntity(tankPos) instanceof FluidTankBlockEntity tank) || !level.isLoaded(tank.getController())) {
            return null;
        }

        return tank.getControllerBE();
    }

    static boolean isScanAreaLoaded(Level level, FluidTankBlockEntity controllerTank) {
        BlockPos origin = controllerTank.getBlockPos();
        int width = controllerTank.getWidth();
        for (int x = -1; x <= width; x++) {
            for (int z = -1; z <= width; z++) {
                if ((x == -1 || x == width) && (z == -1 || z == width)) {
                    continue;
                }

                if (!level.isLoaded(origin.offset(x, 0, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    static synchronized boolean ensureVerified(FluidTankBlockEntity controllerTank) {
        if (verified) {
            return true;
        }

        Level level = controllerTank.getLevel();
        if (verificationAttempted || level == null || !isScanAreaLoaded(level, controllerTank)) {
            return false;
        }

        verificationAttempted = true;
        controllerTank.updateBoilerState();
        if (verified) {
            return true;
        }

        CCBAPI.LOGGER.error("Boiler steam outlet integration with Create's BoilerData is unavailable.");
        return false;
    }
}
