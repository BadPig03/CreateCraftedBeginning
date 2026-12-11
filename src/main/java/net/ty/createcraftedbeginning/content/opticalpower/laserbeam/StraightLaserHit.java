package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalFootprint.Spot;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection, @Nullable Transmission transmission, List<Spot> crystal, @Nullable PortFootprint portLight, @Nullable BeamContact impact, @Nullable PortFace mountedPort, double cageFraction) {
    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection, @Nullable Transmission transmission, List<Spot> crystal, @Nullable PortFootprint portLight, @Nullable BeamContact impact, @Nullable PortFace mountedPort) {
        this(distance, center, reason, obstacle, port, reflection, transmission, crystal, portLight, impact, mountedPort, -1);
    }

    StraightLaserHit atCage(double fraction) {
        return new StraightLaserHit(distance, center, reason, obstacle, port, reflection, transmission, crystal, portLight, impact, mountedPort, fraction);
    }

    public StraightLaserHit {
        crystal = List.copyOf(crystal);
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection, @Nullable Transmission transmission, List<Spot> crystal, @Nullable PortFootprint portLight, @Nullable BeamContact impact) {
        this(distance, center, reason, obstacle, port, reflection, transmission, crystal, portLight, impact, null);
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection, @Nullable Transmission transmission, List<Spot> crystal, @Nullable PortFootprint portLight) {
        this(distance, center, reason, obstacle, port, reflection, transmission, crystal, portLight, null);
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection, @Nullable Transmission transmission, List<Spot> crystal) {
        this(distance, center, reason, obstacle, port, reflection, transmission, crystal, null);
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection, @Nullable Transmission transmission) {
        this(distance, center, reason, obstacle, port, reflection, transmission, List.of());
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle) {
        this(distance, center, reason, obstacle, null);
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port) {
        this(distance, center, reason, obstacle, port, null);
    }

    public StraightLaserHit(double distance, Vec3 center, Stop reason, @Nullable BlockPos obstacle, @Nullable PhotothermalChamberPort port, @Nullable Reflection reflection) {
        this(distance, center, reason, obstacle, port, reflection, null);
    }

    public StraightLaserHit terminal() {
        Leg leg = lastLeg();
        if (leg == null) {
            return this;
        }

        return leg.end();
    }

    public @Nullable Leg lastLeg() {
        Leg last = null;
        for (Leg leg = outgoing(); leg != null; leg = leg.end().outgoing()) {
            last = leg;
        }
        return last;
    }

    public @Nullable Leg outgoing() {
        if (transmission != null) {
            return transmission;
        }

        return reflection;
    }

    StraightLaserHit surface(@Nullable BeamContact contact) {
        if (contact == null || port != null || !crystal.isEmpty() || reason == Stop.UNLOADED || reason == Stop.RANGE) {
            return this;
        }

        return new StraightLaserHit(distance, center, reason, obstacle, null, reflection, transmission, crystal, portLight, contact);
    }

    public record PortFace(Vec3 center, Vec3 normal, double projectedHalfExtent) {
    }

    public sealed interface Leg permits Reflection, Transmission {
        StraightLaserHit end();
    }

    public record Reflection(Vec3 transverse, StraightLaserHit end, @Nullable Fold fold, @Nullable PortFootprint light) implements Leg {
        public Reflection(Vec3 transverse, StraightLaserHit end, @Nullable Fold fold) {
            this(transverse, end, fold, fold == null ? null : fold.light());
        }

        public Reflection(Vec3 transverse, StraightLaserHit end) {
            this(transverse, end, null);
        }

        Vec3 redirectDirection() {
            return Objects.requireNonNull(fold, "An incoming reflection at a redirected transmission must have a fold.").direction();
        }
    }

    public record Fold(Vec3 normal, Vec3 direction, BeamWidthProfile profile, double range, @Nullable PortFootprint light) {
        public double crossingReach(Vec3 transverse, double slope) {
            double depth = (Math.abs(normal.dot(transverse)) + Math.abs(normal.dot(direction.cross(transverse)))) / (2 * Math.abs(normal.dot(direction)));
            return BeamWidthProfile.crossingReach(profile.signedWidth(), slope, depth);
        }
    }

    public record Transmission(BeamWidthProfile profile, StraightLaserHit end, @Nullable PortFootprint light, @Nullable Direction exitSide, @Nullable Vec3 mountedNormal) implements Leg {
        public Transmission(BeamWidthProfile profile, StraightLaserHit end, @Nullable PortFootprint light, @Nullable Direction exitSide) {
            this(profile, end, light, exitSide, null);
        }

        public Transmission(BeamWidthProfile profile, StraightLaserHit end) {
            this(profile, end, null, null);
        }

        public @Nullable Vec3 exitNormal() {
            if (exitSide == null) {
                return mountedNormal;
            }

            return Vec3.atLowerCornerOf(exitSide.getNormal());
        }

        public Transmission last() {
            Transmission leg = this;
            for (Transmission next = leg.end.transmission; next != null; next = leg.end.transmission) {
                leg = next;
            }

            return leg;
        }
    }

    public enum Stop {
        BLOCK,
        RANGE,
        UNLOADED,
        MOVING_BLOCK,
        ENTITY
    }
}
