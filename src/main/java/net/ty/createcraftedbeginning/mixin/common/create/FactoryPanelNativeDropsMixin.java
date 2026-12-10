package net.ty.createcraftedbeginning.mixin.common.create;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeRemoval;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.ParametersAreNonnullByDefault;

import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelBlock.class, remap = false)
public abstract class FactoryPanelNativeDropsMixin extends FaceAttachedHorizontalDirectionalBlock {
    protected FactoryPanelNativeDropsMixin(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof FactoryPanelBlockEntity host && host.panels.get(FactoryPanelBlock.getTargetedSlot(pos, state, target.getLocation())) instanceof GasFactoryGaugeBehaviour gas && gas.isActive()) {
            return CCBItems.GAS_FACTORY_GAUGE.asStack();
        }

        return super.getCloneItemStack(state, target, level, pos, player);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof FactoryPanelBlockEntity host)) {
            return drops;
        }

        for (FactoryPanelBehaviour panel : host.panels.values()) {
            if (!panel.isActive()) {
                continue;
            }

            if (panel instanceof GasFactoryGaugeBehaviour) {
                return GasGaugeRemoval.replaceBaseDrop(drops);
            }

            break;
        }
        return drops;
    }
}
