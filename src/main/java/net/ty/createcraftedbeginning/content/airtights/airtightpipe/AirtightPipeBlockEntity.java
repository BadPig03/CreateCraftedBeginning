package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeContentsPacket.Readout;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightPipeBlockEntity extends AbstractAirtightPipeBlockEntity implements TransformableBlockEntity, IHaveGoggleInformation, IHaveHoveringInformation {
    private @Nullable UUID pendingPlacer;
    private @Nullable AirtightPipeInspection inspection;

    public AirtightPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return level != null && getBlockState().getValue(AirtightPipeBlock.CASED) && AirtightPipeTooltip.addTo(tooltip, level, worldPosition, getBlockState());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (level == null || !level.isClientSide || !GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            return false;
        }

        return AirtightPipeTooltip.addGasNetworkInfo(tooltip, inspection().read(level, worldPosition));
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        BracketedBlockEntityBehaviour bracket = getBehaviour(BracketedBlockEntityBehaviour.TYPE);
        if (bracket == null) {
            return;
        }

        bracket.transformBracket(transform);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level == null || level.isClientSide || isVirtual()) {
            return;
        }

        level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override
    protected void addPipeBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new AirtightPipeBracketBehaviour(this));
    }

    @Override
    protected GasTransportBehaviour createTransportBehaviour() {
        return new AirtightPipeTransportBehaviour(this);
    }

    @Internal
    public void awardAtmosphericIntakeAdvancement(Gas gas) {
        if (gas != CCBGases.SPORE_AIR.get()) {
            return;
        }

        CCBAdvancementBehaviour advancement = getAdvancementBehaviour();
        Player placer = advancement.getPlayer();
        if (placer == null || placer instanceof FakePlayer || placer.isSpectator()) {
            return;
        }

        advancement.awardPlayer(CCBAdvancements.GASEOUS_VARIATIONS);
    }

    void acceptInspection(long now, Optional<Readout> readout) {
        inspection().accept(now, readout);
    }

    void place(ServerLevel level, UUID placer) {
        pendingPlacer = placer;
        if (level.captureBlockSnapshots) {
            return;
        }

        commitPlacement(level);
    }

    void commitPlacement(ServerLevel level) {
        UUID placer = pendingPlacer;
        pendingPlacer = null;
        if (placer == null) {
            return;
        }

        AirtightPipeAdvancement.awardCasing(level, worldPosition, level.getPlayerByUUID(placer));
    }

    private AirtightPipeInspection inspection() {
        if (inspection == null) {
            inspection = new AirtightPipeInspection();
        }

        return inspection;
    }
}
