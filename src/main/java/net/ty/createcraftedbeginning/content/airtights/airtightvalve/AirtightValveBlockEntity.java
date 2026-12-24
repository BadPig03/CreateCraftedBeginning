package net.ty.createcraftedbeginning.content.airtights.airtightvalve;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AxisGasTransportBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.PipeOutletTransform;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.ValveState;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightValveBlockEntity extends KineticBlockEntity implements GasPipeReadoutSource, PipeOutletTransform {
    private static final String COMPOUND_KEY_VALVE_POSITION = "ValvePosition";
    private static final int RPM_FOR_FULL_STROKE_PER_TICK = 320;

    private final AirtightValveDisplay display;
    private float valvePosition;

    public AirtightValveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        display = new AirtightValveDisplay(this);
        valvePosition = state.hasProperty(AirtightValveBlock.OPEN) && state.getValue(AirtightValveBlock.OPEN) ? 1 : 0;
    }

    @Override
    public ValveState getGasPipeReadout() {
        return new ValveState(isOpen());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }

        float speed = getSpeed();
        if (speed == 0) {
            return;
        }

        float step = Mth.clamp(Mth.abs(speed) / RPM_FOR_FULL_STROKE_PER_TICK, 0, 1);
        float previousPosition = valvePosition;
        valvePosition = Mth.approach(valvePosition, speed > 0 ? 1 : 0, step);

        if (previousPosition != valvePosition) {
            setChanged();
        }

        BlockState state = getBlockState();
        boolean open = state.getValue(AirtightValveBlock.OPEN);
        if (!open && valvePosition >= 1) {
            setOpen(true);
            return;
        }

        if (!open || valvePosition > 0) {
            return;
        }

        setOpen(false);
    }

    @Override
    protected void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        compoundTag.putFloat(COMPOUND_KEY_VALVE_POSITION, valvePosition);
        if (clientPacket || !(level instanceof ServerLevel server)) {
            return;
        }

        getBehaviour(GasTransportBehaviour.TYPE).writeRecoveryContacts(compoundTag, server);
    }

    @Override
    protected void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (compoundTag.contains(COMPOUND_KEY_VALVE_POSITION)) {
            valvePosition = Mth.clamp(compoundTag.getFloat(COMPOUND_KEY_VALVE_POSITION), 0, 1);
            return;
        }

        valvePosition = getBlockState().getValue(AirtightValveBlock.OPEN) ? 1 : 0;
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);

        behaviours.add(new CCBAdvancementBehaviour(this, CCBAdvancements.GASEOUS_VARIATIONS));
        behaviours.add(new AxisGasTransportBehaviour(this));
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        transformPorts(transform, null);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return AirtightPipeTooltip.addReadings(this, tooltip, isPlayerSneaking, lines -> {
            display.appendReadings(lines);
            GasPipeTooltips.addStressImpact(lines, calculateStressApplied(), getTheoreticalSpeed());
        });
    }

    public boolean isOpen() {
        BlockState state = getBlockState();
        return state.hasProperty(AirtightValveBlock.OPEN) && state.getValue(AirtightValveBlock.OPEN);
    }

    void transformPorts(StructureTransform transform, @Nullable ServerLevel stationaryOrigin) {
        PipeOutletTransform.super.transform(this, transform);
        getBehaviour(GasTransportBehaviour.TYPE).transformConnections(transform, stationaryOrigin);
    }

    private void setOpen(boolean open) {
        if (level == null || level.isClientSide) {
            return;
        }

        BlockState state = getBlockState();
        if (state.getValue(AirtightValveBlock.OPEN) == open) {
            return;
        }

        level.setBlockAndUpdate(worldPosition, state.setValue(AirtightValveBlock.OPEN, open));
        notifyUpdate();
    }
}
