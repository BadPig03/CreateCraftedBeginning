package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.drillhandlers.AirtightDrillHandlers;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.HandheldDrillAttackModeButton;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradableMenu;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightHandheldDrillItem extends PickaxeItem implements MenuProvider {
    private static final int USE_DURATION = 72000;
    private static final int ATTACK_WARMUP_TICKS = 4;
    private static final int ATTACK_INTERVAL_TICKS = 4;
    private static final float NETHERITE_SPEED_MULTIPLIER = 3;

    public AirtightHandheldDrillItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack drill, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack drill, LivingEntity target, LivingEntity attacker) {
    }

    @Override
    public boolean isValidRepairItem(ItemStack drill, ItemStack repair) {
        return false;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack drill, Player player, Entity entity) {
        return HandheldDrillAttackModeButton.INSTANCE.isActive(player, drill);
    }

    @Override
    public boolean isDamageable(ItemStack drill) {
        return false;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack drill, int remainingUseDuration) {
        if (!(entity instanceof Player player) || level.isClientSide) {
            return;
        }

        if (!HandheldDrillAttackModeButton.INSTANCE.isActive(player, drill)) {
            player.stopUsingItem();
            return;
        }

        int usedTicks = USE_DURATION - remainingUseDuration;
        if (usedTicks <= ATTACK_WARMUP_TICKS || !Mth.isMultipleOf(usedTicks, ATTACK_INTERVAL_TICKS)) {
            return;
        }

        GasStack gasContent = CanisterContainerSuppliers.getFirstEquipmentFuel(player);
        if (gasContent.isEmpty()) {
            player.stopUsingItem();
            return;
        }

        AirtightHandheldDrillAttack.doDrillAttack(player, level);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }

        ItemStack drill = context.getItemInHand();
        if (player.isShiftKeyDown() || HandheldDrillAttackModeButton.INSTANCE.isActive(player, drill)) {
            return use(context.getLevel(), player, context.getHand()).getResult();
        }

        return InteractionResult.PASS;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return Tiers.NETHERITE.getSpeed() * NETHERITE_SPEED_MULTIPLIER;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack drill = player.getItemInHand(hand);
        if (hand == InteractionHand.OFF_HAND) {
            return InteractionResultHolder.fail(drill);
        }

        if (player.isShiftKeyDown()) {
            return AirtightUpgradableMenu.open(player, hand, AirtightHandheldDrillMenu.MAX_SLOTS, this);
        }

        if (!HandheldDrillAttackModeButton.INSTANCE.canApply(drill) || CanisterContainerSuppliers.getFirstEquipmentFuel(player).isEmpty()) {
            return InteractionResultHolder.fail(drill);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(drill);
    }

    @Override
    public boolean isBarVisible(ItemStack drill) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().isBarVisible();
    }

    @Override
    public int getBarWidth(ItemStack drill) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarWidth();
    }

    @Override
    public int getBarColor(ItemStack drill) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarColor();
    }

    @Override
    public boolean mineBlock(ItemStack drill, Level level, BlockState state, BlockPos pos, LivingEntity miningEntity) {
        return miningEntity instanceof Player && level instanceof ServerLevel;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack drill, BlockState state) {
        return true;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack drill) {
        return UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack drill, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendHoverText(ItemStack drill, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        GasStack gasContent = CanisterContainerClients.getDisplayedEquipmentGasState().content();
        if (gasContent.isEmpty()) {
            return;
        }

        tooltip.add(CommonComponents.EMPTY);
        tooltip.add(CCBLang.gasName(gasContent).add(CCBLang.translate("gui.gas_tools.content")).style(ChatFormatting.GRAY).component());
        AirtightDrillHandlers.resolveForEquipment(gasContent.getGasType()).appendHoverText(drill, context, tooltip, tooltipFlag);
    }

    @Override
    public boolean isEnchantable(ItemStack drill) {
        return true;
    }

    @Override
    public Component getDisplayName() {
        return getDescription();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        ItemStack drill = player.getMainHandItem();
        if (!drill.is(this) || AirtightUpgradableMenu.hasOverflow(drill, AirtightHandheldDrillMenu.MAX_SLOTS)) {
            return null;
        }

        return new AirtightHandheldDrillMenu(CCBMenuTypes.AIRTIGHT_HANDHELD_DRILL_MENU.get(), containerId, playerInventory, drill, InteractionHand.MAIN_HAND);
    }
}
