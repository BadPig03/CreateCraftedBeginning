package net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AbstractAirtightPipeBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeTooltip;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.OutletPressureSetting;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.RegulatedGasTransport;
import net.ty.createcraftedbeginning.content.airtights.pressureregulation.RegulatedOutlet;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadout.OutletLimit;
import net.ty.createcraftedbeginning.gas.visual.GasPipeReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasPipeTooltips;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightPressureReducingValveBlockEntity extends AbstractAirtightPipeBlockEntity implements RegulatedOutlet, GasPipeReadoutSource {
    private static final long MAX_RELIEF_GU_PER_TICK = 1000;
    private OutletPressureSetting setting;
    private RegulatedGasTransport transport;

    public AirtightPressureReducingValveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected void addPipeBehaviours(List<BlockEntityBehaviour> behaviours) {
        setting = new OutletPressureSetting(this);
        behaviours.add(setting);
    }

    @Override
    protected RegulatedGasTransport createTransportBehaviour() {
        transport = new RegulatedGasTransport(this);
        return transport;
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket || !(getLevel() instanceof ServerLevel server)) {
            return;
        }

        transport.writeRecoveryContacts(tag, server);
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        transport.transformConnections(transform);
        transport.transformOutlets(transform);
    }

    @Override
    public RegulatedGasTransport getRegulatedTransport() {
        return transport;
    }

    @Override
    public long getReliefPressurePa() {
        long setpoint = getOutletSetPressurePa();
        Level level = getLevel();
        if (level == null) {
            return setpoint;
        }

        return Math.max(setpoint, AtmosphereStateResolver.resolvePressurePa(level, getBlockPos()));
    }

    @Override
    public long getFlowRateLimit() {
        return MAX_RELIEF_GU_PER_TICK;
    }

    @Override
    public OutletLimit getGasPipeReadout() {
        return new OutletLimit(getOutletSetPressurePa());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        return AirtightPipeTooltip.addReadings(this, tooltip, sneaking, lines -> {
            if (!GoggleTooltip.isVisible(lines, Section.PIPE_TELEMETRY)) {
                return;
            }

            GasPipeTooltips.addOutletSetPressure(lines, getOutletSetPressurePa());
        });
    }

    public long getOutletSetPressurePa() {
        return setting.pressurePa();
    }

    public void setOutletSetPressurePa(long pressurePa) {
        setting.setPressurePa(pressurePa);
    }
}
