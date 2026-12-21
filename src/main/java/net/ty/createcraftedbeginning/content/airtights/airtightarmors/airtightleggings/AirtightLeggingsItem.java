package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightleggings;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments.Mutable;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.AirtightArmorTooltip;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.AirtightBaseArmorItem;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightleggings.upgrades.BlastProtectionUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightleggings.upgrades.SwiftSneakUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradableMenu;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightLeggingsItem extends AirtightBaseArmorItem implements MenuProvider {
    private static final ResourceLocation ID = CCBAPI.asResource("airtight_leggings");

    private static final int BLAST_PROTECTION_LEVEL = 4;
    private static final double SNEAKING_SPEED_BONUS = 0.45;

    public AirtightLeggingsItem(Properties properties) {
        super(Type.LEGGINGS, properties);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack leggings) {
        ItemAttributeModifiers modifiers = super.getDefaultAttributeModifiers(leggings);
        if (!SwiftSneakUpgrade.INSTANCE.canApply(leggings)) {
            return modifiers;
        }

        modifiers = modifiers.withModifierAdded(Attributes.SNEAKING_SPEED, new AttributeModifier(ID, SNEAKING_SPEED_BONUS, Operation.ADD_VALUE), EquipmentSlotGroup.LEGS);
        return modifiers;
    }

    @Override
    public int getEnchantmentLevel(ItemStack leggings, Holder<Enchantment> enchantment) {
        int existingLevel = super.getEnchantmentLevel(leggings, enchantment);
        if (enchantment.is(Enchantments.BLAST_PROTECTION) && BlastProtectionUpgrade.INSTANCE.canApply(leggings)) {
            return Math.max(BLAST_PROTECTION_LEVEL, existingLevel);
        }

        return existingLevel;
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack leggings, RegistryLookup<Enchantment> lookup) {
        ItemEnchantments enchantments = super.getAllEnchantments(leggings, lookup);
        if (!BlastProtectionUpgrade.INSTANCE.canApply(leggings)) {
            return enchantments;
        }

        Mutable mutableEnchantments = new Mutable(enchantments);
        Holder<Enchantment> blastProtection = lookup.getOrThrow(Enchantments.BLAST_PROTECTION);
        mutableEnchantments.set(blastProtection, Math.max(BLAST_PROTECTION_LEVEL, enchantments.getLevel(blastProtection)));
        return mutableEnchantments.toImmutable();
    }

    @Override
    public boolean isDamageable(ItemStack leggings) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }

        ItemStack leggings = player.getItemInHand(hand);
        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return AirtightLeggingsItem.this.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player menuPlayer) {
                return new AirtightLeggingsMenu(CCBMenuTypes.AIRTIGHT_LEGGINGS_MENU.get(), containerId, playerInventory, leggings, hand);
            }
        };
        return AirtightUpgradableMenu.open(player, hand, AirtightUpgradableMenu.MATERIAL_SLOT_COUNT, provider);
    }

    @Override
    public boolean isBarVisible(ItemStack leggings) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().isBarVisible();
    }

    @Override
    public int getBarWidth(ItemStack leggings) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarWidth();
    }

    @Override
    public int getBarColor(ItemStack leggings) {
        return CanisterContainerClients.getDisplayedEquipmentGasState().getBarColor();
    }

    @Override
    public void appendHoverText(ItemStack leggings, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        AirtightArmorTooltip.append(EquipmentSlot.LEGS, tooltip, tooltipFlag);
    }

    @Override
    public boolean isEnchantable(ItemStack leggings) {
        return true;
    }

    @Override
    public Component getDisplayName() {
        return getDescription();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        InteractionHand sourceHand = player.getMainHandItem().is(this) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack leggings = player.getItemInHand(sourceHand);
        if (!leggings.is(this) || AirtightUpgradableMenu.hasOverflow(leggings, AirtightUpgradableMenu.MATERIAL_SLOT_COUNT)) {
            return null;
        }

        return new AirtightLeggingsMenu(CCBMenuTypes.AIRTIGHT_LEGGINGS_MENU.get(), containerId, playerInventory, leggings, sourceHand);
    }
}
