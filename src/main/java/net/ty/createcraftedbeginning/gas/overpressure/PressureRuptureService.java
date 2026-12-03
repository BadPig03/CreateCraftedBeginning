package net.ty.createcraftedbeginning.gas.overpressure;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.config.CCBGas.PressureRupture;
import net.ty.createcraftedbeginning.foundation.transaction.SettlementFailures;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PressureRuptureService {
    private static final double MULTIBLOCK_STRENGTH_SCALE = 1.5;

    private PressureRuptureService() {
    }

    public static void rupture(Level level, BlockPos rupturePos, GasPressureCompartment failedCompartment) {
        if (level.isClientSide) {
            return;
        }

        List<GasReleaseRequest> releases = new ArrayList<>(1);
        drainFailedCompartment(rupturePos, failedCompartment, releases);
        PressureRupture config = CCBConfig.server().gas.pressureRupture;
        GasReleaseService.releaseAll(level, releases, config.explosionStrength.getF() > 0);
        createMechanicalBlast(level, rupturePos.getCenter(), config.explosionStrength.getF());
        level.destroyBlock(rupturePos, false);
    }

    public static void drainFailedCompartment(BlockPos source, GasPressureCompartment compartment, List<GasReleaseRequest> releases) {
        long amount = compartment.getStoredAmount();
        if (amount <= 0) {
            return;
        }

        long pressure = compartment.getPressurePa();
        GasStack gas = compartment.drain(amount, GasAction.EXECUTE);
        if (gas.isEmpty()) {
            return;
        }

        releases.add(GasReleaseRequest.radial(gas, source, GasReleaseCause.RUPTURE, pressure));
    }

    public static void finishMultiblockRupture(Level level, List<GasReleaseRequest> releases, Vec3 center, int blockCount) {
        boolean blastEnabled = CCBConfig.server().gas.pressureRupture.explosionStrength.getF() > 0;
        if (!blastEnabled) {
            GasReleaseService.releaseAll(level, releases, false);
            return;
        }

        SettlementFailures failures = new SettlementFailures();
        failures.run(() -> GasReleaseService.releaseAll(level, releases, true));
        float strength = (float) (1 + MULTIBLOCK_STRENGTH_SCALE * (Math.cbrt(blockCount) - 1));
        failures.run(() -> createMechanicalBlast(level, center, strength));
        failures.throwIfPresent();
    }

    private static void createMechanicalBlast(Level level, Vec3 center, float strength) {
        if (strength <= 0) {
            return;
        }

        PressureRupture config = CCBConfig.server().gas.pressureRupture;
        ExplosionInteraction interaction = config.explosionDamagesSurroundingBlocks.get() ? ExplosionInteraction.BLOCK : ExplosionInteraction.NONE;
        level.explode(null, center.x(), center.y(), center.z(), strength, false, interaction);
    }
}
