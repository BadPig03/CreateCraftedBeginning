package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class StraightLaserDisplay {
    private static final double PORT_PARALLEL_EPSILON_SQUARED = 1.0E-12;

    private final LaserStream stream = new LaserStream();

    static Map<Long, ? extends LaserColumnSpan> split(ServerLevel level, StraightLaserBeam beam) {
        StraightLaserHit hit = beam.hit();
        Transmission lens = hit.transmission();
        PortFace port = hit.terminal().mountedPort();
        boolean obliquePort = port != null && port.normal().cross(beam.direction()).lengthSqr() > PORT_PARALLEL_EPSILON_SQUARED;
        boolean mounted = beam.mounted() != null;
        boolean reflected = hit.reflection() != null;
        if (!obliquePort && !mounted && lens != null && LensLaserColumn.supports(lens)) {
            return LensLaserColumn.split(beam, lens);
        }
        if (obliquePort || lens != null || (reflected || mounted) && folded(level, hit)) {
            return FoldedLaserColumn.split(beam, ShipBeamBasis.of(level, beam), level);
        }

        double pixels = hit.distance() * BeamWidthProfile.PIXELS_PER_BLOCK;
        if (!mounted && !reflected && hit.port() == null && pixels == Math.rint(pixels)) {
            return StraightLaserSpan.split(beam);
        }

        return MirrorLaserColumn.split(beam);
    }

    private static boolean folded(ServerLevel level, StraightLaserHit hit) {
        for (Reflection reflection = hit.reflection(); reflection != null; reflection = hit.reflection()) {
            if (hit.reason() == Stop.BLOCK || reflection.fold() != null) {
                return true;
            }

            hit = reflection.end();
        }
        return hit.port() != null && (hit.reason() == Stop.BLOCK || hit.mountedPort() != null) || BlockFaceEnd.ordinary(level, hit);
    }

    public void received(ServerPlayer player, LaserReceiptPacket receipt) {
        stream.received(player, receipt);
    }

    public void change(@Nullable StraightLaserBeam previous, @Nullable StraightLaserBeam next) {
        stream.change(previous, next);
    }

    public void flush(ServerLevel level) {
        stream.flush(level);
    }

    public void tracking(ServerPlayer player, long column, boolean leaving) {
        stream.tracking(player, column, leaving);
    }
}
