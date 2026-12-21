package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.component.CustomData;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.LaserDamage;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureBurn {
    private static final String COMPOUND_KEY_FIRE = "Fire";
    static final String COMPOUND_KEY_HURT_TIME = "HurtTime";

    private static final int FLAME_PARTICLE_INTERVAL = 10;
    private static final float BURN_DAMAGE = 1;
    private static final int FIRE_IMMUNE_DECAY_PER_TICK = 4;

    private final Mob mob;
    private final CompoundTag captureData;
    private CustomData snapshot;
    private long lastUpdate;

    private AmethystCaptureBurn(Mob mob, CompoundTag captureData, CustomData snapshot, long time) {
        this.mob = mob;
        this.captureData = captureData;
        this.snapshot = snapshot;
        lastUpdate = time;
    }

    static @Nullable AmethystCaptureBurn load(ServerLevel level, BlockPos pos, CustomData data) {
        CompoundTag saved = data.copyTag();
        if (!(EntityType.create(saved, level).orElse(null) instanceof Mob mob)) {
            return null;
        }

        mob.moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, mob.getYRot(), mob.getXRot());
        CompoundTag captureData = new CompoundTag();
        captureData.putString(Entity.ID_TAG, saved.getString(Entity.ID_TAG));
        AmethystCaptureScoreboard.copySnapshot(saved, captureData);
        return new AmethystCaptureBurn(mob, captureData, data, level.getGameTime());
    }

    boolean matches(CustomData data) {
        return snapshot == data;
    }

    void hit(ServerLevel level, AmethystCaptureCageBlockEntity cage) {
        int priorHurt = mob.hurtTime;
        int fire = mob.getRemainingFireTicks();
        advanceCooldown(level);
        boolean hurt = LaserDamage.hit(level, mob);
        update(level, cage, hurt, fire, priorHurt);
    }

    void tick(ServerLevel level, AmethystCaptureCageBlockEntity cage) {
        int fire = mob.getRemainingFireTicks();
        int priorHurt = mob.hurtTime;
        if (fire <= 0 && priorHurt <= 0) {
            return;
        }

        advanceCooldown(level);
        boolean hurt = fire > 0 && !mob.fireImmune() && fire % SharedConstants.TICKS_PER_SECOND == 0 && mob.hurt(level.damageSources().onFire(), BURN_DAMAGE);
        if (fire > 0) {
            mob.setRemainingFireTicks(Math.max(0, fire - (mob.fireImmune() ? FIRE_IMMUNE_DECAY_PER_TICK : 1)));
        }
        update(level, cage, hurt, fire, priorHurt);
    }

    private void advanceCooldown(ServerLevel level) {
        long now = level.getGameTime();
        long elapsed = now - lastUpdate;
        mob.invulnerableTime = (int) Math.max(0, mob.invulnerableTime - elapsed);
        mob.hurtTime = (int) Math.max(0, mob.hurtTime - elapsed);
        lastUpdate = now;
    }

    private void update(ServerLevel level, AmethystCaptureCageBlockEntity cage, boolean hurt, int previousFire, int previousHurt) {
        if (cage.isRemoved() || cage.components().get(CCBDataComponents.CAGED_MOB) != snapshot) {
            return;
        }

        if (!mob.isAlive()) {
            cage.clearDeadMob(level, mob.getUUID());
            return;
        }

        int fire = mob.getRemainingFireTicks();
        BlockPos pos = cage.getBlockPos();
        if (fire > 0 || mob.hurtTime > 0) {
            level.scheduleTick(pos, cage.getBlockState().getBlock(), 1);
        }
        if (fire > 0 && (previousFire <= 0 || level.getGameTime() % FLAME_PARTICLE_INTERVAL == 0 && previousFire > fire)) {
            level.sendParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.12, 0.15, 0.12, 0.005);
        }

        if (hurt) {
            snapshot = CustomData.of(mob.saveWithoutId(captureData.copy()));
        }
        else if (fire != previousFire || mob.hurtTime != previousHurt) {
            snapshot = snapshot.update(tag -> {
                tag.putShort(COMPOUND_KEY_FIRE, (short) fire);
                tag.putShort(COMPOUND_KEY_HURT_TIME, (short) mob.hurtTime);
            });
        }
        else {
            return;
        }

        cage.updateContents(level, CCBDataComponents.CAGED_MOB, snapshot, hurt || previousFire > 0 != fire > 0 || previousHurt > 0 != mob.hurtTime > 0);
    }
}
