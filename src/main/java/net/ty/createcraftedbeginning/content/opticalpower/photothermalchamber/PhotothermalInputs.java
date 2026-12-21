package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.LaserReceiverInputs;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalInputs.Light;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collection;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PhotothermalInputs extends LaserReceiverInputs<Light, Light> {
    public PhotothermalInputs() {
        super(Light.DARK);
    }

    @Override
    protected @Nullable Light measure(StraightLaserBeam beam, StraightLaserHit end, BlockPos owner, @Nullable Light previous) {
        PhotothermalChamberPort port = end.port();
        if (port == null) {
            return null;
        }

        PortFootprint patch = end.portLight();
        if (patch == null) {
            Leg leg = beam.hit().lastLeg();
            if (leg instanceof Reflection reflection) {
                patch = reflection.light();
            }
            else if (leg instanceof Transmission transmission && transmission.light() != null) {
                patch = transmission.light();
            }
            else {
                BeamWidthProfile profile = leg instanceof Transmission transmission ? transmission.profile() : BeamWidthProfile.ONE_PIXEL;
                patch = PortFootprint.axial(owner, port, end, profile);
            }
        }
        if (patch == null || patch.area() == 0) {
            return null;
        }

        int mask = port.getMask();
        double fluxLm = beam.fluxLm() * patch.fraction();
        if (previous != null) {
            mask |= previous.portMask();
            fluxLm += previous.fluxLm();
        }
        return new Light(mask, fluxLm);
    }

    @Override
    protected Light sum(Collection<Light> sources) {
        int mask = 0;
        double total = 0;
        double roundingError = 0;
        for (Light input : sources) {
            mask |= input.portMask();
            double adjusted = input.fluxLm() - roundingError;
            double next = total + adjusted;
            roundingError = next - total - adjusted;
            total = next;
        }

        return new Light(mask, total);
    }

    public record Light(int portMask, double fluxLm) {
        public static final Light DARK = new Light(0, 0);

        public int targetProgress() {
            return PhotothermalHeatState.targetProgressFor(fluxLm);
        }
    }
}
