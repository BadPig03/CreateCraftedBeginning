package net.ty.createcraftedbeginning.content.airtights.handlers.drill;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record UltrawarmAirDrillHandler(int damageAddition, double consumptionMultiplier) implements AirtightDrillHandler {
    private static final int BURNING_SECONDS = 4;

    @Override
    public int getDamageAddition() {
        return damageAddition;
    }

    @Override
    public double getConsumptionMultiplier() {
        return consumptionMultiplier;
    }

    @Override
    public void appendAdditionalHoverText(ItemStack drill, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        MutableComponent advancedBurningTime = flag.isAdvanced() ? CCBLang.text(" [+" + BURNING_SECONDS + ']').component() : Component.empty();
        tooltip.add(CCBLang.translate("gui.airtight_handheld_drill.burning_time", BURNING_SECONDS).add(advancedBurningTime.withStyle(ChatFormatting.GRAY)).style(ChatFormatting.DARK_GREEN).component());
    }

    @Override
    public void extraBehaviour(LivingEntity entity, Player player, ServerLevel serverLevel) {
        AirtightDrillHandler.super.extraBehaviour(entity, player, serverLevel);
        entity.igniteForSeconds(BURNING_SECONDS);
    }
}
