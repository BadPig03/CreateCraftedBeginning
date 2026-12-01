package net.ty.createcraftedbeginning.content.airtights.creativeairtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AbstractAirtightTankItem;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CreativeAirtightTankItem extends AbstractAirtightTankItem {
    public CreativeAirtightTankItem(Block block, Properties properties) {
        super(block, properties);
    }
}
