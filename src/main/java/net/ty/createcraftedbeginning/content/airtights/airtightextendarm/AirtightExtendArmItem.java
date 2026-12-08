package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmHandler;
import net.ty.createcraftedbeginning.api.armhandlers.AirtightArmHandlers;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightExtendArmItem extends Item {
    public AirtightExtendArmItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack arm) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().isBarVisible();
    }

    @Override
    public int getBarWidth(ItemStack arm) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarWidth();
    }

    @Override
    public int getBarColor(ItemStack arm) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarColor();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack arm, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        GasStack displayedGas = CanisterContainerClients.getDisplayedEquipmentGasState().content();
        if (displayedGas.isEmpty()) {
            tooltip.add(CCBLang.translate("gui.gas_tools.requires_equipment_fuel").style(ChatFormatting.GRAY).component());
            return;
        }

        AirtightArmHandler armHandler = AirtightArmHandlers.resolveForEquipment(displayedGas.getGasType());

        tooltip.add(CommonComponents.EMPTY);
        tooltip.add(CCBLang.gasName(displayedGas).add(CCBLang.translate("gui.gas_tools.content")).style(ChatFormatting.GRAY).component());

        float consumptionMultiplier = armHandler.getGasConsumptionMultiplier();
        MutableComponent advancedConsumptionText = tooltipFlag.isAdvanced() ? CCBLang.text(" [x" + GasConsumptionMath.format(consumptionMultiplier) + ']').component() : Component.empty();
        tooltip.add(CCBLang.translate("gui.gas_tools.gas_consumption", GasConsumptionMath.formatPercent(consumptionMultiplier)).add(advancedConsumptionText.withStyle(ChatFormatting.GRAY)).style(ChatFormatting.DARK_GREEN).component());
        tooltip.add(CCBLang.translate("gui.airtight_extend_arm.block_interaction_range", GasConsumptionMath.format(armHandler.getIncreasedBlockInteractionRange())).style(ChatFormatting.DARK_GREEN).component());
        tooltip.add(CCBLang.translate("gui.airtight_extend_arm.entity_interaction_range", GasConsumptionMath.format(armHandler.getIncreasedEntityInteractionRange())).style(ChatFormatting.DARK_GREEN).component());
        tooltip.add(CCBLang.translate("gui.airtight_extend_arm.attack_knockback", GasConsumptionMath.format(armHandler.getIncreasedKnockback())).style(ChatFormatting.DARK_GREEN).component());
    }
}
