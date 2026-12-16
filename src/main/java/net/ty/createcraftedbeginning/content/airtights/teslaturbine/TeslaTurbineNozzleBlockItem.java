package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TeslaTurbineNozzleBlockItem extends BlockItem {
    public TeslaTurbineNozzleBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (TeslaTurbineNozzleBlock.isInvalidPlacement(context.getLevel(), context.getClickedFace().getOpposite(), context.getClickedPos())) {
            return InteractionResult.FAIL;
        }

        return super.place(context);
    }
}
