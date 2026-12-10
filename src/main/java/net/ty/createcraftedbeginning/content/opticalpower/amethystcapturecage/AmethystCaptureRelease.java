package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureRelease {
    private static final String COMPOUND_KEY_AGE = "Age";
    private static final String COMPOUND_KEY_LIFESPAN = "Lifespan";
    private static final int DEFAULT_ITEM_LIFESPAN = 5 * SharedConstants.TICKS_PER_MINUTE;
    private static final int RELEASE_PICKUP_DELAY = 10;
    private static final int MIN_RELEASE_LIFETIME = RELEASE_PICKUP_DELAY + SharedConstants.TICKS_PER_SECOND;

    private AmethystCaptureRelease() {
    }

    static InteractionResult at(ItemStack cage, ServerLevel level, Vec3 position, @Nullable Player player) {
        boolean cagedItem = cage.has(CCBDataComponents.CAGED_ITEM);
        DataComponentType<CustomData> component = cagedItem ? CCBDataComponents.CAGED_ITEM : CCBDataComponents.CAGED_MOB;
        CustomData data = cage.get(component);
        if (data == null) {
            return InteractionResult.PASS;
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
        entity.moveTo(position.x, position.y, position.z, entity.getYRot(), entity.getXRot());
        if (player != null) {
            AABB bounds = entity.getBoundingBox();
            if (bounds.maxY > level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(bounds) || !level.noCollision(entity, bounds)) {
                player.displayClientMessage(Component.translatable("item.createcraftedbeginning.amethyst_capture_cage.no_space"), true);
                return InteractionResult.FAIL;
            }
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
        CCBSoundEvents.AMETHYST_CAPTURE_CAGE_RELEASE.playOnServer(level, BlockPos.containing(position));
        return InteractionResult.CONSUME;
    }
}
