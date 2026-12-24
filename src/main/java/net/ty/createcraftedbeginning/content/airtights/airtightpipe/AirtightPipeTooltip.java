package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.ShaftDrivenAirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlock;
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
import java.util.Optional;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightPipeTooltip {
    private AirtightPipeTooltip() {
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
        Level level = pipe.getLevel();
        if (level == null || !level.isClientSide || !GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE) || !(pipe.getBehaviour(GasTransportBehaviour.TYPE) instanceof PassivePipeTransportBehaviour transport)) {
            return false;
        }

        BlockState state = pipe.getBlockState();
        AirtightPipeContentsPacket packet = transport.inspection().read(level, pipe.getBlockPos(), state);
        if (packet == null) {
            return false;
        }

        List<Readout> readouts = packet.readouts();
        if (readouts.isEmpty()) {
            return false;
        }

        GasPipeTooltips.startContents(tooltip, hasReadings);
        Readout first = readouts.getFirst();
        if (pipe instanceof AirtightPipeBlockEntity) {
            GasPipeTooltips.addContents(tooltip, first.gasName(), first.amountGu(), first.belowOneGu());
            return true;
        }

        if (readouts.size() == 1) {
            addMeterContents(tooltip, first);
            return true;
        }

        Readout second = readouts.getLast();
        Optional<Long> combined = packet.combinedGu();
        boolean firstEmpty = first.isEmpty();
        boolean bothEmpty = firstEmpty && second.isEmpty();
        if (combined.isPresent() && (!sneaking || bothEmpty)) {
            Readout gas = firstEmpty ? second : first;
            long amountGu = combined.get();
            GasPipeTooltips.addContents(tooltip, gas.gasName(), amountGu, amountGu == 0 && !bothEmpty);
            return true;
        }

        Direction output = outputDirection(state);
        if (output == null) {
            Direction lower = Direction.fromAxisAndDirection(AirtightPipeConnections.inlineAxis(state), AxisDirection.NEGATIVE);
            addSide(tooltip, first, side(lower));
            addSide(tooltip, second, side(lower.getOpposite()));
            return true;
        }

        boolean positive = output.getAxisDirection() == AxisDirection.POSITIVE;
        addSide(tooltip, positive ? first : second, CCBLang.translate("gui.airtight_pipe.inlet"));
        addSide(tooltip, positive ? second : first, CCBLang.translate("gui.airtight_pipe.outlet"));
        return true;
    }

    private static @Nullable Direction outputDirection(BlockState state) {
        Block block = state.getBlock();
        return switch (block) {
            case AirtightCheckValveBlock ignored -> AirtightCheckValveBlock.getOutputDirection(state);
            case AirtightPressureReducingValveBlock ignored -> AirtightPressureReducingValveBlock.getOutputDirection(state);
            case AirtightRegulatorPumpBlock ignored -> AirtightRegulatorPumpBlock.getOutputDirection(state);
            case AirtightPumpBlock ignored -> state.getValue(AirtightPumpBlock.FACING);
            case ShaftDrivenAirtightPumpBlock ignored -> state.getValue(AirtightPumpBlock.FACING);
            default -> null;
        };
    }

    private static LangBuilder side(Direction face) {
        return CCBLang.translate("gui.airtight_pipe.side", CCBLang.translateDirect("gui.airtight_handheld_drill.direction." + face.getName()));
    }

    private static void addSide(List<Component> tooltip, Readout readout, LangBuilder label) {
        label.style(ChatFormatting.GRAY).add(readout.gasName().copy()).style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        LangBuilder amount = GasPipeTooltips.amount(readout.amountGu(), readout.belowOneGu());
        if (amount == null) {
            return;
        }

        amount.forGoggles(tooltip, 2);
    }

    private static void addMeterContents(List<Component> tooltip, Readout readout) {
        GasPipeTooltips.addAmountLabel(tooltip);
        LangBuilder line = CCBLang.builder().add(readout.gasName().copy()).style(ChatFormatting.GRAY);
        LangBuilder amount = GasPipeTooltips.amount(readout.amountGu(), readout.belowOneGu());
        if (amount != null) {
            line.space().add(amount);
        }

        line.forGoggles(tooltip, 2);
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
}
