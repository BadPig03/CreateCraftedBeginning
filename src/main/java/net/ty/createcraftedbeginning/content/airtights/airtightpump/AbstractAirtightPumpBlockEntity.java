package net.ty.createcraftedbeginning.content.airtights.airtightpump;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseState;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class AbstractAirtightPumpBlockEntity extends KineticBlockEntity implements TransformableBlockEntity {
    private static final String COMPOUND_KEY_EXHAUST = "AtmosphericExhaust";

    private @Nullable GasReleaseState exhaustState;
    private AirtightPumpAdvancements advancements;

    protected AbstractAirtightPumpBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        advancements = new AirtightPumpAdvancements(this);
        behaviours.add(advancements);
    }

    @Override
    protected void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        if (level instanceof ServerLevel server) {
            getBehaviour(GasTransportBehaviour.TYPE).writeRecoveryContacts(tag, server);
        }

        if (exhaustState == null) {
            return;
        }

        tag.put(COMPOUND_KEY_EXHAUST, exhaustState.write(provider));
    }

    @Override
    protected void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        exhaustState = tag.contains(COMPOUND_KEY_EXHAUST, Tag.TAG_COMPOUND) ? GasReleaseState.read(tag.getCompound(COMPOUND_KEY_EXHAUST), provider) : null;
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        getBehaviour(GasTransportBehaviour.TYPE).transformConnections(transform);
    }

    public void releaseExhaust(ServerLevel server, GasReleaseRequest request) {
        if (exhaustState == null) {
            exhaustState = new GasReleaseState();
        }

        setChanged();
        GasReleaseService.release(server, request, exhaustState, false);
        getBehaviour(GasTransportBehaviour.TYPE).showExhaustOutline(server, request);
    }

    @Internal
    public void awardAtmosphericIntakeAdvancement(Gas gas) {
        advancements.awardIntake(gas);
    }

    protected abstract boolean canDrivePressureDifference();
}
