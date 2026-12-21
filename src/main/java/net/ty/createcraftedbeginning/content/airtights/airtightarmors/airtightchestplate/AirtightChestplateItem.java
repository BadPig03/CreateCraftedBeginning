package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.AirtightArmorTooltip;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.ElytraUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate.upgrades.HasteUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradableMenu;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightChestplateItem extends AirtightChestplateArmorItem implements MenuProvider {
    private static final ResourceLocation ID = CCBAPI.asResource("airtight_chestplate");
    private static final double ATTACK_SPEED_BONUS = 0.2;
    private static final double BLOCK_BREAK_SPEED_BONUS = 0.4;
    private static final double SUBMERGED_MINING_SPEED_BONUS = 4;

    public AirtightChestplateItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack chestplate) {
        ItemAttributeModifiers modifiers = super.getDefaultAttributeModifiers(chestplate);
        if (!HasteUpgrade.INSTANCE.canApply(chestplate)) {
            return modifiers;
        }

        modifiers = modifiers.withModifierAdded(Attributes.ATTACK_SPEED, new AttributeModifier(ID, ATTACK_SPEED_BONUS, Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.CHEST).withModifierAdded(Attributes.BLOCK_BREAK_SPEED, new AttributeModifier(ID, BLOCK_BREAK_SPEED_BONUS, Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.CHEST).withModifierAdded(Attributes.SUBMERGED_MINING_SPEED, new AttributeModifier(ID, SUBMERGED_MINING_SPEED_BONUS, Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.CHEST);
        return modifiers;
    }

    @Override
    public boolean canElytraFly(ItemStack chestplate, LivingEntity entity) {
        return entity instanceof Player player && ElytraUpgrade.INSTANCE.canFly(player, chestplate);
    }

    @Override
    public boolean elytraFlightTick(ItemStack chestplate, LivingEntity entity, int flightTicks) {
        return entity instanceof Player player && ElytraUpgrade.INSTANCE.canFly(player, chestplate);
    }

    @Override
    public boolean isDamageable(ItemStack chestplate) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }

        ItemStack chestplate = player.getItemInHand(hand);
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return AirtightChestplateItem.this.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player menuPlayer) {
                return new AirtightChestplateMenu(CCBMenuTypes.AIRTIGHT_CHESTPLATE_MENU.get(), containerId, playerInventory, chestplate, hand);
            }
        };
        return AirtightUpgradableMenu.open(player, hand, AirtightUpgradableMenu.MATERIAL_SLOT_COUNT, provider);
    }

    @Override
    public boolean isBarVisible(ItemStack chestplate) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().isBarVisible();
    }

    @Override
    public int getBarWidth(ItemStack chestplate) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarWidth();
    }

    @Override
    public int getBarColor(ItemStack chestplate) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarColor();
    }

    @Override
    public void appendHoverText(ItemStack chestplate, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        AirtightArmorTooltip.append(EquipmentSlot.CHEST, tooltip, tooltipFlag);
    }

    @Override
    public boolean isEnchantable(ItemStack chestplate) {
        return true;
    }

    @Override
    public Component getDisplayName() {
        return getDescription();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        InteractionHand sourceHand = player.getMainHandItem().is(this) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack chestplate = player.getItemInHand(sourceHand);
        if (!chestplate.is(this) || AirtightUpgradableMenu.hasOverflow(chestplate, AirtightUpgradableMenu.MATERIAL_SLOT_COUNT)) {
            return null;
        }

        return new AirtightChestplateMenu(CCBMenuTypes.AIRTIGHT_CHESTPLATE_MENU.get(), containerId, playerInventory, chestplate, sourceHand);
    }
}
