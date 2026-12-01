package net.ty.createcraftedbeginning.content.airtights.creativeairtighttank;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Block;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CreativeAirtightTankMovementBehaviour implements MovementBehaviour {
    public static void registerMovementCheck(Block block) {
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> {
            if (!state.is(block) || !(level.getBlockEntity(pos) instanceof CreativeAirtightTankBlockEntity tank) || tank.isController() || tank.getControllerBE() != null) {
                return CheckResult.PASS;
            }

            return CheckResult.FAIL;
        });
    }

    @Override
    public boolean mustTickWhileDisabled() {
        return true;
    }
}
