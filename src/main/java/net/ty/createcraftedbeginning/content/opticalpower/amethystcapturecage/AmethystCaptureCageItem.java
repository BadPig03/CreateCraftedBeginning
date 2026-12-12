package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.simibubi.create.foundation.item.UncontainableBlockItem;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class AmethystCaptureCageItem extends UncontainableBlockItem {
    public AmethystCaptureCageItem(Block block, Properties properties) {
        super(block, properties);
    }

    static boolean isFilled(DataComponentMap components) {
        return components.has(CCBDataComponents.CAGED_MOB) || components.has(CCBDataComponents.CAGED_ITEM) || components.has(CCBDataComponents.CAGED_OUTPUT);
    }

    static void awardCapture(Player player, @Nullable Mob mob) {
        if (!(player instanceof ServerPlayer) || player instanceof FakePlayer) {
            return;
        }

        CCBAdvancements.MASTER_BALL.awardTo(player);
        if (mob == null || mob.getType() != EntityType.SHULKER) {
            return;
        }

        CCBAdvancements.LETS_GO_SHULKER.awardTo(player);
    }

    @SubscribeEvent
    private static void interact(EntityInteract event) {
        Player player = event.getEntity();
        ItemStack cage = event.getItemStack();
        if (player.isSpectator() || !(cage.getItem() instanceof AmethystCaptureCageItem)) {
            return;
        }

        if (!(event.getTarget() instanceof Mob mob)) {
            return;
        }

        InteractionResult result = captureMob(cage, player, mob);
        event.setCancellationResult(result);
        event.setCanceled(true);
    }

    private static InteractionResult captureMob(ItemStack cage, Player player, Mob mob) {
        if (isFilled(cage.getComponents())) {
            return InteractionResult.FAIL;
        }

        if (!(player.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        if (!player.canInteractWithEntity(mob, 0) || !player.hasLineOfSight(mob) || !AmethystCaptureRules.allows(player, mob)) {
            player.displayClientMessage(Component.translatable("item.createcraftedbeginning.amethyst_capture_cage.cannot_capture"), true);
            return InteractionResult.FAIL;
        }

        CompoundTag tag = new CompoundTag();
        if (!mob.save(tag)) {
            return InteractionResult.FAIL;
        }

        AmethystCaptureScoreboard.save(mob, tag);
        ItemStack emptyCages = cage.copyWithCount(cage.getCount() - 1);
        cage.setCount(1);
        cage.set(CCBDataComponents.CAGED_MOB, CustomData.of(tag));
        mob.discard();
        if (!emptyCages.isEmpty()) {
            player.getInventory().placeItemBackInInventory(emptyCages);
        }

        awardCapture(player, mob);
        CCBSoundEvents.AMETHYST_CAPTURE_CAGE_CAPTURE.playOnServer(level, mob.blockPosition());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        if (isFilled(stack.getComponents())) {
            return 1;
        }

        return super.getMaxStackSize(stack);
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack cage, Slot slot, ClickAction action, Player player) {
        return AmethystCaptureMenuTransfer.clickSlot(cage, slot, action, player);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack cage, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
        return AmethystCaptureMenuTransfer.clickCage(cage, carried, slot, action, player, cursor);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPlaceContext placement = new BlockPlaceContext(context);
        BlockPos pos = placement.getClickedPos();
        Level level = placement.getLevel();
        Player player = placement.getPlayer();
        if (player == null || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, placement.getClickedFace(), placement.getItemInHand())) {
            return InteractionResult.FAIL;
        }

        return place(placement);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack cage, UseOnContext context) {
        if (!context.isSecondaryUseActive() || !isFilled(cage.getComponents())) {
            return InteractionResult.PASS;
        }

        Player player = context.getPlayer();
        Direction face = context.getClickedFace();
        BlockPos pos = context.getClickedPos().relative(face);
        if (player == null || !player.mayUseItemAt(pos, face, cage)) {
            return InteractionResult.FAIL;
        }

        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        if (!level.isInWorldBounds(pos) || !level.mayInteract(player, pos)) {
            return InteractionResult.FAIL;
        }

        return AmethystCaptureRelease.at(cage, level, pos.getBottomCenter(), player);
    }

    @Override
    public void onDestroyed(ItemEntity drop, DamageSource source) {
        if (!(drop.level() instanceof ServerLevel level)) {
            return;
        }

        super.onDestroyed(drop, source);
        ItemStack cage = drop.getItem();
        while (isFilled(cage.getComponents())) {
            if (!AmethystCaptureRelease.at(cage, level, drop.position(), null).consumesAction()) {
                return;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack cage, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        AmethystCaptureCageDisplay contents = AmethystCaptureCageDisplay.read(cage.getComponents());
        if (contents == null) {
            return;
        }

        if (flag.hasShiftDown()) {
            tooltip.add(CommonComponents.EMPTY);
        }
        tooltip.add(contents.itemTooltip());
    }
}
