package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.PendingPlacementAdvancement;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightPipeBlockEntity extends AbstractAirtightPipeBlockEntity implements IHaveHoveringInformation {
    final PendingPlacementAdvancement placementAdvancement = new PendingPlacementAdvancement((level, player) -> AirtightPipeAdvancement.awardCasing(level, worldPosition, player));

    public AirtightPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        return level != null && state.getValue(AirtightPipeBlock.CASED) && AirtightPipeTooltip.addTo(tooltip, level, worldPosition, state);
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        super.transform(entity, transform);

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
}
