package net.ty.createcraftedbeginning.content.airtights.airtightfractionationtower;

import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AirtightFractionationTowerSchematic {
    static final int UNPLANNED = -1;
    static final int SHELL = 0;

    private AirtightFractionationTowerSchematic() {
    }

    public static void prepare(SchematicLevel layout, List<StructureBlockInfo> towerBlocks) {
        Map<BlockPos, Map<BlockPos, Integer>> towers = new HashMap<>();
        for (StructureBlockInfo part : towerBlocks) {
            CompoundTag tag = part.nbt();
            if (tag == null || !tag.contains(AirtightFractionationTowerSerialization.COMPOUND_KEY_ORIGIN, Tag.TAG_LONG)) {
                continue;
            }

            BlockPos source = BlockPos.of(tag.getLong(AirtightFractionationTowerSerialization.COMPOUND_KEY_ORIGIN));
            int height = tag.getInt(AirtightFractionationTowerSerialization.COMPOUND_KEY_HEIGHT);
            towers.computeIfAbsent(source, key -> new HashMap<>()).put(part.pos(), height);
        }
        for (Map<BlockPos, Integer> parts : towers.values()) {
            prepareTower(layout, parts);
        }
    }

    public static boolean canReuseShell(Level level, BlockPos pos, @Nullable BlockEntity plan) {
        return plan instanceof AirtightFractionationTowerBlockEntity planned && planned.getSchematicAssemblyHeight() == SHELL && level.getBlockEntity(pos) instanceof AirtightFractionationTowerBlockEntity actual && actual.getOrigin() == null;
    }

    public static boolean hasUnformedShellAtFinisher(Level level, BlockPos pos, @Nullable BlockEntity plan) {
        return plan instanceof AirtightFractionationTowerBlockEntity planned && isAssemblyHeight(planned.getSchematicAssemblyHeight()) && level.getBlockEntity(pos) instanceof AirtightFractionationTowerBlockEntity actual && actual.getOrigin() == null;
    }

    public static @Nullable BlockPos findObstruction(Level level, BlockPos pos, @Nullable BlockEntity plan, boolean checkExistingShell) {
        if (!(plan instanceof AirtightFractionationTowerBlockEntity planned)) {
            return pos;
        }

        int height = planned.getSchematicAssemblyHeight();
        if (height == UNPLANNED || level.getBlockEntity(pos) instanceof AirtightFractionationTowerBlockEntity existing && (existing.getOrigin() != null || height != SHELL)) {
            return pos;
        }
        if (!checkExistingShell || height == SHELL) {
            return null;
        }

        BlockPos origin = pos.subtract(boundsOffset(height));
        for (BlockPos member : BlockPos.betweenClosed(origin, pos)) {
            if (!member.equals(pos) && findShell(level, member, origin, height) == null) {
                return member.immutable();
            }
        }
        return null;
    }

    public static boolean finishPlacement(Level level, BlockPos corner, @Nullable BlockEntity plan) {
        if (!(plan instanceof AirtightFractionationTowerBlockEntity planned)) {
            return false;
        }

        int height = planned.getSchematicAssemblyHeight();
        if (height == SHELL) {
            return true;
        }
        if (!isAssemblyHeight(height)) {
            return false;
        }

        BlockPos origin = corner.subtract(boundsOffset(height));
        List<AirtightFractionationTowerBlockEntity> parts = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin, corner)) {
            AirtightFractionationTowerBlockEntity part = findShell(level, pos, origin, height);
            if (part == null) {
                return false;
            }

            parts.add(part);
        }
        ResourceTransaction assembly = new ResourceTransaction();
        for (AirtightFractionationTowerBlockEntity part : parts) {
            BlockPos pos = part.getBlockPos();
            assembly.add(ResourceTransaction.participant(() -> findShell(level, pos, origin, height) == part, () -> part.saveWithFullMetadata(level.registryAccess()), () -> {
                part.assemble(origin, height);
                return isAssembledPart(level, part, origin, height);
            }, snapshot -> {
                part.loadWithComponents(snapshot, level.registryAccess());
                part.invalidateCapabilities();
                part.notifyUpdate();
            }));
        }
        assembly.add(ResourceTransaction.participant(() -> true, () -> Boolean.TRUE, () -> parts.stream().allMatch(part -> isAssembledPart(level, part, origin, height) && level.getCapability(GasCapabilities.BLOCK, part.getBlockPos(), null) != null), ignored -> {}));
        return assembly.commit();
    }

    static boolean isAssemblyHeight(int height) {
        return height >= AirtightFractionationTowerBlock.MIN_HEIGHT && height <= AirtightFractionationTowerBlock.MAX_HEIGHT;
    }

    private static boolean isAssembledPart(Level level, AirtightFractionationTowerBlockEntity part, BlockPos origin, int height) {
        return level.getBlockEntity(part.getBlockPos()) == part && origin.equals(part.getOrigin()) && part.getHeight() == height;
    }

    private static void prepareTower(SchematicLevel layout, Map<BlockPos, Integer> parts) {
        BlockPos origin = parts.keySet().stream().min(BlockPos::compareTo).orElseThrow();
        int height = parts.get(origin);
        int width = AirtightFractionationTowerBlock.WIDTH;
        if (!isAssemblyHeight(height) || parts.size() != width * width * height) {
            return;
        }

        BlockPos corner = origin.offset(boundsOffset(height));
        List<AirtightFractionationTowerBlockEntity> plannedParts = new ArrayList<>(parts.size());
        for (BlockPos pos : BlockPos.betweenClosed(origin, corner)) {
            if (parts.getOrDefault(pos, UNPLANNED) != height || !(layout.getBlockEntity(pos) instanceof AirtightFractionationTowerBlockEntity part) || !hasCaps(layout.getBlockState(pos), pos.getY() - origin.getY(), height)) {
                return;
            }

            plannedParts.add(part);
        }
        for (AirtightFractionationTowerBlockEntity part : plannedParts) {
            part.setSchematicAssemblyHeight(corner.equals(part.getBlockPos()) ? height : SHELL);
        }
    }

    private static BlockPos boundsOffset(int height) {
        int edge = AirtightFractionationTowerBlock.WIDTH - 1;
        return new BlockPos(edge, height - 1, edge);
    }

    private static @Nullable AirtightFractionationTowerBlockEntity findShell(Level level, BlockPos pos, BlockPos origin, int height) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof AirtightFractionationTowerBlockEntity part) || part.getOrigin() != null || !hasCaps(level.getBlockState(pos), pos.getY() - origin.getY(), height)) {
            return null;
        }

        return part;
    }

    private static boolean hasCaps(BlockState state, int layer, int height) {
        return state.getBlock() instanceof AirtightFractionationTowerBlock && state.getValue(AirtightFractionationTowerBlock.BOTTOM) == (layer == 0) && state.getValue(AirtightFractionationTowerBlock.TOP) == (layer == height - 1);
    }
}
