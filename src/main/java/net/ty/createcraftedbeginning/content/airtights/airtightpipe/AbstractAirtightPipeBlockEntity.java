package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class AbstractAirtightPipeBlockEntity extends SmartBlockEntity implements PipeOutletTransform {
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

    public CCBAdvancementBehaviour getAdvancementBehaviour() {
        return advancementBehaviour;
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

    protected void addPipeBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    protected abstract GasTransportBehaviour createTransportBehaviour();
}
