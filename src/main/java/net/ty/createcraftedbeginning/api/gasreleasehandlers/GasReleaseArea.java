package net.ty.createcraftedbeginning.api.gasreleasehandlers;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;
import java.util.OptionalLong;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasReleaseArea(double sideLength) {
    private static final int MIN_SIDE_LENGTH = 1;
    private static final int REFERENCE_SIDE_LENGTH = 3;
    private static final int MAX_SIDE_LENGTH = 5;

    public GasReleaseArea {
        if (!Double.isFinite(sideLength) || sideLength < MIN_SIDE_LENGTH || sideLength > MAX_SIDE_LENGTH) {
            throw new IllegalArgumentException("Gas release side length must be between " + MIN_SIDE_LENGTH + " and " + MAX_SIDE_LENGTH + " blocks; got " + sideLength + '.');
        }
    }

    /**
     * Sizes the release by source pressure, not by gas amount or pressure difference. For a block outlet,
     * the side length is 1 block at vacuum, 3 at reference pressure and 5 at the hard pressure limit.
     * An unknown source pressure uses the reference size.
     */
    public static GasReleaseArea fromPressure(OptionalLong sourcePressurePa) {
        double pressureAtm = GasPressure.atmospheres(GasPressureLimits.clampToHardLimit(sourcePressurePa.orElse(GasPressure.REFERENCE_PRESSURE_PA)));
        if (pressureAtm <= 1) {
            return new GasReleaseArea(MIN_SIDE_LENGTH + (REFERENCE_SIDE_LENGTH - MIN_SIDE_LENGTH) * pressureAtm);
        }

        return new GasReleaseArea(REFERENCE_SIDE_LENGTH + (MAX_SIDE_LENGTH - REFERENCE_SIDE_LENGTH) * (pressureAtm - 1) / (GasPressureLimits.HARD_PRESSURE_ATM - 1));
    }

    /** Places the volume against the outlet face, or centers it on the source block if no direction is given. */
    public AABB bounds(BlockPos sourcePos, Optional<Direction> direction) {
        Vec3 axis = direction.map(value -> Vec3.atLowerCornerOf(value.getNormal())).orElse(Vec3.ZERO);
        return bounds(sourcePos.getCenter(), new Vec3(0.5, 0.5, 0.5), axis);
    }

    public AABB bounds(Vec3 sourceCenter, Vec3 sourceHalfSize, Vec3 direction) {
        Vec3 center = sourceCenter.add(direction.multiply(sourceHalfSize).scale(1 + sideLength));
        Vec3 halfSize = sourceHalfSize.scale(sideLength);
        return new AABB(center.subtract(halfSize), center.add(halfSize));
    }
}
