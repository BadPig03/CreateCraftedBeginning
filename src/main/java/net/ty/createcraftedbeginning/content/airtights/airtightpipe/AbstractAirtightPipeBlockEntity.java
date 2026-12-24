package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.advancement.GasIntakeAdvancement;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class AbstractAirtightPipeBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, PipeOutletTransform {
    private CCBAdvancementBehaviour advancementBehaviour;

    protected AbstractAirtightPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public final void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        addPipeBehaviours(behaviours);

        advancementBehaviour = new CCBAdvancementBehaviour(this, CCBAdvancements.GASEOUS_VARIATIONS);
        behaviours.add(advancementBehaviour);
        behaviours.add(createTransportBehaviour());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return AirtightPipeTooltip.addContents(this, tooltip, isPlayerSneaking, false);
    }

    public CCBAdvancementBehaviour getAdvancementBehaviour() {
        return advancementBehaviour;
    }

    @Internal
    public void awardAtmosphericIntakeAdvancement(Gas gas) {
        GasIntakeAdvancement.award(getAdvancementBehaviour(), gas);
    }

    protected void addPipeBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    protected abstract GasTransportBehaviour createTransportBehaviour();
}
