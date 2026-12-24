package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AbstractAirtightMeterBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightPipeTooltip {
    private AirtightPipeTooltip() {
    }

    public static List<ContentsRow> contents(SmartBlockEntity pipe, boolean detailed) {
        Level level = pipe.getLevel();
        if (level == null || !level.isClientSide || pipe.isRemoved() || !(pipe.getBehaviour(GasTransportBehaviour.TYPE) instanceof PassivePipeTransportBehaviour transport)) {
            return List.of();
        }

        return transport.inspection().read(level, pipe.getBlockPos(), pipe.getBlockState(), detailed);
    }

    public static boolean addReadings(SmartBlockEntity pipe, List<Component> tooltip, boolean sneaking, Consumer<List<Component>> appendReadings) {
        boolean added = GasPipeTooltips.addReadings(tooltip, appendReadings);
        return addContents(pipe, tooltip, sneaking, added) || added;
    }

    static boolean addTo(List<Component> tooltip, Level level, BlockPos pos, BlockState state) {
        List<Direction> invalidDirections = getInvalidDirections(level, pos, state);
        if (invalidDirections.isEmpty()) {
            return false;
        }

        CCBLang.translate("gui.warning").style(ChatFormatting.GOLD).forGoggles(tooltip);
        CCBLang.addToGoggles(tooltip, "gui.airtight_pipe.warning.closed_ports");
        for (Direction direction : invalidDirections) {
            CCBLang.translate("gui.airtight_handheld_drill.direction." + direction.getName()).style(ChatFormatting.AQUA).forGoggles(tooltip, 1);
        }
        return true;
    }

    static boolean addContents(SmartBlockEntity pipe, List<Component> tooltip, boolean sneaking, boolean hasReadings) {
        if (!GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            return false;
        }

        List<ContentsRow> rows = contents(pipe, sneaking);
        if (rows.isEmpty()) {
            return false;
        }

        GasPipeTooltips.startContents(tooltip, hasReadings);
        for (ContentsRow row : rows) {
            Readout readout = row.readout();
            Component label = row.label();
            if (label != null) {
                CCBLang.builder().add(label.copy()).style(ChatFormatting.GRAY).add(readout.gasName().copy()).style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
                LangBuilder amount = GasPipeTooltips.amount(readout.amountGu(), readout.belowOneGu());
                if (amount == null) {
                    continue;
                }

                amount.forGoggles(tooltip, 2);
                continue;
            }

            if (pipe instanceof AbstractAirtightMeterBlockEntity) {
                GasPipeTooltips.addAmountLabel(tooltip);
                LangBuilder line = CCBLang.builder().add(readout.gasName().copy()).style(ChatFormatting.GRAY);
                LangBuilder amount = GasPipeTooltips.amount(readout.amountGu(), readout.belowOneGu());
                if (amount != null) {
                    line.space().add(amount);
                }

                line.forGoggles(tooltip, 2);
                continue;
            }

            GasPipeTooltips.addContents(tooltip, readout.gasName(), readout.amountGu(), readout.belowOneGu());
        }
        return true;
    }

    private static List<Direction> getInvalidDirections(Level level, BlockPos pos, BlockState state) {
        List<Direction> invalidDirections = new ArrayList<>();
        for (Direction direction : Iterate.directions) {
            if (state.getValue(AirtightPipeBlock.PROPERTY_BY_DIRECTION.get(direction))) {
                continue;
            }

            BlockPos neighbor = pos.relative(direction);
            if (!level.isLoaded(neighbor)) {
                continue;
            }

            BlockState adjacent = level.getBlockState(neighbor);
            Direction opposite = direction.getOpposite();
            boolean connectable = GasConnectable.hasFixedPort(adjacent, opposite) || GasCapabilities.hasBlockHandler(level, neighbor, opposite);
            if (!connectable) {
                continue;
            }

            invalidDirections.add(direction);
        }
        return invalidDirections;
    }

    public record ContentsRow(Readout readout, @Nullable Component label) {
    }
}
