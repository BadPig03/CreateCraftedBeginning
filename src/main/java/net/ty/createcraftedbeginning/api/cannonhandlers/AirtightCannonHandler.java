package net.ty.createcraftedbeginning.api.cannonhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface AirtightCannonHandler {
    /**
     * Handles the burst at the given position. For a direct entity hit, the projectile handles impact damage
     * separately using {@link #getDirectHitDamage()} and {@link #createDirectHitDamageSource(Entity, LivingEntity)}.
     */
    void explode(Level level, Vec3 pos, AirtightCannonShotContext context);

    /** Scales the configured gas cost per shot times the projectile count. Must be finite and non-negative. */
    double getGasConsumptionMultiplier();

    void appendHoverText(ItemStack cannon, TooltipContext context, List<Component> tooltip, TooltipFlag flag);

    default float getDirectHitDamage() {
        return 1;
    }

    default DamageSource createDirectHitDamageSource(Entity projectile, @Nullable LivingEntity owner) {
        return projectile.damageSources().windCharge(projectile, owner);
    }

    /**
     * Applies effects to targets selected by the burst implementation. Override this hook only if
     * your {@link #explode} implementation or its superclass calls it; the projectile does not call it separately.
     */
    default void applyAdditionalEffects(Level level, List<LivingEntity> entities, DamageSource explosionDamageSource, AirtightCannonShotContext context) {
    }
}
