package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureRelease {
    private AmethystCaptureRelease() {
    }

    static InteractionResult at(ItemStack cage, ServerLevel level, Vec3 position, @Nullable Player player) {
        AmethystCaptureOutput output = cage.get(CCBDataComponents.CAGED_OUTPUT);
        ItemContainerContents contents = cage.get(CCBDataComponents.CAGED_ITEM);
        ItemStack remaining = ItemStack.EMPTY;
        Entity entity;
        CompoundTag mobSnapshot = null;
        if (contents != null || output != null) {
            remaining = AmethystCaptureCageInventory.visible(cage.getComponents());
            if (remaining.isEmpty()) {
                return InteractionResult.FAIL;
            }

            ItemStack stack = remaining.split(remaining.getMaxStackSize());
            ItemEntity drop = new ItemEntity(level, position.x, position.y, position.z, stack);
            drop.setDefaultPickUpDelay();
            entity = drop;
        }
        else {
            CustomData data = cage.get(CCBDataComponents.CAGED_MOB);
            if (data == null) {
                return InteractionResult.PASS;
            }

            mobSnapshot = data.copyTag();
            if (!(EntityType.create(mobSnapshot, level).orElse(null) instanceof Mob mob)) {
                return InteractionResult.FAIL;
            }

            UUID id = mob.getUUID();
            for (ServerLevel dimension : level.getServer().getAllLevels()) {
                if (dimension.getEntity(id) != null) {
                    return InteractionResult.FAIL;
                }
            }
            entity = mob;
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

        if (!level.addFreshEntity(entity)) {
            return InteractionResult.FAIL;
        }

        if (output != null) {
            cage.set(CCBDataComponents.CAGED_OUTPUT, output.afterTaking(remaining));
        }
        else if (contents != null) {
            if (remaining.isEmpty()) {
                cage.remove(CCBDataComponents.CAGED_ITEM);
            }
            else {
                cage.set(CCBDataComponents.CAGED_ITEM, ItemContainerContents.fromItems(List.of(remaining)));
            }
        }
        else {
            cage.remove(CCBDataComponents.CAGED_MOB);
            AmethystCaptureScoreboard.restore(entity, mobSnapshot);
        }
        CCBSoundEvents.AMETHYST_CAPTURE_CAGE_RELEASE.playOnServer(level, BlockPos.containing(position));
        return InteractionResult.CONSUME;
    }
}
