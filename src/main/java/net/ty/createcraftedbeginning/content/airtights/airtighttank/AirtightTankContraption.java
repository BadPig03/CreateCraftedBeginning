package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import com.google.common.collect.Multimap;
import com.simibubi.create.content.contraptions.StructureTransform;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.ty.createcraftedbeginning.content.airtights.creativeairtighttank.CreativeAirtightTankBlock;
import net.ty.createcraftedbeginning.content.airtights.creativeairtighttank.CreativeAirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.creativeairtighttank.CreativeAirtightTankMountedStorage;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorage;
import net.ty.createcraftedbeginning.gas.multiblock.GasTankMultiblockConnectivity;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightTankContraption {
    private AirtightTankContraption() {
    }

    public static Map<BlockPos, MountedGasStorage> splitPartialCaptures(ServerLevel level, BlockPos origin, Multimap<BlockPos, StructureBlockInfo> groups, BiConsumer<BlockPos, AbstractAirtightTankBlockEntity> recapture) {
        Map<BlockPos, MountedGasStorage> replacements = new HashMap<>();
        for (BlockPos key : List.copyOf(groups.keySet())) {
            Collection<StructureBlockInfo> parts = groups.get(key);
            Block block = parts.iterator().next().state().getBlock();
            if (!(block instanceof AirtightTankBlock) && !(block instanceof CreativeAirtightTankBlock)) {
                continue;
            }

            BlockPos controllerPos = origin.offset(key);
            if (!(level.getBlockEntity(controllerPos) instanceof AbstractAirtightTankBlockEntity controller) || !controller.isController() || parts.size() >= controller.getTotalTankSize()) {
                continue;
            }

            GasTankMultiblockConnectivity.splitMultiblock(controller);
            for (StructureBlockInfo part : groups.removeAll(key)) {
                BlockPos localPos = part.pos();
                if (!(level.getBlockEntity(origin.offset(localPos)) instanceof AbstractAirtightTankBlockEntity tank) || !tank.isController()) {
                    continue;
                }

                MountedGasStorage replacement;
                if (tank instanceof AirtightTankBlockEntity ordinary) {
                    replacement = AirtightTankMountedStorage.fromTank(ordinary);
                }
                else if (tank instanceof CreativeAirtightTankBlockEntity creative) {
                    replacement = CreativeAirtightTankMountedStorage.fromTank(creative);
                }
                else {
                    continue;
                }

                recapture.accept(localPos, tank);
                replacements.put(localPos, replacement);
            }
        }
        return replacements;
    }

    public static Map<BlockPos, BlockPos> landingSources(StructureTransform transform, Multimap<BlockPos, StructureBlockInfo> groups, Map<BlockPos, StructureBlockInfo> blocks) {
        Map<BlockPos, BlockPos> sources = new HashMap<>();
        for (BlockPos source : groups.keySet()) {
            StructureBlockInfo original = blocks.get(source);
            if (original == null || !(original.state().getBlock() instanceof AirtightTankBlock)) {
                continue;
            }

            CompoundTag tag = original.nbt();
            if (tag == null || tag.contains(AirtightTankSerializationSupport.COMPOUND_KEY_LAST_KNOWN_POS) || !tag.contains(AirtightTankSerializationSupport.COMPOUND_KEY_CONTROLLER_POS)) {
                continue;
            }

            BlockPos target = transform.unapply(NBTHelper.readBlockPos(tag, AirtightTankSerializationSupport.COMPOUND_KEY_CONTROLLER_POS));
            if (source.equals(target) || !blocks.containsKey(target)) {
                continue;
            }

            sources.put(target, source);
            sources.put(source, target);
        }
        return sources;
    }
}
