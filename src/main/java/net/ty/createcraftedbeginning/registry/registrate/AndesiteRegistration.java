package net.ty.createcraftedbeginning.registry.registrate;

import com.simibubi.create.content.processing.AssemblyOperatorBlockItem;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.ty.createcraftedbeginning.config.CCBStress;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsBlock;
import net.ty.createcraftedbeginning.foundation.block.CCBSharedProperties;
import org.jetbrains.annotations.Contract;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AndesiteRegistration {
    private AndesiteRegistration() {
    }

    @Contract(pure = true)
    public static NonNullUnaryOperator<BlockBuilder<BellowsBlock, CreateRegistrate>> bellows() {
        return builder -> builder.initialProperties(CCBSharedProperties::stone).properties(properties -> properties.noOcclusion().mapColor(MapColor.PODZOL).sound(SoundType.WOOD)).tag(BlockTags.MINEABLE_WITH_AXE, BlockTags.MINEABLE_WITH_PICKAXE).transform(CCBStress.setImpact(2)).blockstate((context, provider) -> provider.horizontalBlock(context.get(), provider.models().getExistingFile(provider.modLoc("block/bellows/block")))).item(AssemblyOperatorBlockItem::new).model(AssetLookup::customItemModel).build();
    }
}
