package net.ty.createcraftedbeginning.content.airtights.airtightpipe;

import com.simibubi.create.api.contraption.transformable.TransformableBlockEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface PipeOutletTransform extends TransformableBlockEntity {
    @Override
    default void transform(BlockEntity entity, StructureTransform transform) {
        if (!(entity instanceof SmartBlockEntity pipe) || !(pipe.getBehaviour(GasTransportBehaviour.TYPE) instanceof PassivePipeTransportBehaviour transport)) {
            return;
        }

        transport.transformOutlets(transform);
    }
}
