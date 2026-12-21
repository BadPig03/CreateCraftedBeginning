package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalFootprint.Spot;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalInputs.Input;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.IlluminatedSurface.Measure;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.VisibleBeamFaces.Surface;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CrystalInputs extends LaserReceiverInputs<Input, CrystalLight> {
    CrystalInputs() {
        super(CrystalLight.DARK);
    }

    @Override
    protected @Nullable Input measure(StraightLaserBeam beam, StraightLaserHit hit, BlockPos target, @Nullable Input previous) {
        List<Spot> spots = hit.crystal();
        if (spots.isEmpty()) {
            return null;
        }

        if (previous == null) {
            return new Input(beam.fluxLm(), spots);
        }

        List<Spot> combined = new ArrayList<>(previous.spots().size() + spots.size());
        combined.addAll(previous.spots());
        combined.addAll(spots);
        return new Input(beam.fluxLm(), combined);
    }

    @Override
    protected CrystalLight sum(Collection<Input> sources) {
        Map<Surface, IlluminatedSurface> surfaces = new HashMap<>();
        double receivedFluxLm = 0;
        for (Input input : sources) {
            double fluxLm = input.fluxLm();
            double fraction = 0;
            for (Spot spot : input.spots()) {
                fraction += spot.fraction();
                surfaces.computeIfAbsent(spot.surface(), ignored -> new IlluminatedSurface(CrystalFootprint.SHAPE.max(Axis.Y))).add(spot.patch(), fluxLm);
            }
            receivedFluxLm += fluxLm * Math.min(1, fraction);
        }

        double qualifiedArea = 0;
        double qualifiedFluxLm = 0;
        for (IlluminatedSurface surface : surfaces.values()) {
            Measure measure = surface.measure();
            qualifiedArea += measure.area();
            qualifiedFluxLm += measure.flux();
        }

        if (qualifiedArea + IlluminatedSurface.AREA_TOLERANCE < IlluminatedSurface.MIN_AREA) {
            return new CrystalLight(receivedFluxLm, 0);
        }

        return new CrystalLight(receivedFluxLm, Math.min(receivedFluxLm, qualifiedFluxLm));
    }

    record Input(double fluxLm, List<Spot> spots) {
    }
}
