package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import com.simibubi.create.api.schematic.state.SchematicStateFilter;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightTankBlock extends Block implements IBE<AirtightTankBlockEntity>, IWrenchable, GasConnectable, SchematicStateFilter {
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");

    public AirtightTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TOP, true).setValue(BOTTOM, true));
    }

    public static void notifyFormationPlacement(Level level, BlockPos pos, BlockState oldState, BlockState placedState) {
        BlockState formedState = level.getBlockState(pos);
        if (formedState == placedState || !formedState.is(placedState.getBlock())) {
            return;
        }

        level.markAndNotifyBlock(pos, level.getChunkAt(pos), oldState, formedState, UPDATE_ALL_IMMEDIATE, 512);
    }

    public static void updateTankState(Level level, BlockPos tankPos) {
        if (level.isClientSide || !(level.getBlockState(tankPos).getBlock() instanceof AirtightTankBlock tankBlock)) {
            return;
        }

        AirtightTankBlockEntity tank = tankBlock.getBlockEntity(level, tankPos);
        if (tank == null) {
            return;
        }

        AirtightTankBlockEntity controller = tank.getControllerBE();
        if (controller == null) {
            return;
        }

        controller.updateTankState();
    }

    @Override
    public BlockState filterStates(@Nullable BlockEntity existing, BlockState state) {
        if (!(existing instanceof AirtightTankBlockEntity tank)) {
            return state;
        }

        BlockState current = tank.getBlockState();
        if (!current.is(this) || current.getOptionalValue(HorizontalAirtightTankBlock.HORIZONTAL_AXIS).orElse(Axis.Y) != state.getOptionalValue(HorizontalAirtightTankBlock.HORIZONTAL_AXIS).orElse(Axis.Y)) {
            return state;
        }

        return state.setValue(TOP, current.getValue(TOP)).setValue(BOTTOM, current.getValue(BOTTOM));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (oldState.getBlock() == state.getBlock() || moved || level.restoringBlockSnapshots) {
            return;
        }

        withBlockEntityDo(level, pos, AirtightTankBlockEntity::updateConnectivity);
        notifyFormationPlacement(level, pos, oldState, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.hasBlockEntity() || state.is(newState.getBlock()) || !(level.getBlockEntity(pos) instanceof AirtightTankBlockEntity tank)) {
            return;
        }

        level.removeBlockEntity(pos);
        WrenchRemoval.afterBlockRemoval(level, pos, () -> tank.settleRemoval(isMoving));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchRemoval.pickUp(context, state);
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
    public Class<AirtightTankBlockEntity> getBlockEntityClass() {
        return AirtightTankBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AirtightTankBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.AIRTIGHT_TANK.get();
    }

    @Override
    public boolean canConnectOnFace(BlockPos currentPos, BlockState currentState, Direction localFace) {
        return true;
    }
}
