package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class AmethystCaptureCageItem extends BlockItem {
    private static final String COMPOUND_KEY_ITEM = "Item";
    private static final String COMPOUND_KEY_AGE = "Age";
    private static final String COMPOUND_KEY_LIFESPAN = "Lifespan";
    private static final MapCodec<ItemStack> DROPPED_STACK = ItemStack.CODEC.fieldOf(COMPOUND_KEY_ITEM);
    private static final int DEFAULT_ITEM_LIFESPAN = 5 * SharedConstants.TICKS_PER_MINUTE;
    private static final int RELEASE_PICKUP_DELAY = 10;
    private static final int MIN_RELEASE_LIFETIME = RELEASE_PICKUP_DELAY + SharedConstants.TICKS_PER_SECOND;

    public AmethystCaptureCageItem(Block block, Properties properties) {
        super(block, properties);
    }

    static boolean isFilled(DataComponentMap components) {
        return components.has(CCBDataComponents.CAGED_MOB) || components.has(CCBDataComponents.CAGED_ITEM);
    }

    @SubscribeEvent
    private static void interact(EntityInteract event) {
        Player player = event.getEntity();
        ItemStack cage = event.getItemStack();
        if (player.isSpectator() || !(cage.getItem() instanceof AmethystCaptureCageItem)) {
            return;
        }

        InteractionResult result = captureTargetedItem(cage, player);
        if (result == InteractionResult.PASS) {
            if (!(event.getTarget() instanceof Mob mob)) {
                return;
            }

            result = captureMob(cage, player, mob);
        }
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

        return store(cage, player, level, mob, CCBDataComponents.CAGED_MOB);
    }

    private static InteractionResult captureTargetedItem(ItemStack cage, Player player) {
        if (player.isSpectator() || player.isSecondaryUseActive() || isFilled(cage.getComponents())) {
            return InteractionResult.PASS;
        }

        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.calculateViewVector(player.getXRot(), player.getYRot()).scale(player.entityInteractionRange()));
        Vec3 visibleEnd = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, Fluid.NONE, player)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, visibleEnd, new AABB(eye, visibleEnd).inflate(1), entity -> !entity.isSpectator() && (entity instanceof ItemEntity || entity.isPickable()), eye.distanceToSqr(visibleEnd));
        if (hit == null || !(hit.getEntity() instanceof ItemEntity drop)) {
            return InteractionResult.PASS;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }

        TriState permission = EventHooks.fireItemPickupPre(drop, player).canPickup();
        UUID owner = drop.getTarget();
        boolean reserved = owner != null && !player.getUUID().equals(owner);
        if (permission.isFalse() || permission == TriState.DEFAULT && (drop.hasPickUpDelay() || reserved)) {
            return InteractionResult.FAIL;
        }

        if (drop.isRemoved() || drop.getItem().isEmpty()) {
            return InteractionResult.FAIL;
        }

        return store(cage, player, serverLevel, drop, CCBDataComponents.CAGED_ITEM);
    }

    private static InteractionResult store(ItemStack cage, Player player, ServerLevel level, Entity target, DataComponentType<CustomData> component) {
        CompoundTag tag = new CompoundTag();
        if (!target.save(tag)) {
            return InteractionResult.FAIL;
        }

        AmethystCaptureScoreboard.save(target, tag);
        ItemStack emptyCages = cage.copyWithCount(cage.getCount() - 1);
        cage.setCount(1);
        cage.set(component, CustomData.of(tag));
        target.discard();
        if (!emptyCages.isEmpty()) {
            player.getInventory().placeItemBackInInventory(emptyCages);
        }

        CCBSoundEvents.AMETHYST_CAPTURE_CAGE_CAPTURE.playOnServer(level, target.blockPosition());
        return InteractionResult.CONSUME;
    }

    private static @Nullable Component describeContents(ItemStack cage, @Nullable Provider registries) {
        CustomData item = cage.get(CCBDataComponents.CAGED_ITEM);
        if (item != null && registries != null) {
            ItemStack stack = item.read(registries.createSerializationContext(NbtOps.INSTANCE), DROPPED_STACK).result().orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                return null;
            }

            MutableComponent name = Component.empty().withStyle(ChatFormatting.GOLD);
            stack.getHoverName().visit((style, text) -> {
                name.append(Component.literal(text).withStyle(style.withColor(ChatFormatting.GOLD)));
                return Optional.empty();
            }, Style.EMPTY);
            name.append(" ×" + stack.getCount());
            return Component.translatable("item.createcraftedbeginning.amethyst_capture_cage.item_occupant", name).withStyle(ChatFormatting.GRAY);
        }

        CustomData mob = cage.get(CCBDataComponents.CAGED_MOB);
        if (mob == null) {
            return null;
        }

        return EntityType.by(mob.copyTag()).map(type -> {
            Component name = type.getDescription().copy().withStyle(ChatFormatting.GOLD);
            return Component.translatable("item.createcraftedbeginning.amethyst_capture_cage.occupant", name).withStyle(ChatFormatting.GRAY);
        }).orElse(null);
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack cage = player.getItemInHand(hand);
        InteractionResult result = captureTargetedItem(cage, player);
        if (result == InteractionResult.PASS) {
            return super.use(level, player, hand);
        }

        return new InteractionResultHolder<>(result, cage);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }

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
        if (context.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }

        Player player = context.getPlayer();
        boolean cagedItem = cage.has(CCBDataComponents.CAGED_ITEM);
        DataComponentType<CustomData> component = cagedItem ? CCBDataComponents.CAGED_ITEM : CCBDataComponents.CAGED_MOB;
        CustomData data = cage.get(component);
        if (data == null) {
            if (player == null) {
                return InteractionResult.PASS;
            }

            return captureTargetedItem(cage, player);
        }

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

        CompoundTag snapshot = data.copyTag();
        if (cagedItem) {
            int lifespan = snapshot.contains(COMPOUND_KEY_LIFESPAN, Tag.TAG_INT) ? snapshot.getInt(COMPOUND_KEY_LIFESPAN) : DEFAULT_ITEM_LIFESPAN;
            if (lifespan < MIN_RELEASE_LIFETIME) {
                lifespan = MIN_RELEASE_LIFETIME;
                snapshot.putInt(COMPOUND_KEY_LIFESPAN, lifespan);
            }
            int latestAge = lifespan - MIN_RELEASE_LIFETIME;
            if (snapshot.getShort(COMPOUND_KEY_AGE) > latestAge) {
                snapshot.putShort(COMPOUND_KEY_AGE, (short) latestAge);
            }
        }

        Entity entity = EntityType.create(snapshot, level).orElse(null);
        if (cagedItem) {
            if (!(entity instanceof ItemEntity drop) || drop.getItem().isEmpty()) {
                return InteractionResult.FAIL;
            }

            drop.setPickUpDelay(RELEASE_PICKUP_DELAY);
        }
        else if (!(entity instanceof Mob)) {
            return InteractionResult.FAIL;
        }

        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
        entity.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, entity.getYRot(), entity.getXRot());
        AABB bounds = entity.getBoundingBox();
        if (bounds.maxY > level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(bounds) || !level.noCollision(entity, bounds)) {
            player.displayClientMessage(Component.translatable("item.createcraftedbeginning.amethyst_capture_cage.no_space"), true);
            return InteractionResult.FAIL;
        }

        UUID id = entity.getUUID();
        for (ServerLevel dimension : level.getServer().getAllLevels()) {
            if (dimension.getEntity(id) != null) {
                return InteractionResult.FAIL;
            }
        }

        if (!level.addFreshEntity(entity)) {
            return InteractionResult.FAIL;
        }

        cage.remove(component);
        AmethystCaptureScoreboard.restore(entity, snapshot);
        CCBSoundEvents.AMETHYST_CAPTURE_CAGE_RELEASE.playOnServer(level, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack cage, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Component contents = describeContents(cage, context.registries());
        if (contents == null) {
            return;
        }

        if (flag.hasShiftDown()) {
            tooltip.add(CommonComponents.EMPTY);
        }
        tooltip.add(contents);
    }
}
