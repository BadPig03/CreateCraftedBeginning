package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtighthelmet;

import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.AirtightArmorTooltip;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.AirtightBaseArmorItem;
import net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtighthelmet.upgrades.GogglesUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradableMenu;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightHelmetItem extends AirtightBaseArmorItem implements MenuProvider {
    static {
        GogglesItem.addIsWearingPredicate(GogglesUpgrade.INSTANCE::canApply);
    }

    public AirtightHelmetItem(Properties properties) {
        super(Type.HELMET, properties);
    }

    @Override
    public boolean isEnderMask(ItemStack helmet, Player player, EnderMan endermanEntity) {
        return helmet.is(CCBItems.AIRTIGHT_HELMET);
    }

    @Override
    public boolean isDamageable(ItemStack helmet) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }

        ItemStack helmet = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(helmet, true);
        }

        MenuProvider provider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return AirtightHelmetItem.this.getDisplayName();
            }

            @Override
            public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player menuPlayer) {
                return new AirtightHelmetMenu(CCBMenuTypes.AIRTIGHT_HELMET_MENU.get(), containerId, playerInventory, helmet, hand);
            }
        };
        player.openMenu(provider, buffer -> AirtightUpgradableMenu.writeOpeningData(buffer, helmet, hand));
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.sidedSuccess(helmet, false);
    }

    @Override
    public boolean isBarVisible(ItemStack helmet) {
        return CanisterContainerClients.isBarVisible();
    }

    @Override
    public int getBarWidth(ItemStack helmet) {
        return CanisterContainerClients.getBarWidth();
    }

    @Override
    public int getBarColor(ItemStack helmet) {
        return CanisterContainerClients.getBarColor();
    }

    @Override
    public void appendHoverText(ItemStack helmet, TooltipContext context, List<Component> tooltip, TooltipFlag tooltipFlag) {
        AirtightArmorTooltip.append(EquipmentSlot.HEAD, tooltip, tooltipFlag);
    }

    @Override
    public boolean isEnchantable(ItemStack helmet) {
        return true;
    }

    @Override
    public Component getDisplayName() {
        return getDescription();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        InteractionHand sourceHand = player.getMainHandItem().is(this) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack helmet = player.getItemInHand(sourceHand);
        if (!helmet.is(this)) {
            return null;
        }

        return new AirtightHelmetMenu(CCBMenuTypes.AIRTIGHT_HELMET_MENU.get(), containerId, playerInventory, helmet, sourceHand);
    }
}
