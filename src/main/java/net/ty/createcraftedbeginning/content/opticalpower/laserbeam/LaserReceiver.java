package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalFootprint.Spot;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalProjection.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reception;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.VisibleBeamFaces.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserReceiver {
    private final BlockPos owner;
    private final Stop reason;
    private final @Nullable PhotothermalChamberPort port;
    private final @Nullable PortFace mounted;
    private final Vec3 direction;
    private final List<Patch> patches = new ArrayList<>();
    private final List<Spot> spots = new ArrayList<>();
    private final List<PortFootprint.Patch> openings = new ArrayList<>();
    private double near = Double.POSITIVE_INFINITY;
    private double far;
    private double fraction;
    private double area;

    LaserReceiver(BlockPos owner, Stop reason, Vec3 direction, @Nullable PhotothermalChamberPort port, @Nullable PortFace mounted) {
        this.owner = owner;
        this.reason = reason;
        this.direction = direction;
        this.port = port;
        this.mounted = mounted;
    }

    void receive(Face face, Patch patch, Vec3 local, @Nullable Surface surface) {
        double share = include(patch);
        if (port != null) {
            openings.add(face.footprint(patch.vertices(), local, port.getDirection()));
            area += face.projectedArea(patch.vertices());
        }
        else if (surface != null) {
            spots.add(new Spot(surface, face.footprint(patch.vertices(), local, surface.side()), share));
        }
    }

    @Nullable Reception finish(int section, Vec3 start, Vec3 heading) {
        if (patches.isEmpty()) {
            return null;
        }

        double share = Math.min(1, fraction);
        PortFootprint light = null;
        if (port != null) {
            if (area <= 0) {
                return null;
            }

            light = new PortFootprint(share >= 1 - 64 * Math.ulp(1.0) ? 1 : share, area, near, far, openings);
        }

        Vec3 center = start.add(heading.scale(near));
        double cageFraction = port == null && spots.isEmpty() ? share : -1;
        StraightLaserHit hit = new StraightLaserHit(near, center, reason, owner, port, null, null, spots, light, null, mounted, cageFraction);
        return new Reception(section, hit, patches, direction);
    }

    private double include(Patch patch) {
        patches.add(patch);
        for (Vec3 vertex : patch.vertices()) {
            near = Math.min(near, vertex.z);
            far = Math.max(far, vertex.z);
        }

        double share = VisibleBeamFaces.signedArea(patch.vertices());
        fraction += share;
        return share;
    }
}
