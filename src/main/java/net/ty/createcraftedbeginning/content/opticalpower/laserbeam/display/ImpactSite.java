package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record ImpactSite(Vec3 point, Vec3 normal, Vec3 incoming, Surface surface, Section section) {
    static @Nullable ImpactSite of(StraightLaserBeam beam) {
        StraightLaserHit hit = beam.hit();
        Vec3 start = beam.start();
        Vec3 across = beam.transverse();
        BeamWidthProfile profile = BeamWidthProfile.ONE_PIXEL;
        for (Leg leg = hit.outgoing(); leg != null; leg = hit.outgoing()) {
            if (leg instanceof Reflection mirror) {
                across = mirror.transverse();
                Fold fold = mirror.fold();
                profile = fold == null ? BeamWidthProfile.ONE_PIXEL : fold.profile();
            }
            else if (leg instanceof Transmission lens) {
                profile = lens.profile();
            }

            start = hit.center();
            hit = leg.end();
        }

        BeamContact impact = hit.impact();
        if (impact == null) {
            return null;
        }

        Vec3 center = hit.center();
        Vec3 offset = impact.offset();
        double length = start.distanceTo(center);
        double slope = profile.slope();
        double signedWidth = profile.signedWidth() + length * slope;
        Section section = new Section(across, offset, length, signedWidth, slope);
        return new ImpactSite(center.add(offset), impact.normal(), center.subtract(start).normalize(), impact.surface(), section);
    }

    long column() {
        return ChunkPos.asLong(BlockPos.containing(point));
    }

    record Section(Vec3 across, Vec3 offset, double length, double signedWidth, double slope) {
    }
}
