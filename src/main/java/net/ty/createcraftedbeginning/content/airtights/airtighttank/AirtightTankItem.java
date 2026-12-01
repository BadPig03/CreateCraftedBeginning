package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightTankItem extends AbstractAirtightTankItem {
    public AirtightTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected void stripPlacementData(CompoundTag blockEntityTag) {
        super.stripPlacementData(blockEntityTag);
        blockEntityTag.remove(AirtightTankSerialization.COMPOUND_KEY_CORE);
        blockEntityTag.remove(AirtightTankSerializationSupport.COMPOUND_KEY_TANK_CONTENT);
        blockEntityTag.remove(AirtightTankSerialization.COMPOUND_KEY_PENDING_OVERFLOW);
    }
}
