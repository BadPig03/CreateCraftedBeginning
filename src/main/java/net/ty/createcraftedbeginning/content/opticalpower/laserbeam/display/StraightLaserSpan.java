package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.createmod.catnip.net.base.ClientboundPacketPayload;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record StraightLaserSpan(Direction facing, int start, int end, BeamBoundary boundary) implements LaserColumnSpan {
    private static final int PIXELS_PER_BLOCK = 16;
    private static final double WIDTH = 1.0 / PIXELS_PER_BLOCK;
    private static final double HALF_WIDTH = WIDTH / 2;

    static Map<Long, StraightLaserSpan> split(StraightLaserBeam beam) {
        BlockPos source = beam.emitter();
        Direction facing = beam.facing();
        Axis axis = facing.getAxis();
        BeamTip beamTip = BeamTip.of(beam);
        Vec3 face = beam.start();
        StraightLaserHit hit = beam.hit();
        Plane plane = Plane.of(hit, Vec3.ZERO, beam.direction());
        int length = (int) Math.round(hit.distance() * PIXELS_PER_BLOCK);
        Map<Long, StraightLaserSpan> spans = new HashMap<>();
        int start = 0;
        while (start < length) {
            BlockPos first = source.relative(facing, 1 + start / PIXELS_PER_BLOCK);
            int end = length;
            if (axis != Axis.Y) {
                int local = first.get(axis) & 15;
                int blocks = facing.getAxisDirection() == AxisDirection.POSITIVE ? 16 - local : local + 1;
                end = Math.min(length, start + blocks * PIXELS_PER_BLOCK);
            }

            boolean last = end == length;
            double endDistance = end / (double) PIXELS_PER_BLOCK;
            byte tip = BeamTip.at(beamTip.rangeTip(), endDistance, last && hit.impact() != null);
            BeamBoundary boundary = BeamBoundary.piece(beamTip.path(), tip, plane, last, face.relative(facing, start / (double) PIXELS_PER_BLOCK), WIDTH, face.relative(facing, endDistance), WIDTH);
            spans.put(ChunkPos.asLong(first), new StraightLaserSpan(facing, start, end, boundary));
            start = end;
        }
        return spans;
    }

    @Override
    public @Unmodifiable ClientboundPacketPayload packet(ServerLevel level, long column, BlockPos source, boolean remove) {
        return StraightLaserSpanPacket.of(level, source, this, remove);
    }

    byte tip() {
        return boundary.tip();
    }

    AABB bounds(BlockPos source) {
        Vec3 face = Vec3.atCenterOf(source).relative(facing, 0.5);
        Vec3 from = face.relative(facing, start / (double) PIXELS_PER_BLOCK);
        Vec3 to = face.relative(facing, end / (double) PIXELS_PER_BLOCK);
        AABB bounds = new AABB(from, to);
        return switch (facing.getAxis()) {
            case X -> bounds.inflate(0, HALF_WIDTH, HALF_WIDTH);
            case Y -> bounds.inflate(HALF_WIDTH, 0, HALF_WIDTH);
            case Z -> bounds.inflate(HALF_WIDTH, HALF_WIDTH, 0);
        };
    }
}
