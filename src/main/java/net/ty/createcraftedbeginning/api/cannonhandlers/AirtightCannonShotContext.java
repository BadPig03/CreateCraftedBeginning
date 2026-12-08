package net.ty.createcraftedbeginning.api.cannonhandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record AirtightCannonShotContext(Entity projectile, @Nullable Entity owner, Holder<Gas> gasHolder, long sourcePressurePa, float effectMultiplier, float knockbackMultiplier, boolean flame) {
    public AirtightCannonShotContext {
        if (sourcePressurePa < GasPressure.VACUUM_PA) {
            throw new IllegalArgumentException("Airtight cannon source pressure must be non-negative; got " + sourcePressurePa + " Pa.");
        }
    }

    /** Uses {@link GasPressure#REFERENCE_PRESSURE_PA} when the external source does not supply a pressure. */
    public static AirtightCannonShotContext external(Entity source, Holder<Gas> gasHolder, float effectMultiplier) {
        return external(source, gasHolder, GasPressure.REFERENCE_PRESSURE_PA, effectMultiplier);
    }

    /** Uses the external source as both projectile and owner, with the supplied pressure in pascals. */
    public static AirtightCannonShotContext external(Entity source, Holder<Gas> gasHolder, long sourcePressurePa, float effectMultiplier) {
        return new AirtightCannonShotContext(source, source, gasHolder, sourcePressurePa, effectMultiplier, 1, false);
    }

    /**
     * Matches allies and pets belonging to the owner or an ally, but excludes the owner.
     * With no owner, no target is friendly.
     */
    public static boolean isFriendlyTarget(@Nullable Entity owner, Entity target) {
        if (owner == null || target == owner) {
            return false;
        }

        if (owner.isAlliedTo(target) || target.isAlliedTo(owner)) {
            return true;
        }

        if (!(target instanceof TamableAnimal animal)) {
            return false;
        }

        LivingEntity petOwner = animal.getOwner();
        return petOwner != null && (petOwner == owner || owner.isAlliedTo(petOwner) || petOwner.isAlliedTo(owner));
    }

    /**
     * Includes the owner as well as {@linkplain #isFriendlyTarget(Entity, Entity) friendly targets}.
     * With no owner, no target is protected.
     */
    public static boolean isProtectedTarget(@Nullable Entity owner, Entity target) {
        return owner != null && (target == owner || isFriendlyTarget(owner, target));
    }

    public boolean isFriendlyTarget(Entity target) {
        return isFriendlyTarget(owner, target);
    }
}
