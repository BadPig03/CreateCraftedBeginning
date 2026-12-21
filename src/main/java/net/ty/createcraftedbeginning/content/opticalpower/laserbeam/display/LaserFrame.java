package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record LaserFrame(Map<Long, LaserPiece> pieces, Set<Long> windows, @Nullable AxialLaserColumn optical, @Nullable ImpactPacket impact) {
    static final LaserFrame EMPTY = new LaserFrame(Map.of(), Set.of(), null, null);

    LaserFrame {
        pieces = Map.copyOf(pieces);
        windows = Set.copyOf(windows);
    }

    static LaserFrame of(ServerLevel level, StraightLaserBeam beam) {
        BlockPos pos = beam.emitter();
        StraightLaserHit hit = beam.hit();
        Map<Long, LaserPiece> pieces = new HashMap<>();
        if (!hit.opticalSections().isEmpty()) {
            Map<Long, AxialLaserColumn> columns = OpticalSnapshot.split(beam);
            if (columns.isEmpty()) {
                return EMPTY;
            }

            return new LaserFrame(Map.of(), columns.keySet(), columns.values().iterator().next(), null);
        }
        if (!hit.axialCuts().isEmpty()) {
            AxialLaserColumn.splitVisible(beam).forEach((key, span) -> pieces.put(key, new AxialLaserPacket(pos, key, span)));
            return new LaserFrame(pieces, Set.of(), null, null);
        }

        StraightLaserDisplay.split(level, beam).forEach((key, span) -> pieces.put(key, span.packet(level, key, pos)));
        ImpactSite site = ImpactSite.of(beam);
        ImpactPacket impact = site == null ? null : new ImpactPacket(level.dimension().location(), pos, site.column(), site, BeamBrightness.FULL);
        return new LaserFrame(pieces, Set.of(), null, impact);
    }

    boolean empty() {
        return pieces.isEmpty() && windows.isEmpty() && impact == null;
    }

    Set<Long> columns() {
        if (optical != null) {
            return windows;
        }
        if (impact == null || pieces.containsKey(impact.column())) {
            return pieces.keySet();
        }

        Set<Long> keys = new HashSet<>(pieces.keySet());
        keys.add(impact.column());
        return keys;
    }

    LaserFrame restrict(Set<Long> watched) {
        Set<Long> keys = columns();
        if (watched.containsAll(keys)) {
            return this;
        }

        if (optical != null) {
            Set<Long> visible = new HashSet<>(windows);
            visible.retainAll(watched);
            if (visible.isEmpty()) {
                return EMPTY;
            }

            return new LaserFrame(Map.of(), visible, optical, null);
        }

        Map<Long, LaserPiece> visible = new HashMap<>(pieces);
        visible.keySet().retainAll(watched);
        return new LaserFrame(visible, Set.of(), null, impact != null && watched.contains(impact.column()) ? impact : null);
    }
}
