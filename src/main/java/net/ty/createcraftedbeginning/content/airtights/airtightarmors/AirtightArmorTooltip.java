package net.ty.createcraftedbeginning.content.airtights.airtightarmors;

import com.simibubi.create.foundation.item.TooltipHelper;
import net.createmod.catnip.lang.FontHelper.Palette;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandler;
import net.ty.createcraftedbeginning.api.armorhandlers.AirtightArmorsHandlers;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.ClientContextBridge;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightArmorTooltip {
    private AirtightArmorTooltip() {
    }

    public static void append(EquipmentSlot slot, List<Component> tooltip, TooltipFlag tooltipFlag) {
        Player player = ClientContextBridge.getClientPlayer();
        if (player == null) {
            return;
        }

        if (AirtightArmorSet.isEntireArmoredUp(player) && tooltipFlag.hasShiftDown()) {
            tooltip.add(CCBLang.translate("gui.airtight_armors.fire_immune_condition").style(ChatFormatting.GRAY).component());
            tooltip.addAll(TooltipHelper.cutTextComponent(CCBLang.translateDirect("gui.airtight_armors.fire_immune_behaviour"), Palette.STANDARD_CREATE));
        }

        GasStack gas = CanisterContainerClients.getDisplayedEquipmentGasState().content();
        if (gas.isEmpty()) {
            tooltip.add(CCBLang.translate("gui.gas_tools.requires_equipment_fuel").style(ChatFormatting.GRAY).component());
            return;
        }

        if (slot != EquipmentSlot.CHEST) {
            return;
        }

        tooltip.add(CommonComponents.EMPTY);
        tooltip.add(CCBLang.gasName(gas).add(CCBLang.translate("gui.gas_tools.content")).style(ChatFormatting.GRAY).component());

        AirtightArmorsHandler handler = AirtightArmorsHandlers.resolveForEquipment(gas.getGasType());
        int flightDuration = handler.getElytraRocketDuration();
        if (flightDuration == 0) {
            tooltip.add(CCBLang.translate("gui.airtight_armors.elytra_boost_disabled").style(ChatFormatting.GRAY).component());
            return;
        }

        tooltip.add(CCBLang.translate("gui.airtight_armors.elytra_rocket_duration", flightDuration).style(ChatFormatting.DARK_GREEN).component());
    }
}
