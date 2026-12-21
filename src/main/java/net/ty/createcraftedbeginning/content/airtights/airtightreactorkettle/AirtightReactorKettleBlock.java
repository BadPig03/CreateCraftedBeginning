package net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.airtights.schematic.AirtightSchematicPlacement;
import net.ty.createcraftedbeginning.content.airtights.schematic.SchematicMachine;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BiPredicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightReactorKettleBlock extends Block implements IBE<AirtightReactorKettleBlockEntity>, IWrenchable, SchematicMachine {
    private static final int STRUCTURE_LOAD_RETRY_TICKS = 20;
    private static final String COMPOUND_KEY_PAID_PLACEMENT = "PaidKettlePlacement";

    public AirtightReactorKettleBlock(Properties properties) {
        super(properties);
    }

    private static boolean canPlaceStructure(Level level, BlockPos corePos) {
        for (BlockPos part : BlockPos.betweenClosed(corePos.offset(-1, -1, -1), corePos.offset(1, 1, 1))) {
            if (!AirtightSchematicPlacement.isAccessible(level, part) || !part.equals(corePos) && !level.getBlockState(part).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    private static boolean areStructureChunksLoaded(Level level, BlockPos center) {
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                if (!level.isLoaded(center.offset(x, 0, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static BlockState getStructuralState(AirtightReactorKettleStructuralPosition structuralPosition) {
        if (structuralPosition.isCog()) {
            return CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_COG_BLOCK.getDefaultState().setValue(AirtightReactorKettleStructuralCogBlock.STRUCTURAL_POSITION, structuralPosition);
        }

        return CCBBlocks.AIRTIGHT_REACTOR_KETTLE_STRUCTURAL_BLOCK.getDefaultState().setValue(AirtightReactorKettleStructuralBlock.STRUCTURAL_POSITION, structuralPosition);
    }

    private static boolean isMatchingStructure(BlockState state, AirtightReactorKettleStructuralPosition structuralPosition) {
        return state.getBlock() instanceof AirtightReactorKettleStructural structural && state.getValue(structural.getStructuralPosition()) == structuralPosition;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        return true;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level.getBlockTicks().hasScheduledTick(pos, this)) {
            return;
        }

        level.scheduleTick(pos, this, 1);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (isMoving) {
            super.onRemove(state, level, pos, newState, true);
            return;
        }

        IBE.onRemove(state, level, pos, newState);
        if (level.isClientSide || state.is(newState.getBlock())) {
            return;
        }

        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && y == 0 && z == 0) {
                        continue;
                    }

                    BlockPos structuralPos = pos.offset(x, y, z);
                    BlockState structuralState = level.getBlockState(structuralPos);
                    if (!isMatchingStructure(structuralState, AirtightReactorKettleStructuralPosition.fromOffset(x, y, z))) {
                        continue;
                    }

                    level.destroyBlock(structuralPos, false);
                }
            }
        }
    }

    @Override
    public @Nullable BlockPos findRejectedShell(BlockPos center, BlockState state, BiPredicate<BlockPos, BlockState> accepts) {
        for (BlockPos part : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (part.equals(center)) {
                continue;
            }

            AirtightReactorKettleStructuralPosition position = AirtightReactorKettleStructuralPosition.fromOffset(part.getX() - center.getX(), part.getY() - center.getY(), part.getZ() - center.getZ());
            if (!accepts.test(part, getStructuralState(position))) {
                return part.immutable();
            }
        }
        return null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CCBShapes.AIRTIGHT_REACTOR_KETTLE_CENTER_SHAPE;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!areStructureChunksLoaded(level, pos)) {
            level.scheduleTick(pos, this, STRUCTURE_LOAD_RETRY_TICKS);
            return;
        }

        boolean placementChecked = false;
        for (BlockPos part : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (part.equals(pos)) {
                continue;
            }

            AirtightReactorKettleStructuralPosition position = AirtightReactorKettleStructuralPosition.fromOffset(part.getX() - pos.getX(), part.getY() - pos.getY(), part.getZ() - pos.getZ());
            BlockState occupied = level.getBlockState(part);
            if (isMatchingStructure(occupied, position)) {
                continue;
            }

            if (!placementChecked) {
                if (findSchematicObstruction(level, pos, state) != null) {
                    abortFormation(level, pos);
                    return;
                }

                placementChecked = true;
            }

            if (!occupied.canBeReplaced() || !level.setBlockAndUpdate(part.immutable(), getStructuralState(position)) || !isMatchingStructure(level.getBlockState(part), position)) {
                abortFormation(level, pos);
                return;
            }
        }

        if (level.getBlockEntity(pos) instanceof AirtightReactorKettleBlockEntity kettle && kettle.getPersistentData().contains(COMPOUND_KEY_PAID_PLACEMENT)) {
            kettle.getPersistentData().remove(COMPOUND_KEY_PAID_PLACEMENT);
            kettle.setChanged();
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null || !canPlaceStructure(context.getLevel(), context.getClickedPos())) {
            return null;
        }

        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        CCBAdvancementBehaviour.setPlacedBy(level, pos, placer);
        if (level.isClientSide || placer != null && placer.hasInfiniteMaterials() || !(level.getBlockEntity(pos) instanceof AirtightReactorKettleBlockEntity kettle)) {
            return;
        }
        if (placer == null && hasCompleteSchematicStructure(level, pos, state)) {
            return;
        }

        kettle.getPersistentData().putBoolean(COMPOUND_KEY_PAID_PLACEMENT, true);
        kettle.setChanged();
    }

    @Override
    public Class<AirtightReactorKettleBlockEntity> getBlockEntityClass() {
        return AirtightReactorKettleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AirtightReactorKettleBlockEntity> getBlockEntityType() {
        return CCBBlockEntities.AIRTIGHT_REACTOR_KETTLE.get();
    }

    private void abortFormation(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(this)) {
            return;
        }

        boolean refund = level.getBlockEntity(pos) instanceof AirtightReactorKettleBlockEntity kettle && kettle.getPersistentData().getBoolean(COMPOUND_KEY_PAID_PLACEMENT);
        level.destroyBlock(pos, refund);
    }
}
