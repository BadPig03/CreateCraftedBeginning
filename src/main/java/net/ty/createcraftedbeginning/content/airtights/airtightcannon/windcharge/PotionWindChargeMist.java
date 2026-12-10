package net.ty.createcraftedbeginning.content.airtights.airtightcannon.windcharge;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonShotContext;
import net.ty.createcraftedbeginning.content.airtights.potiongas.PotionGas;
import net.ty.createcraftedbeginning.foundation.NbtValues;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Comparator;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PotionWindChargeMist {
    private static final String COMPOUND_KEY_INSTANT_COOLDOWNS = "createcraftedbeginning:potion_wind_charge_cooldowns";
    private static final double RADIUS = 2;
    private static final double INSTANT_INTENSITY = 0.5;

    private PotionWindChargeMist() {
    }

    static void release(ServerLevel level, AirtightCannonWindChargeProjectileEntity projectile, Vec3 center, @Nullable Entity directTarget, MobEffectInstance payload) {
        Entity owner = projectile.getOwner();
        Holder<MobEffect> effectHolder = payload.getEffect();
        MobEffect effect = effectHolder.value();
        int color = 0xFF000000 | effect.getColor();
        level.sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, color), center.x, center.y, center.z, 40, 0.55, 0.45, 0.55, 0.1);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.6F, 1.3F);

        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(RADIUS), target -> target.isAlive() && !target.isSpectator() && target.isAffectedByPotions() && target.getBoundingBox().distanceToSqr(center) <= RADIUS * RADIUS && !(isHarmful(effect, target) && AirtightCannonShotContext.isProtectedTarget(owner, target)));
        targets.sort(Comparator.comparingInt((LivingEntity target) -> target == directTarget ? 0 : 1).thenComparingDouble(target -> target.getBoundingBox().distanceToSqr(center)).thenComparingInt(Entity::getId));
        int applied = 0;
        for (LivingEntity target : targets) {
            if (effect.isInstantenous()) {
                if (!CommonHooks.canMobEffectBeApplied(target, payload, owner) || !claimInstantEffect(target, effectHolder.getRegisteredName(), level.getGameTime())) {
                    continue;
                }

                effect.applyInstantenousEffect(projectile, owner, target, payload.getAmplifier(), INSTANT_INTENSITY);
            }
            else if (!target.addEffect(new MobEffectInstance(effectHolder, PotionGas.EFFECT_DURATION, payload.getAmplifier()), owner)) {
                continue;
            }

            applied++;
            if (applied < PotionGas.MAX_TARGETS) {
                continue;
            }

            break;
        }
    }

    private static boolean isHarmful(MobEffect effect, LivingEntity target) {
        if (target.isInvertedHealAndHarm()) {
            if (effect == MobEffects.HEAL.value()) {
                return true;
            }

            if (effect == MobEffects.HARM.value()) {
                return false;
            }
        }

        return effect.getCategory() == MobEffectCategory.HARMFUL;
    }

    private static boolean claimInstantEffect(LivingEntity target, String effectId, long gameTime) {
        CompoundTag data = target.getPersistentData();
        CompoundTag cooldowns = NbtValues.getCompoundOrEmpty(data, COMPOUND_KEY_INSTANT_COOLDOWNS);
        if (gameTime < NbtValues.getLongOrDefault(cooldowns, effectId, Long.MIN_VALUE)) {
            return false;
        }

        cooldowns.getAllKeys().removeIf(key -> cooldowns.getLong(key) <= gameTime);
        cooldowns.putLong(effectId, gameTime + PotionGas.INSTANT_COOLDOWN_TICKS);
        data.put(COMPOUND_KEY_INSTANT_COOLDOWNS, cooldowns);
        return true;
    }
}
