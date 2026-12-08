package net.ty.createcraftedbeginning.api.drillhandlers;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AirtightDrillHandler {
    int BASE_DAMAGE_AMOUNT = 1;

    int MAX_DAMAGE_BONUS = Integer.MAX_VALUE - BASE_DAMAGE_AMOUNT;

    static boolean isValidDamageBonus(int bonus) {
        return bonus >= 0 && bonus <= MAX_DAMAGE_BONUS;
    }

    /** Returns the bonus added to base hit damage, from zero through {@link #MAX_DAMAGE_BONUS}. */
    int getDamageAddition();

    /** Scales base gas costs for mining and attacks. The multiplier must be finite and non-negative. */
    double getConsumptionMultiplier();

    default void appendHoverText(ItemStack drill, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(CCBAPI.MOD_ID + ".gui.airtight_handheld_drill.attack_damage", getDamageAddition()).withStyle(ChatFormatting.DARK_GREEN));
        appendAdditionalHoverText(drill, context, tooltip, flag);
    }

    /**
     * Appends gas-specific lines after the standard damage bonus. Override this hook instead of
     * {@link #appendHoverText} to keep the handler compatible with partial updates.
     */
    default void appendAdditionalHoverText(ItemStack drill, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    }

    /** Runs on the server for each target whose drill hit and gas payment succeeded. */
    default void extraBehaviour(LivingEntity entity, Player player, ServerLevel serverLevel) {
        Vec3 position = entity.position();
        serverLevel.sendParticles(ParticleTypes.CRIT, position.x, position.y + entity.getBbHeight() / 2, position.z, serverLevel.random.nextInt(5, 15), 0.4, 0.25, 0.4, 0);
    }
}
