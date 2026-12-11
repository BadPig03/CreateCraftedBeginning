package net.ty.createcraftedbeginning.content.airtights;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MachineGasVenting {
    private MachineGasVenting() {
    }

    public static boolean tryVentAll(Level level, BlockHitResult hit, ItemStack stack, GasStorageHandler storage) {
        if (!stack.is(CCBItems.GAS_CANISTER.get()) || !stack.getOrDefault(CCBDataComponents.CANISTER_CONTAINER_CONTENTS, GasStack.EMPTY).isEmpty()) {
            return false;
        }

        if (level.isClientSide) {
            return true;
        }

        BlockPos port = hit.getBlockPos();
        Direction face = hit.getDirection();
        List<GasReleaseRequest> releases = new ArrayList<>();
        for (int tank = 0, count = storage.getTanks(); tank < count; tank++) {
            GasPressureCompartment compartment = storage.getPressureCompartment(tank);
            long amount = compartment.getStoredAmount();
            if (amount == 0) {
                continue;
            }

            long pressurePa = compartment.getPressurePa();
            GasStack drained = compartment.drain(amount, GasAction.EXECUTE);
            if (drained.isEmpty()) {
                continue;
            }

            releases.add(GasReleaseRequest.directional(drained, port, face, GasReleaseCause.MANUAL_VENT, pressurePa));
        }
        GasReleaseService.releaseAll(level, releases);
        return true;
    }
}
