package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record MountedOpticBlocks(Contraption carrier) implements BlockGetter {
    @Override
    public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        StructureBlockInfo block = carrier.getBlocks().get(pos);
        if (block == null) {
            return null;
        }

        CompoundTag tag = block.nbt();
        if (tag == null) {
            return null;
        }

        return BlockEntity.loadStatic(pos.immutable(), block.state(), tag.copy(), carrier.getContraptionWorld().registryAccess());
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        StructureBlockInfo block = carrier.getBlocks().get(pos);
        if (block == null) {
            return Blocks.AIR.defaultBlockState();
        }

        return block.state();
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Override
    public int getHeight() {
        return carrier.getContraptionWorld().getHeight();
    }

    @Override
    public int getMinBuildHeight() {
        return carrier.getContraptionWorld().getMinBuildHeight();
    }
}
