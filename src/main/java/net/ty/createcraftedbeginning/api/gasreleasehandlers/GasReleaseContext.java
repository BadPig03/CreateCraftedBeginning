package net.ty.createcraftedbeginning.api.gasreleasehandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.EntityArea;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Predicate;

/**
 * Describes one release. {@link #gas()} returns a copy of the released stack.
 * Atmospheric pressure is sampled at the effect position: the block just beyond the outlet face for
 * a directional release, or the source block itself for a radial release.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasReleaseContext(Level level, GasStack gas, BlockPos sourcePos, BlockPos effectPos, Optional<Direction> direction, GasReleaseCause cause, GasReleaseMode mode, OptionalLong sourcePressurePa, long atmosphericPressurePa) {
    public GasReleaseContext {
        gas = gas.copy();
        sourcePos = sourcePos.immutable();
        effectPos = effectPos.immutable();

        if (atmosphericPressurePa < GasPressure.VACUUM_PA) {
            throw new IllegalArgumentException("Atmospheric pressure must be non-negative; got " + atmosphericPressurePa + " Pa.");
        }

        long pressurePa = sourcePressurePa.orElse(GasPressure.VACUUM_PA);
        if (pressurePa < GasPressure.VACUUM_PA) {
            throw new IllegalArgumentException("Gas release source pressure must be non-negative; got " + pressurePa + " Pa.");
        }
    }

    @Override
    public GasStack gas() {
        return gas.copy();
    }

    public long gasAmount() {
        return gas.getAmount();
    }

    /** Returns source pressure minus atmospheric pressure, floored at zero; empty if the source pressure is unknown. */
    public OptionalLong pressureDeltaPa() {
        if (sourcePressurePa.isEmpty()) {
            return OptionalLong.empty();
        }

        return OptionalLong.of(Math.max(GasPressure.VACUUM_PA, sourcePressurePa.getAsLong() - atmosphericPressurePa));
    }

    public GasReleaseArea releaseArea() {
        return GasReleaseArea.fromPressure(sourcePressurePa);
    }

    /**
     * Returns the release bounds in the source coordinate frame.
     * Entity queries should use {@link #findEntities(Class)} to preserve these bounds when a physical structure rotates.
     */
    public AABB effectBounds() {
        return releaseArea().bounds(sourcePos, direction);
    }

    /**
     * Finds entities intersecting the release volume, including its current physical orientation.
     */
    public <T extends Entity> List<T> findEntities(Class<T> entityClass) {
        return findEntities(entityClass, entity -> true);
    }

    /** Filters the oriented-volume query described by {@link #findEntities(Class)}. */
    public <T extends Entity> List<T> findEntities(Class<T> entityClass, Predicate<? super T> predicate) {
        AABB bounds = effectBounds();
        EntityArea area = SubLevelBridge.createEntityArea(level, sourcePos, bounds);
        return level.getEntitiesOfClass(entityClass, bounds, entity -> area.intersects(entity) && predicate.test(entity));
    }
}
