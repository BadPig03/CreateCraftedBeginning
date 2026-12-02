package net.ty.createcraftedbeginning.content.airtights.schematic;

import com.simibubi.create.api.schematic.state.SchematicStateFilter;
import com.simibubi.create.api.schematic.state.SchematicStateFilterRegistry;
import com.simibubi.create.api.schematic.state.SchematicStateFilterRegistry.StateFilter;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForBlockState;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerSchematic;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineBlock;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AirtightSchematicLanding {
    private static final int PLACEMENT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int RESTORE_FLAGS = PLACEMENT_FLAGS | Block.UPDATE_MOVE_BY_PISTON;
    private static final String COMPOUND_KEY_X = "x";
    private static final String COMPOUND_KEY_Y = "y";
    private static final String COMPOUND_KEY_Z = "z";

    private AirtightSchematicLanding() {
    }

    public static Result settle(Level level, BlockPos cannon, ForBlockState shot, @Nullable BlockEntity plan, List<StackRequirement> requirements, Iterable<IItemHandler> inventories) {
        AirtightSchematicPayment payment = new AirtightSchematicPayment(requirements, inventories, stack -> returnMaterial(level, cannon, stack));
        boolean placed = new ResourceTransaction().add(payment).add(ResourceTransaction.participant(() -> true, () -> Boolean.TRUE, () -> place(level, shot.target, shot.state, shot.stack, shot.data, plan), ignored -> {})).commit();
        return new Result(placed, payment.getMissingItem());
    }

    public static boolean placeCreativeTower(Level level, BlockPos target, BlockState state, @Nullable BlockEntity plan) {
        CompoundTag data = BlockHelper.prepareBlockEntityData(level, state, plan);
        return place(level, target, state, ItemStack.EMPTY, data, plan);
    }

    private static boolean place(Level level, BlockPos target, BlockState planned, ItemStack stack, @Nullable CompoundTag data, @Nullable BlockEntity plan) {
        BlockEntity previousEntity = level.getBlockEntity(target);
        BlockState state = resolveState(planned, previousEntity);
        if (!state.is(planned.getBlock()) || AirtightSchematicPlacement.findCannonObstruction(level, target, state, plan) != null) {
            return false;
        }

        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, target, PLACEMENT_FLAGS);
        ResourceTransaction placement = new ResourceTransaction().add(ResourceTransaction.participant(() -> true, () -> before, () -> writePlacement(level, target, state, before.getState(), stack, data, plan), snapshot -> restoreTarget(level, snapshot, previousEntity, state)));
        if (state.getBlock() instanceof TeslaTurbineBlock turbine) {
            return turbine.placeSchematicStructure(level, target, state, () -> placement.commit(() -> turbine.hasCompleteSchematicStructure(level, target, state)));
        }

        return placement.commit();
    }

    private static BlockState resolveState(BlockState state, @Nullable BlockEntity existing) {
        StateFilter filter = SchematicStateFilterRegistry.REGISTRY.get(state);
        if (filter != null) {
            state = filter.filterStates(existing, state);
        }
        else if (state.getBlock() instanceof SchematicStateFilter blockFilter) {
            state = blockFilter.filterStates(existing, state);
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, false);
        }
        return state;
    }

    private static boolean writePlacement(Level level, BlockPos target, BlockState state, BlockState before, ItemStack stack, @Nullable CompoundTag data, @Nullable BlockEntity plan) {
        if (!level.setBlock(target, state, PLACEMENT_FLAGS) && before != state) {
            return false;
        }
        if (level.getBlockState(target) != state) {
            return false;
        }

        BlockEntity placed = level.getBlockEntity(target);
        if (placed == null || plan != null && placed.getType() != plan.getType()) {
            return false;
        }
        if (data != null) {
            CompoundTag landing = data.copy();
            landing.putInt(COMPOUND_KEY_X, target.getX());
            landing.putInt(COMPOUND_KEY_Y, target.getY());
            landing.putInt(COMPOUND_KEY_Z, target.getZ());
            if (placed instanceof KineticBlockEntity kinetic) {
                kinetic.warnOfMovement();
            }
            placed.loadWithComponents(landing, level.registryAccess());
        }
        state.getBlock().setPlacedBy(level, target, state, null, stack);
        return level.getBlockState(target) == state && level.getBlockEntity(target) == placed && (!(state.getBlock() instanceof AirtightFractionationTowerBlock) || AirtightFractionationTowerSchematic.finishPlacement(level, target, plan));
    }

    private static void restoreTarget(Level level, BlockSnapshot snapshot, @Nullable BlockEntity previousEntity, BlockState placedState) {
        BlockPos pos = snapshot.getPos();
        BlockState previous = snapshot.getState();
        BlockState current = level.getBlockState(pos);
        if (previousEntity != null && !previous.is(placedState.getBlock())) {
            if (current == previous && level.getBlockEntity(pos) == previousEntity) {
                return;
            }
            if (current.is(placedState.getBlock())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), RESTORE_FLAGS);
            }

            throw new IllegalStateException("Cannot restore a block entity already removed by schematic replacement at " + pos + '.');
        }
        if (current != previous) {
            level.setBlock(pos, previous, RESTORE_FLAGS);
        }
        if (level.getBlockState(pos) != previous) {
            throw new IllegalStateException("Could not restore the block at a rejected CCB blueprint target " + pos + '.');
        }
        if (snapshot.getTag() == null || snapshot.restoreBlockEntity(level, pos)) {
            return;
        }

        throw new IllegalStateException("Could not restore the block entity at a rejected CCB blueprint target " + pos + '.');
    }

    private static void returnMaterial(Level level, BlockPos cannon, ItemStack stack) {
        ItemEntity refund = new ItemEntity(level, cannon.getX() + 0.5, cannon.getY() + 1.0, cannon.getZ() + 0.5, stack.copy());
        refund.setDefaultPickUpDelay();
        if (level.addFreshEntity(refund)) {
            return;
        }

        throw new IllegalStateException("Could not return " + stack + " beside the schematicannon at " + cannon + '.');
    }

    public record Result(boolean placed, ItemStack missingItem) {}
}
