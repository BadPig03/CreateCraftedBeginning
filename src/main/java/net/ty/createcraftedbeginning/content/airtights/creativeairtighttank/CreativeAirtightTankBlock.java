package net.ty.createcraftedbeginning.content.airtights.creativeairtighttank;

import com.simibubi.create.api.schematic.state.SchematicStateFilter;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.api.canister.CanisterCapabilities;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlock;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterContainerContents;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlock.BOTTOM;
import static net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlock.TOP;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CreativeAirtightTankBlock extends Block implements IBE<CreativeAirtightTankBlockEntity>, IWrenchable, GasConnectable, SchematicStateFilter {
    public CreativeAirtightTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TOP, true).setValue(BOTTOM, true));
    }

    @Override
    public BlockState filterStates(@Nullable BlockEntity existing, BlockState state) {
        if (!(existing instanceof CreativeAirtightTankBlockEntity tank)) {
            return state.setValue(TOP, true).setValue(BOTTOM, true);
        }

        BlockState current = tank.getBlockState();
        return state.setValue(TOP, current.getValue(TOP)).setValue(BOTTOM, current.getValue(BOTTOM));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (oldState.getBlock() == state.getBlock() || moved || level.restoringBlockSnapshots) {
            return;
        }

        withBlockEntityDo(level, pos, CreativeAirtightTankBlockEntity::updateTankConnectivity);
        AirtightTankBlock.notifyFormationPlacement(level, pos, oldState, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.hasBlockEntity() || state.is(newState.getBlock()) || !(level.getBlockEntity(pos) instanceof CreativeAirtightTankBlockEntity tank)) {
            return;
        }

        level.removeBlockEntity(pos);
        if (!(level instanceof ServerLevel world)) {
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, pos, () -> CreativeAirtightTankPendingSplits.onRemoval(world, tank));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (player.isShiftKeyDown() || !(stack.getCapability(CanisterCapabilities.ITEM) instanceof GasCanisterContainerContents canister) || !(level.getBlockEntity(pos) instanceof CreativeAirtightTankBlockEntity tank)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        CreativeAirtightTankBlockEntity controller = tank.getControllerBE();
        if (controller == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (level.isClientSide) {
            return ItemInteractionResult.sidedSuccess(true);
        }

        controller.setContainedGas(canister.getGasInTank(0));
        return ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity entity, ItemStack stack) {
        super.setPlacedBy(level, pos, state, entity, stack);
        CCBAdvancementBehaviour.setPlacedBy(level, pos, entity);
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(TOP, BOTTOM);
        super.createBlockStateDefinition(builder);
    }

    @Override
    public Class<CreativeAirtightTankBlockEntity> getBlockEntityClass() {
        return CreativeAirtightTankBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CreativeAirtightTankBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.CREATIVE_AIRTIGHT_TANK.get();
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return true;
    }
}
