package net.ty.createcraftedbeginning.content.airtights.airtightvalve;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AxisGasTransportBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.PipeOutletTransform;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.ValveState;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightValveBlockEntity extends KineticBlockEntity implements GasPipeReadoutSource, PipeOutletTransform {
    private static final String COMPOUND_KEY_VALVE_POSITION = "ValvePosition";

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

        float step = Mth.clamp(Mth.abs(speed) / 320, 0, 1);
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
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return GasPipeTooltips.addReadings(tooltip, lines -> {
            display.appendReadings(lines);
            addStressImpactStats(lines, calculateStressApplied());
        });
    }

    public boolean isOpen() {
        BlockState state = getBlockState();
        return state.hasProperty(AirtightValveBlock.OPEN) && state.getValue(AirtightValveBlock.OPEN);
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
