package net.ty.createcraftedbeginning.content.airtights.schematic;

import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower.AirtightFractionationTowerSchematic;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineGeometry;
import net.ty.createcraftedbeginning.content.airtights.teslaturbine.TeslaTurbineNozzleBlock;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AirtightSchematicPlacement {
    private AirtightSchematicPlacement() {
    }

    public static boolean isAccessible(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos) && level.isLoaded(pos);
    }

    public static boolean requiresStructureCheck(Block block) {
        return block instanceof SchematicMachine || block instanceof TeslaTurbineNozzleBlock || block instanceof AirtightFractionationTowerBlock;
    }

    public static boolean canReuseTowerShell(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity plan) {
        return state.getBlock() instanceof AirtightFractionationTowerBlock && isAccessible(level, pos) && level.getBlockState(pos) == state && AirtightFractionationTowerSchematic.canReuseShell(level, pos, plan);
    }

    public static @Nullable BlockPos findCannonObstruction(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity plan) {
        Block block = state.getBlock();
        if (block instanceof SchematicMachine machine) {
            return machine.findSchematicObstruction(level, pos, state);
        }
        if (block instanceof AirtightFractionationTowerBlock) {
            return AirtightFractionationTowerSchematic.findObstruction(level, pos, plan, true);
        }
        if (block instanceof TeslaTurbineNozzleBlock && !TeslaTurbineNozzleBlock.hasSchematicSupport(level, pos, state.getValue(TeslaTurbineNozzleBlock.FACING))) {
            return pos;
        }

        return null;
    }

    public static @Nullable BlockPos findCreativeObstruction(Level level, SchematicLevel layout, BlockPos anchor, Predicate<BlockPos> canPlaceTarget) {
        Set<BlockPos> claimed = new HashSet<>();
        Set<BlockPos> positions = layout.getAllPositions();
        for (BlockPos relative : positions) {
            BlockPos pos = anchor.offset(relative);
            BlockState state = layout.getBlockState(pos);
            Block block = state.getBlock();
            if (!requiresStructureCheck(block)) {
                continue;
            }

            if (!claimed.add(pos)) {
                return pos;
            }

            BlockPos obstruction = findCreativeFootprintObstruction(level, pos, state, canPlaceTarget);
            if (obstruction != null) {
                return obstruction;
            }

            if (block instanceof SchematicMachine machine) {
                obstruction = machine.findRejectedShell(pos, state, (part, shell) -> {
                    if (!claimed.add(part.immutable())) {
                        return false;
                    }
                    if (!positions.contains(part.subtract(anchor))) {
                        return true;
                    }

                    BlockState planned = layout.getBlockState(part);
                    return planned.isAir() || SchematicShellPlacement.matches(planned, shell);
                });
                if (obstruction != null) {
                    return obstruction;
                }

                continue;
            }
            if (block instanceof AirtightFractionationTowerBlock) {
                obstruction = AirtightFractionationTowerSchematic.findObstruction(level, pos, layout.getBlockEntity(pos), false);
                if (obstruction != null) {
                    return obstruction;
                }

                continue;
            }
            if (!(block instanceof TeslaTurbineNozzleBlock)) {
                continue;
            }

            Direction facing = state.getValue(TeslaTurbineNozzleBlock.FACING);
            if (TeslaTurbineNozzleBlock.hasSchematicSupport(level, pos, facing) || TeslaTurbineGeometry.hasPlannedNozzleSupport(level, layout, pos, facing)) {
                continue;
            }

            return pos;
        }
        return null;
    }

    private static @Nullable BlockPos findCreativeFootprintObstruction(Level level, BlockPos pos, BlockState state, Predicate<BlockPos> canPlaceTarget) {
        if (!isAccessible(level, pos) || level.getBlockState(pos) != state && !canPlaceTarget.test(pos)) {
            return pos;
        }

        if (state.getBlock() instanceof SchematicMachine machine) {
            return machine.findSchematicObstruction(level, pos, state);
        }

        return null;
    }
}
