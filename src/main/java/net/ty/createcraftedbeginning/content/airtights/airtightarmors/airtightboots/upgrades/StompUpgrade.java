package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightboots.upgrades;

import com.simibubi.create.AllBlocks;
import net.createmod.catnip.data.Couple;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.util.AbortableIterationConsumer.Continuation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgrade;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeIcon;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum StompUpgrade implements AirtightUpgrade {
    INSTANCE;

    private static final ResourceLocation ID = CCBAPI.asResource("stomp");
    private static final Couple<Integer> OFFSET = Couple.create(36, 79);

    private static final float BASE_DAMAGE = 4;
    private static final float FIRST_BREAKPOINT = 3;
    private static final float SECOND_BREAKPOINT = 8;
    private static final float FIRST_SEGMENT_DAMAGE_PER_BLOCK = 4;
    private static final float SECOND_SEGMENT_DAMAGE_PER_BLOCK = 2;
    private static final double HEAVY_KNOCKBACK_MULTIPLIER = 2;
    private static final float HEAVY_THRESHOLD = 5;
    private static final double KNOCKBACK_POWER = 0.7;
    private static final int SMASH_PARTICLES = 750;

    private static float calculateDamage(float distance) {
        float first = Math.min(distance, FIRST_BREAKPOINT);
        float second = Math.max(0, Math.min(distance, SECOND_BREAKPOINT) - FIRST_BREAKPOINT);
        float remaining = Math.max(0, distance - SECOND_BREAKPOINT);
        return BASE_DAMAGE + first * FIRST_SEGMENT_DAMAGE_PER_BLOCK + second * SECOND_SEGMENT_DAMAGE_PER_BLOCK + remaining;
    }

    private static boolean canHit(ServerPlayer player, LivingEntity target) {
        return target != player && target.isAlive() && target.isAttackable() && !target.isSpectator() && !(target instanceof ArmorStand) && !player.isAlliedTo(target) && (!(target instanceof Player other) || !other.isCreative() && player.canHarmPlayer(other)) && !(target instanceof TamableAnimal animal && animal.isOwnedBy(player));
    }

    private static void smash(ServerPlayer player, LivingEntity target, float distance) {
        ServerLevel level = player.serverLevel();
        boolean heavy = distance > HEAVY_THRESHOLD;
        SoundEvent sound = heavy ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND;
        Vec3 center = target.position();
        level.playSound(null, center.x, center.y, center.z, sound, player.getSoundSource(), 1.0f, 1.0f);
        level.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, target.getOnPos(), SMASH_PARTICLES);
        double radius = MaceItem.SMASH_ATTACK_KNOCKBACK_RADIUS;
        double strength = heavy ? KNOCKBACK_POWER * HEAVY_KNOCKBACK_MULTIPLIER : KNOCKBACK_POWER;
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(radius))) {
            if (nearby == target || !canHit(player, nearby)) {
                continue;
            }

            Vec3 offset = nearby.position().subtract(center);
            double power = (radius - offset.length()) * strength * (1 - nearby.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (power <= 0) {
                continue;
            }

            Vec3 impulse = offset.normalize().scale(power);
            nearby.push(impulse.x, KNOCKBACK_POWER, impulse.z);
            if (!(nearby instanceof ServerPlayer)) {
                continue;
            }

            nearby.hurtMarked = true;
        }
    }

    @Override
    public List<Component> getComponents(Player player) {
        return List.of();
    }

    public boolean canApply(Player player) {
        return isActive(player, player.getItemBySlot(EquipmentSlot.FEET));
    }

    @Override
    public boolean meetsConditions(Player player, ItemStack item) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying;
    }

    @Override
    public boolean isRightIndicator() {
        return false;
    }

    @Override
    public AirtightUpgradeIcon getIcon() {
        return AirtightUpgradeIcon.STOMP;
    }

    @Override
    public Component getDescription() {
        return CCBLang.translateDirect("gui.airtight_boots.stomp_upgrade.description");
    }

    @Override
    public Component getTitle() {
        return CCBLang.translateDirect("gui.airtight_boots.stomp_upgrade");
    }

    @Override
    public Couple<Integer> getOffset() {
        return OFFSET.copy();
    }

    @Override
    public Item getDefaultUpgradeItem() {
        return AllBlocks.MECHANICAL_PRESS.asItem();
    }

    @Override
    public ResourceLocation getID() {
        return ID;
    }

    @Override
    public void applyEffect(Player player) {
    }

    @Override
    public boolean isActive(Player player, ItemStack item) {
        return item.is(CCBItems.AIRTIGHT_BOOTS) && AirtightUpgrade.super.isActive(player, item);
    }

    public boolean tryStomp(ServerPlayer player, double dx, double dy, double dz) {
        if (dy >= 0 || player.fallDistance - dy <= MaceItem.SMASH_ATTACK_FALL_THRESHOLD || !canApply(player)) {
            return false;
        }

        LivingEntity target = new TargetSearch(player, dx, dy, dz).findTarget();
        if (target == null) {
            return false;
        }

        float distance = (float) (player.fallDistance + player.getY() - dy - target.getBoundingBox().maxY);
        if (distance <= MaceItem.SMASH_ATTACK_FALL_THRESHOLD || !target.hurt(player.damageSources().playerAttack(player), calculateDamage(distance))) {
            return false;
        }

        smash(player, target, distance);
        player.resetFallDistance();
        return true;
    }

    private static final class TargetSearch implements AbortableIterationConsumer<LivingEntity> {
        private static final EntityTypeTest<Entity, LivingEntity> LIVING_ENTITIES = EntityTypeTest.forClass(LivingEntity.class);

        private final ServerPlayer player;
        private final AABB feet;
        private final double dx;
        private final double drop;
        private final double dz;
        private final double startY;

        private @Nullable LivingEntity first;
        private double highest = Double.NEGATIVE_INFINITY;

        private TargetSearch(ServerPlayer player, double dx, double dy, double dz) {
            this.player = player;
            feet = player.getBoundingBox();
            this.dx = dx;
            drop = -dy;
            this.dz = dz;
            startY = feet.minY + drop;
        }

        @Override
        public Continuation accept(LivingEntity candidate) {
            if (candidate == player) {
                return Continuation.CONTINUE;
            }

            AABB box = candidate.getBoundingBox();
            double top = box.maxY;
            if (top > startY || top < feet.minY || top <= highest) {
                return Continuation.CONTINUE;
            }

            if (dx != 0 || dz != 0) {
                double fraction = (top - feet.minY) / drop;
                double offsetX = dx * fraction;
                double offsetZ = dz * fraction;
                if (feet.maxX - offsetX <= box.minX || feet.minX - offsetX >= box.maxX || feet.maxZ - offsetZ <= box.minZ || feet.minZ - offsetZ >= box.maxZ) {
                    return Continuation.CONTINUE;
                }
            }

            if (!canHit(player, candidate)) {
                return Continuation.CONTINUE;
            }

            first = candidate;
            highest = top;
            return Continuation.CONTINUE;
        }

        private @Nullable LivingEntity findTarget() {
            double minX = feet.minX - Math.max(dx, 0);
            double minZ = feet.minZ - Math.max(dz, 0);
            double maxX = feet.maxX - Math.min(dx, 0);
            double maxZ = feet.maxZ - Math.min(dz, 0);
            AABB sweep = new AABB(minX, Math.nextDown(feet.minY), minZ, maxX, startY, maxZ);
            player.serverLevel().getEntities().get(LIVING_ENTITIES, sweep, this);
            return first;
        }
    }
}
