package net.ty.createcraftedbeginning.content.crates.sturdycrate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.crates.PortableCrateBlockItem;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SturdyCrateBlockItem extends PortableCrateBlockItem {
    public SturdyCrateBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack crate, Slot slot, ClickAction action, Player player) {
        return SturdyCrateMenuTransfer.clickSlot(crate, slot, action, player);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack crate, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
        return SturdyCrateMenuTransfer.clickCrate(crate, carried, slot, action, player, cursor);
    }

    @Override
    public void onDestroyed(ItemEntity itemEntity, DamageSource damageSource) {
        Level level = itemEntity.level();
        if (level.isClientSide) {
            return;
        }

        ItemStack crateStack = itemEntity.getItem();
        if (crateStack.isEmpty()) {
            return;
        }

        Vec3 movement = itemEntity.getDeltaMovement();
        ItemEntity replacement = new ItemEntity(level, itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), crateStack.copy(), movement.x, movement.y, movement.z);
        replacement.setTarget(itemEntity.getTarget());
        replacement.setDefaultPickUpDelay();
        level.addFreshEntity(replacement);
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return false;
    }
}
