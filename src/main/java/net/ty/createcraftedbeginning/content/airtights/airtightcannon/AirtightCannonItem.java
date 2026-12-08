package net.ty.createcraftedbeginning.content.airtights.airtightcannon;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.foundation.item.CustomArmPoseItem;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.canister.GasConsumptionMath;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonHandler;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonHandlers;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareSources;
import net.ty.createcraftedbeginning.api.weatherflares.WeatherFlareSources.Source;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightCannonItem extends Item implements CustomArmPoseItem {
    public AirtightCannonItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level world, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }

        return use(context.getLevel(), player, context.getHand()).getResult();
    }

    @Override
    public float getDestroySpeed(ItemStack cannon, BlockState state) {
        return 0;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack cannon = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(cannon);
        }

        Source flare = level.isClientSide ? null : WeatherFlareSources.findFirstSource(player);
        if (flare != null && CanisterContainerClients.getStoredGasType(player).isEmpty()) {
            return InteractionResultHolder.fail(cannon);
        }

        ItemStack main = player.getMainHandItem();
        if (main.is(this) && player.getOffhandItem().is(this)) {
            InteractionHand firingHand = main.has(AllDataComponents.SHAPER_SWAP) ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            if (hand != firingHand) {
                return InteractionResultHolder.pass(cannon);
            }
        }

        if (level.isClientSide) {
            if (CanisterContainerClients.getDisplayedGasContent().isEmpty() && CanisterContainerSuppliers.getFirstAvailableGasContent(player).isEmpty()) {
                return InteractionResultHolder.fail(cannon);
            }

            return InteractionResultHolder.success(cannon);
        }

        boolean fired = flare == null ? AirtightCannonShooting.spawnWindCharges(level, player, hand) : AirtightCannonShooting.fireFlares(level, player, hand, flare);
        if (!fired) {
            return InteractionResultHolder.fail(cannon);
        }

        return InteractionResultHolder.success(cannon);
    }

    @Override
    public boolean isBarVisible(ItemStack cannon) {
        return CanisterContainerClients.isBarVisible();
    }

    @Override
    public int getBarWidth(ItemStack cannon) {
        return CanisterContainerClients.getBarWidth();
    }

    @Override
    public int getBarColor(ItemStack cannon) {
        return CanisterContainerClients.getBarColor();
    }

    @Override
    public boolean mineBlock(ItemStack cannon, Level level, BlockState state, BlockPos pos, LivingEntity miningEntity) {
        return false;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack cannon, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        GasStack gasContent = CanisterContainerClients.getDisplayedGasContent();
        if (gasContent.isEmpty()) {
            return;
        }

        tooltip.add(CommonComponents.EMPTY);
        tooltip.add(CCBLang.gasName(gasContent).add(CCBLang.translate("gui.gas_tools.content")).style(ChatFormatting.GRAY).component());

        AirtightCannonHandler cannonHandler = AirtightCannonHandlers.resolveForEquipment(gasContent.getGasType());
        double gasConsumptionMultiplier = cannonHandler.getGasConsumptionMultiplier();
        cannonHandler.appendHoverText(cannon, context, tooltip, tooltipFlag);

        MutableComponent advancedMultiplierText = tooltipFlag.isAdvanced() ? CCBLang.text(" [x" + GasConsumptionMath.format(gasConsumptionMultiplier) + ']').component() : Component.empty();
        tooltip.add(CCBLang.translate("gui.gas_tools.gas_consumption", GasConsumptionMath.formatPercent(gasConsumptionMultiplier)).add(advancedMultiplierText.withStyle(ChatFormatting.GRAY)).style(ChatFormatting.DARK_GREEN).component());
    }

    @Override
    public boolean isEnchantable(ItemStack cannon) {
        return true;
    }

    @Override
    public boolean isValidRepairItem(ItemStack cannon, ItemStack repair) {
        return false;
    }

    @Override
    public boolean onEntitySwing(ItemStack cannon, LivingEntity entity, InteractionHand hand) {
        return true;
    }

    @Override
    public boolean supportsEnchantment(ItemStack cannon, Holder<Enchantment> enchantment) {
        return !enchantment.is(Enchantments.PIERCING) && super.supportsEnchantment(cannon, enchantment);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || newStack.getItem() != oldStack.getItem();
    }

    @Override
    public boolean isDamageable(ItemStack cannon) {
        return false;
    }

    @Override
    @Nullable
    public ArmPose getArmPose(ItemStack cannon, AbstractClientPlayer player, InteractionHand hand) {
        if (player.swinging) {
            return null;
        }

        return ArmPose.CROSSBOW_HOLD;
    }
}
