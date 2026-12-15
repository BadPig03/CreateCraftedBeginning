package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry.NozzlePort;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TeslaTurbineNozzleTooltip {
    private static final int PRESSURE_REQUEST_INTERVAL_TICKS = 10;

    private final TeslaTurbineNozzleBlockEntity nozzle;
    private long nextPressureRequest;

    TeslaTurbineNozzleTooltip(TeslaTurbineNozzleBlockEntity nozzle) {
        this.nozzle = nozzle;
    }

    void appendGoggleTooltip(List<Component> tooltip) {
        GoggleTooltip.addBlockHeader(tooltip, "gui.tesla_turbine_nozzle.header");
        CCBLang.translate("gui.tesla_turbine_nozzle.flow_direction").style(ChatFormatting.GRAY).forGoggles(tooltip);

        BlockState state = nozzle.getBlockState();
        Level level = nozzle.getLevel();
        BlockPos pos = nozzle.getBlockPos();
        NozzlePort port = level == null ? null : TeslaTurbineNozzleBlock.findPort(level, state.getValue(TeslaTurbineNozzleBlock.FACING).getOpposite(), pos);
        boolean isClockwise = port == null ? state.getValue(TeslaTurbineNozzleBlock.CLOCKWISE) : port.clockwise();
        String directionKey = isClockwise ? "gui.tesla_turbine_nozzle.flow_direction.clockwise" : "gui.tesla_turbine_nozzle.flow_direction.counter_clockwise";
        CCBLang.translate(directionKey).style(ChatFormatting.GOLD).forGoggles(tooltip, 1);
        if (!GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            return;
        }

        if (level != null && level.isClientSide && !nozzle.isVirtual()) {
            long now = level.getGameTime();
            if (now >= nextPressureRequest) {
                nextPressureRequest = now + PRESSURE_REQUEST_INTERVAL_TICKS;
                CatnipServices.NETWORK.sendToServer(new TeslaTurbineNozzlePressureRequest(level.dimension().location(), pos));
            }
        }

        tooltip.add(CommonComponents.EMPTY);
        GasUnitsTooltips.addContainer(tooltip, nozzle.getChamber(), false, nozzle.getGasStorageReadout());
    }
}
