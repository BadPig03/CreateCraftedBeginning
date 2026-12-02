package net.ty.createcraftedbeginning.content.airtights.schematic;

import com.simibubi.create.api.schematic.state.SchematicStateFilter;
import com.simibubi.create.api.schematic.state.SchematicStateFilterRegistry;
import com.simibubi.create.api.schematic.state.SchematicStateFilterRegistry.StateFilter;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.schematics.cannon.LaunchedItem.ForBlockState;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerSchematic;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AirtightSchematicLanding {
    public static final String BLOCKED_STATUS = "ccbBlockedMachine";
    public static final String TOWER_FINISHER_BLOCKED_STATUS = "ccbTowerFinisherBlocked";

    private static final int PLACEMENT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String COMPOUND_KEY_X = "x";
    private static final String COMPOUND_KEY_Y = "y";
    private static final String COMPOUND_KEY_Z = "z";

    private AirtightSchematicLanding() {
    }

    public static @Nullable Pause landCheckedShot(SchematicannonBlockEntity cannon, Level level, ForBlockState shot, Predicate<StackRequirement> hasMaterial) {
        BlockPos target = shot.target;
        if (!(level instanceof ServerLevel server) || !AirtightSchematicPlacement.isAccessible(server, target)) {
            return new Pause(BLOCKED_STATUS, ItemStack.EMPTY);
        }

        BlockState state = shot.state;
        CompoundTag data = shot.data;
        BlockEntity plan;
        if (data != null && state.getBlock() instanceof EntityBlock block) {
            plan = block.newBlockEntity(target, state);
            if (plan != null) {
                plan.loadWithComponents(data.copy(), level.registryAccess());
            }
        }
        else {
            plan = null;
        }
        if (AirtightSchematicPlacement.canReuseTowerShell(level, target, state, plan)) {
            return null;
        }
        if (AirtightSchematicPlacement.findCannonObstruction(level, target, state, plan) != null) {
            String status = AirtightFractionationTowerSchematic.hasUnformedShellAtFinisher(level, target, plan) ? TOWER_FINISHER_BLOCKED_STATUS : BLOCKED_STATUS;
            return new Pause(status, ItemStack.EMPTY);
        }

        cannon.findInventories();
        if (!cannon.hasCreativeCrate && cannon.remainingFuel <= 0) {
            return new Pause("noGunpowder", ItemStack.EMPTY);
        }

        ItemRequirement requirement = ItemRequirement.of(state, plan);
        if (requirement.isInvalid()) {
            return new Pause(BLOCKED_STATUS, ItemStack.EMPTY);
        }

        List<StackRequirement> materials = requirement.getRequiredItems();
        for (StackRequirement material : materials) {
            if (hasMaterial.test(material)) {
                continue;
            }

            return new Pause("missingBlock", material.stack);
        }
        boolean free = cannon.hasCreativeCrate;
        BlockPos cannonPos = cannon.getBlockPos();
        List<StackRequirement> payable = free ? List.of() : materials;
        AirtightSchematicPayment payment = new AirtightSchematicPayment(server, cannonPos, payable, stack -> returnMaterial(level, cannonPos, stack));
        if (!new ResourceTransaction().add(payment).commit(() -> place(level, target, state, shot.stack, data, plan))) {
            ItemStack missing = payment.getMissingItem();
            if (missing.isEmpty()) {
                return new Pause(BLOCKED_STATUS, ItemStack.EMPTY);
            }

            return new Pause("missingBlock", missing);
        }

        cannon.blocksPlaced++;
        if (!free) {
            cannon.remainingFuel--;
        }

        return null;
    }

    public static boolean placeCreativeTower(Level level, BlockPos target, BlockState state, @Nullable BlockEntity plan) {
        CompoundTag data = BlockHelper.prepareBlockEntityData(level, state, plan);
        return place(level, target, state, ItemStack.EMPTY, data, plan);
    }

    private static boolean place(Level level, BlockPos target, BlockState planned, ItemStack stack, @Nullable CompoundTag data, @Nullable BlockEntity plan) {
        if (!AirtightSchematicPlacement.isAccessible(level, target)) {
            return false;
        }

        BlockEntity previousEntity = level.getBlockEntity(target);
        BlockState state = resolveState(planned, previousEntity);
        if (!state.is(planned.getBlock()) || AirtightSchematicPlacement.findCannonObstruction(level, target, state, plan) != null) {
            return false;
        }

        SchematicBlockWrite center = new SchematicBlockWrite(level, target, state, PLACEMENT_FLAGS);
        ResourceTransaction placement = new ResourceTransaction().add(ResourceTransaction.participant(() -> true, () -> center, () -> center.write() && finishPlacement(level, target, state, stack, data, plan, center), SchematicBlockWrite::restore));
        if (state.getBlock() instanceof SchematicMachine machine) {
            return machine.placeSchematicStructure(level, target, state, () -> placement.commit(() -> machine.hasCompleteSchematicStructure(level, target, state)));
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

    private static boolean finishPlacement(Level level, BlockPos target, BlockState state, ItemStack stack, @Nullable CompoundTag data, @Nullable BlockEntity plan, SchematicBlockWrite center) {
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
        if (!center.isCurrent()) {
            return false;
        }

        state.getBlock().setPlacedBy(level, target, state, null, stack);
        return center.isCurrent() && (!(state.getBlock() instanceof AirtightFractionationTowerBlock) || AirtightFractionationTowerSchematic.finishPlacement(level, target, plan));
    }

    private static void returnMaterial(Level level, BlockPos cannon, ItemStack stack) {
        ItemEntity refund = new ItemEntity(level, cannon.getX() + 0.5, cannon.getY() + 1.0, cannon.getZ() + 0.5, stack.copy());
        refund.setDefaultPickUpDelay();
        if (level.addFreshEntity(refund)) {
            return;
        }

        throw new IllegalStateException("Failed to return " + stack + " beside the schematicannon at " + cannon + '.');
    }

    public record Pause(String status, ItemStack missingItem) {}
}
