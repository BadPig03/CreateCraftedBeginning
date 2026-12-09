package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.Util;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ChestplateRocket {
    private static final String COMPOUND_KEY_CHESTPLATE_BOOST = CCBAPI.MOD_ID + ":chestplate_boost";
    private static final CompoundTag BOOST_MARKER = Util.make(new CompoundTag(), tag -> tag.putBoolean(COMPOUND_KEY_CHESTPLATE_BOOST, true));

    private ChestplateRocket() {
    }

    public static boolean launch(Player player, int flightDuration) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(flightDuration, List.of()));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.merge(BOOST_MARKER));
        Level level = player.level();
        FireworkRocketEntity rocket = new FireworkRocketEntity(level, stack, player);
        rocket.setSilent(true);
        return level.addFreshEntity(rocket);
    }

    public static boolean isChestplateRocket(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.matchedBy(BOOST_MARKER);
    }
}
