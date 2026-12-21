package net.ty.createcraftedbeginning.content.icecreams;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.recipe.interfaces.CreativeCoolingSource;
import net.ty.createcraftedbeginning.registry.registrate.IceCreamRegistration;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CreativeIceCreamItem extends Item implements CreativeCoolingSource {
    private static final int MIN_CREATIVE_PERMISSION_LEVEL = 2;

    public CreativeIceCreamItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        ItemStack finishedStack = super.finishUsingItem(stack, level, livingEntity);
        if (level.isClientSide || !(livingEntity instanceof ServerPlayer serverPlayer)) {
            return finishedStack;
        }

        if (serverPlayer.isCreative()) {
            return finishedStack;
        }

        if (serverPlayer.server.getProfilePermissions(serverPlayer.getGameProfile()) < MIN_CREATIVE_PERMISSION_LEVEL) {
            return finishedStack;
        }

        serverPlayer.setGameMode(GameType.CREATIVE);
        return finishedStack;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return IceCreamRegistration.EAT_DURATION_TICKS;
    }
}
