package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserRuntime;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalInputs.Light;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PhotothermalChamberController {
    private static final double TICK_SECONDS = 0.05;
    private static final int HEAT_SYNC_INTERVAL_TICKS = 5;

    private final PhotothermalChamberBlockEntity chamber;
    private final PhotothermalHeatState heatState = new PhotothermalHeatState();
    private long settledTick = Long.MIN_VALUE;
    private double receivedFluxLm;
    private double offeredFluxLm;
    private double availableFluxLm;
    private int illuminatedPorts;
    private int targetProgress;

    PhotothermalChamberController(PhotothermalChamberBlockEntity chamber) {
        this.chamber = chamber;
    }

    void tickServer() {
        if (!(chamber.getLevel() instanceof ServerLevel level) || chamber.isRemoved()) {
            return;
        }

        long gameTime = level.getGameTime();
        if (gameTime == settledTick) {
            return;
        }

        settledTick = gameTime;
        Light light = StraightLaserRuntime.lightAt(level, chamber.getBlockPos());

        double previousReceivedFluxLm = receivedFluxLm;
        double previousOfferedFluxLm = offeredFluxLm;
        double previousAvailableFluxLm = availableFluxLm;
        double previousQuantityLumenSeconds = heatState.getQuantityLumenSeconds();
        int previousIlluminatedPorts = illuminatedPorts;
        int previousTargetProgress = targetProgress;
        illuminatedPorts = light.portMask();
        offeredFluxLm = light.fluxLm();
        availableFluxLm = offeredFluxLm;
        targetProgress = light.targetProgress();
        int previousHeatProgress = heatState.getHeatProgress();
        receivedFluxLm = Math.min(availableFluxLm, (PhotothermalHeatState.CAPACITY_LUMEN_SECONDS - previousQuantityLumenSeconds) / TICK_SECONDS);
        heatState.tick(targetProgress, receivedFluxLm * TICK_SECONDS, availableFluxLm);
        HeatLevel outputHeatLevel = switch (heatState.getHeatLevel()) {
            case PhotothermalHeatState.HEATED -> HeatLevel.KINDLED;
            case PhotothermalHeatState.SUPERHEATED -> HeatLevel.SEETHING;
            default -> HeatLevel.NONE;
        };
        BlockState state = chamber.getBlockState();
        if (state.getValue(BlazeBurnerBlock.HEAT_LEVEL) != outputHeatLevel) {
            level.setBlockAndUpdate(chamber.getBlockPos(), state.setValue(BlazeBurnerBlock.HEAT_LEVEL, outputHeatLevel));
            chamber.notifyUpdate();
            awardAdvancements(level, outputHeatLevel);
            return;
        }

        awardAdvancements(level, outputHeatLevel);
        int heatProgress = heatState.getHeatProgress();
        boolean heatProgressChanged = previousHeatProgress != heatProgress;
        boolean heatStateChanged = heatProgressChanged || previousQuantityLumenSeconds != heatState.getQuantityLumenSeconds();
        if (heatStateChanged) {
            chamber.setChanged();
        }

        boolean illuminationChanged = previousIlluminatedPorts != illuminatedPorts || previousReceivedFluxLm != receivedFluxLm || previousOfferedFluxLm != offeredFluxLm || previousAvailableFluxLm != availableFluxLm || previousTargetProgress != targetProgress;
        boolean reachedHeatTarget = heatProgressChanged && heatProgress == targetProgress;
        boolean periodicHeatSync = heatStateChanged && gameTime % HEAT_SYNC_INTERVAL_TICKS == 0;
        if (!illuminationChanged && !reachedHeatTarget && !periodicHeatSync) {
            return;
        }

        chamber.sendData();
    }

    void restoreIllumination(int targetProgress, int illuminatedPorts) {
        this.targetProgress = targetProgress;
        this.illuminatedPorts = illuminatedPorts;
    }

    void restoreFlux(double receivedFluxLm, double offeredFluxLm, double availableFluxLm) {
        this.receivedFluxLm = receivedFluxLm;
        this.offeredFluxLm = offeredFluxLm;
        this.availableFluxLm = availableFluxLm;
    }

    PhotothermalHeatState getHeatState() {
        return heatState;
    }

    int getIlluminatedPorts() {
        return illuminatedPorts;
    }

    boolean isPortIlluminated(PhotothermalChamberPort port) {
        return (illuminatedPorts & port.getMask()) != 0;
    }

    double getReceivedFluxLm() {
        return receivedFluxLm;
    }

    double getOfferedFluxLm() {
        return offeredFluxLm;
    }

    double getAvailableFluxLm() {
        return availableFluxLm;
    }

    int getTargetProgress() {
        return targetProgress;
    }

    int getHeatLevel() {
        return heatState.getHeatLevel();
    }

    private void awardAdvancements(Level level, HeatLevel outputHeatLevel) {
        if (outputHeatLevel != HeatLevel.KINDLED && outputHeatLevel != HeatLevel.SEETHING) {
            return;
        }

        CCBAdvancementBehaviour advancement = chamber.getBehaviour(CCBAdvancementBehaviour.TYPE);
        if (advancement == null || advancement.getPlayer() == null) {
            return;
        }

        if (outputHeatLevel == HeatLevel.SEETHING) {
            advancement.awardPlayer(CCBAdvancements.SOLAR_COOKER);
        }

        BlockPos basinPos = chamber.getBlockPos().above();
        if (!level.isLoaded(basinPos) || !(level.getBlockEntity(basinPos) instanceof BasinBlockEntity)) {
            return;
        }

        advancement.awardPlayer(CCBAdvancements.RENEWABLE_BLAZE);
    }
}
