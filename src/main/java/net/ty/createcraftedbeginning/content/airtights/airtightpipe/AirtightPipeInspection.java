package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip.ContentsRow;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.ShaftDrivenAirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlock;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPipeInspection {
    private static final int REQUEST_INTERVAL = 10;
    private static final int RESPONSE_LIFETIME = 40;

    private @Nullable BlockState state;
    private List<ContentsRow> summary = List.of();
    private List<ContentsRow> details = List.of();
    private long nextRequestTick;
    private long expiresAt;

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

    private static Component side(Direction face) {
        return CCBLang.translateDirect("gui.airtight_pipe.side", CCBLang.translateDirect("gui.airtight_handheld_drill.direction." + face.getName()));
    }

    List<ContentsRow> read(Level level, BlockPos pos, BlockState currentState, boolean detailed) {
        long now = level.getGameTime();
        if (now >= nextRequestTick) {
            nextRequestTick = now + REQUEST_INTERVAL;
            CatnipServices.NETWORK.sendToServer(new AirtightPipeContentsRequest(level.dimension().location(), pos));
        }

        if (state != currentState || now >= expiresAt) {
            state = null;
            summary = List.of();
            details = List.of();
            return List.of();
        }

        if (detailed) {
            return details;
        }

        return summary;
    }

    void accept(long now, AirtightPipeContentsPacket packet) {
        state = packet.state();
        expiresAt = now + RESPONSE_LIFETIME;
        List<Readout> readouts = packet.readouts();
        if (readouts.isEmpty()) {
            summary = List.of();
            details = List.of();
            return;
        }

        Readout first = readouts.getFirst();
        Readout second = readouts.getLast();
        if (readouts.size() == 1 || first.isEmpty() && second.isEmpty()) {
            summary = List.of(new ContentsRow(first, null));
            details = summary;
            return;
        }

        Direction output = outputDirection(state);
        if (output == null) {
            Direction lower = Direction.fromAxisAndDirection(AirtightPipeConnections.inlineAxis(state), AxisDirection.NEGATIVE);
            details = List.of(new ContentsRow(first, side(lower)), new ContentsRow(second, side(lower.getOpposite())));
        }
        else {
            boolean positive = output.getAxisDirection() == AxisDirection.POSITIVE;
            details = List.of(new ContentsRow(positive ? first : second, CCBLang.translateDirect("gui.airtight_pipe.inlet")), new ContentsRow(positive ? second : first, CCBLang.translateDirect("gui.airtight_pipe.outlet")));
        }

        Optional<Long> combined = packet.combinedGu();
        if (combined.isEmpty()) {
            summary = details;
            return;
        }

        Readout gas = first.isEmpty() ? second : first;
        long amountGu = combined.get();
        Readout total = new Readout(gas.gasName(), amountGu, amountGu == 0, gas.tint());
        summary = List.of(new ContentsRow(total, null));
    }
}
