package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshInteraction;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes.Builder;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BellowsBlock extends HorizontalKineticBlock implements IBE<BellowsBlockEntity> {
    private static final VoxelShape FOLDS_SHAPE = box(1, 1, 2, 15, 15, 14);
    private static final VoxelShaper SHAPE = new Builder(box(0, 0, 0, 16, 16, 2)).add(0, 0, 14, 16, 16, 16).remove(2, 2, 0, 14, 14, 16).add(2, 2, 1, 14, 14, 15).add(FOLDS_SHAPE).build(VoxelShaper::forHorizontal, Direction.NORTH);

    public BellowsBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<BellowsBlock> codec() {
        return simpleCodec(BellowsBlock::new);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (hitResult.getDirection() != Direction.DOWN || !Mth.equal(hitResult.getLocation().y - pos.getY(), FOLDS_SHAPE.min(Axis.Y))) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }

        return FilterMeshInteraction.use(getBlockEntity(level, pos), stack, state, level, pos, player, hand);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.get(state.getValue(HORIZONTAL_FACING));
    }

    @Override
    public Class<BellowsBlockEntity> getBlockEntityClass() {
        return BellowsBlockEntity.class;
    }

    @Override
    public BlockEntityType<BellowsBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.BELLOWS.get();
    }
}
