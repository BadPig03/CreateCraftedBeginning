package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightTankItem extends AbstractAirtightTankItem {
    public AirtightTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    InteractionResult placePrimaryTank(BlockPlaceContext context) {
        InteractionResult result = super.placePrimaryTank(context);
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!result.consumesAction() || level.isClientSide || player == null || !player.isCreative()) {
            return result;
        }

        CustomData data = context.getItemInHand().get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || !data.contains(AirtightTankSerialization.COMPOUND_KEY_PICKED_GAS) || !(level.getBlockEntity(context.getClickedPos()) instanceof AirtightTankBlockEntity tank)) {
            return result;
        }

        GasStack gas = GasStack.parseOptional(level.registryAccess(), data.copyTag().getCompound(AirtightTankSerialization.COMPOUND_KEY_PICKED_GAS));
        long limit = GasPressure.amount(AirtightTankBlockEntity.getVolumePerBlock(), GasPressureLimits.HARD_PRESSURE_PA);
        tank.getCapability().fill(gas.copyWithAmount(Math.min(gas.getAmount(), limit)), GasAction.EXECUTE);
        return result;
    }

    @Override
    protected void stripPlacementData(CompoundTag blockEntityTag) {
        super.stripPlacementData(blockEntityTag);
        blockEntityTag.remove(AirtightTankSerialization.COMPOUND_KEY_CORE);
        blockEntityTag.remove(AirtightTankSerializationSupport.COMPOUND_KEY_TANK_CONTENT);
        blockEntityTag.remove(AirtightTankSerialization.COMPOUND_KEY_PENDING_OVERFLOW);
    }
}
