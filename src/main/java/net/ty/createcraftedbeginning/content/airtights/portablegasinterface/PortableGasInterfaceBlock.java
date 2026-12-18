package net.ty.createcraftedbeginning.content.airtights.portablegasinterface;

import com.simibubi.create.foundation.advancement.AdvancementBehaviour;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.block.WrenchableDirectionalBlock;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class PortableGasInterfaceBlock extends WrenchableDirectionalBlock implements IBE<PortableGasInterfaceBlockEntity>, GasConnectable {
    public PortableGasInterfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return true;
    }

    @Override
    public boolean canAttachAirtightHatch(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis().isHorizontal() && face != state.getValue(FACING);
    }

    @Override
    public boolean requiresLiveGasHandler() {
        return true;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean moving) {
        withBlockEntityDo(level, pos, PortableGasInterfaceBlockEntity::neighbourChanged);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(blockEntity -> {
            if (!blockEntity.isConnected()) {
                return 0;
            }

            return 15;
        }).orElse(0);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CCBShapes.PORTABLE_GAS_INTERFACE.get(state.getValue(FACING));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction previousFacing = state.getValue(FACING);
        InteractionResult wrenchResult = super.onWrenched(state, context);
        BlockState updatedState = level.getBlockState(pos);
        if (!level.isClientSide && updatedState.getBlock() == this && updatedState.getValue(FACING) != previousFacing) {
            withBlockEntityDo(level, pos, PortableGasInterfaceBlockEntity::onFacingChanged);
        }
        return wrenchResult;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        AdvancementBehaviour.setPlacedBy(level, pos, entity);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placementState = super.getStateForPlacement(context);
        if (placementState == null) {
            return null;
        }

        Direction placementFacing = context.getNearestLookingDirection();
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            return placementState.setValue(FACING, placementFacing);
        }

        return placementState.setValue(FACING, placementFacing.getOpposite());
    }

    @Override
    public Class<PortableGasInterfaceBlockEntity> getBlockEntityClass() {
        return PortableGasInterfaceBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PortableGasInterfaceBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.PORTABLE_GAS_INTERFACE.get();
    }
}
