package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import net.createmod.catnip.math.VecHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.content.airtights.gasexchangechamber.GasExchangeChamberWait.PressureWarning;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshTooltip;
import net.ty.createcraftedbeginning.content.particles.ColoredBreezeCloudParticleType.ColoredBreezeCloudParticleOptions;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.gas.visual.OverpressureTooltips;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasExchangeChamberDisplay {
    private final GasExchangeChamberBlockEntity chamber;
    private PressureWarning pressureWarning = PressureWarning.NONE;

    GasExchangeChamberDisplay(GasExchangeChamberBlockEntity chamber) {
        this.chamber = chamber;
    }

    boolean addToGoggleTooltip(List<Component> tooltip) {
        if (chamber.getLevel() == null) {
            return false;
        }

        GasStorageHandler gasHandler = chamber.getGasTankBehaviour().getPrimaryHandler();
        GasUnitsTooltips.addContainer(tooltip, gasHandler, false, chamber.getGasStorageReadout());
        OverpressureTooltips.addContainerStatus(tooltip, chamber.getOverpressureBehaviour(), gasHandler);
        FilterMeshTooltip.addToGoggles(tooltip, chamber.getInstalledFilter(), true);
        return true;
    }

    boolean addToTooltip(List<Component> tooltip) {
        if (chamber.getLevel() == null) {
            return false;
        }

        String warning;
        if (chamber.hasInstalledFilter()) {
            if (FilterMeshItem.getFanProcessingTypeId(chamber.getInstalledFilter()).flatMap(FilterMeshItem::findFanProcessingType).isEmpty() || chamber.getFanProcessingTicks() > 0) {
                return false;
            }

            warning = "gui.gas_exchange_chamber.low_pressure";
        }
        else {
            if (pressureWarning == PressureWarning.NONE || chamber.isExtracting() != (pressureWarning == PressureWarning.EXTRACTION_HIGH)) {
                return false;
            }

            warning = pressureWarning == PressureWarning.INJECTION_LOW ? "gui.gas_exchange_chamber.injection_low_pressure" : "gui.gas_exchange_chamber.high_pressure";
        }

        CCBLang.translate("gui.warning").style(ChatFormatting.GOLD).forGoggles(tooltip);
        CCBLang.addToGoggles(tooltip, warning);
        return true;
    }

    PressureWarning getPressureWarning() {
        return pressureWarning;
    }

    void setPressureWarning(PressureWarning warning) {
        pressureWarning = warning;
    }

    int getMaxValue() {
        return GasUnits.toInt(chamber.getGasTankBehaviour().getPrimaryHandler().getMaxAmount());
    }

    int getCurrentValue() {
        return GasUnits.toInt(chamber.getGasTankBehaviour().getPrimaryHandler().getStoredAmount());
    }

    MutableComponent format(int value) {
        return GasUnitFormat.amount(value).component();
    }

    void spawnCloud(int color, boolean inward) {
        Level level = chamber.getLevel();
        if (level == null || !level.isClientSide || chamber.isVirtual()) {
            return;
        }

        Vec3 cloudPos = VecHelper.getCenterOf(chamber.getBlockPos()).subtract(0, 1.6875, 0);
        ColoredBreezeCloudParticleOptions particle = new ColoredBreezeCloudParticleOptions(color, inward);
        int particleCount = level.random.nextInt(3, 6);
        if (inward) {
            Vec3 nozzle = cloudPos.add(0, 0.25, 0);
            double rotation = level.random.nextDouble() * Math.TAU;
            for (int particleIndex = 0; particleIndex < particleCount; particleIndex++) {
                double angle = rotation + Math.TAU * particleIndex / particleCount;
                Vec3 offset = new Vec3(Math.cos(angle) * 0.75, -0.18, Math.sin(angle) * 0.75);
                Vec3 start = nozzle.add(offset);
                Vec3 motion = offset.scale(-1.0 / ColoredBreezeCloudParticleOptions.INWARD_LIFETIME);
                level.addAlwaysVisibleParticle(particle, start.x, start.y, start.z, motion.x, motion.y, motion.z);
            }
            return;
        }

        for (int particleIndex = 0; particleIndex < particleCount; particleIndex++) {
            Vec3 velocity = VecHelper.offsetRandomly(Vec3.ZERO, level.random, 0.125f);
            velocity = new Vec3(velocity.x, Math.abs(velocity.y), velocity.z);
            level.addAlwaysVisibleParticle(particle, cloudPos.x, cloudPos.y, cloudPos.z, velocity.x, velocity.y, velocity.z);
        }
    }
}
