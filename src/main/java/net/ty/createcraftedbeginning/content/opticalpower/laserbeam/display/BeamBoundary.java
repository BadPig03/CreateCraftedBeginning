package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamPolygon;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BeamBoundary(byte tip, @Nullable Plane plane, boolean end, Path path) {
    static final StreamCodec<FriendlyByteBuf, BeamBoundary> CODEC = StreamCodec.ofMember(BeamBoundary::write, BeamBoundary::read);
    private static final int CONTINUES = 128;
    private static final int SURFACE = 64;
    private static final int IMPACT = 63;
    private static final int PLANE_CULL_WIDTH_MULTIPLIER = 3;

    BeamBoundary(byte tip) {
        this(tip, null, true, (byte) Math.max(0, tip));
    }

    BeamBoundary(byte tip, @Nullable Plane plane) {
        this(tip, plane, true, (byte) Math.max(0, tip));
    }

    BeamBoundary(byte tip, @Nullable Plane plane, boolean end, byte range) {
        this(tip, plane, end, new Path(range, false));
    }

    static BeamBoundary read(FriendlyByteBuf buf) {
        int flags = buf.readUnsignedByte();
        Path path = Path.read(buf);
        int code = flags & SURFACE - 1;
        Plane plane = (flags & SURFACE) == 0 ? null : new Plane(buf.readVec3(), new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()));
        if (code == IMPACT) {
            return new BeamBoundary(BeamTip.IMPACT, plane, (flags & CONTINUES) == 0, path);
        }

        return new BeamBoundary((byte) code, plane, (flags & CONTINUES) == 0, path);
    }

    static BeamBoundary piece(Path path, byte tip, @Nullable Plane plane, boolean end, Vec3 from, double firstWidth, Vec3 to, double lastWidth) {
        if (plane != null && plane.inside(from) > PLANE_CULL_WIDTH_MULTIPLIER * firstWidth && plane.inside(to) > PLANE_CULL_WIDTH_MULTIPLIER * lastWidth) {
            plane = null;
        }
        return new BeamBoundary(tip, plane, end, path);
    }

    void write(FriendlyByteBuf buf) {
        int code = tip == BeamTip.IMPACT ? IMPACT : tip;
        buf.writeByte(code | (plane == null ? 0 : SURFACE) | (end ? 0 : CONTINUES));
        path.write(buf);
        if (plane == null) {
            return;
        }

        buf.writeVec3(plane.point());
        Vec3 normal = plane.normal();
        buf.writeFloat((float) normal.x);
        buf.writeFloat((float) normal.y);
        buf.writeFloat((float) normal.z);
    }

    record Path(byte range, boolean hitsBlock) {
        private static final int BLOCK_HIT = 128;

        static Path read(FriendlyByteBuf buf) {
            int flags = buf.readUnsignedByte();
            return new Path((byte) (flags & (BLOCK_HIT - 1)), (flags & BLOCK_HIT) != 0);
        }

        void write(FriendlyByteBuf buf) {
            buf.writeByte(range | (hitsBlock ? BLOCK_HIT : 0));
        }
    }

    record Plane(Vec3 point, Vec3 normal) {
        private static final double PARALLEL_CROSS_LENGTH_SQUARED_TOLERANCE = 1.0E-12;
        private static final double COPLANAR_DISTANCE_TOLERANCE = 1.0E-8;

        static @Nullable Plane of(StraightLaserHit hit, Vec3 origin, Vec3 direction) {
            BeamContact contact = hit.impact();
            if (contact == null) {
                return null;
            }

            Vec3 normal = contact.normal();
            if (normal.cross(direction).lengthSqr() < PARALLEL_CROSS_LENGTH_SQUARED_TOLERANCE) {
                return null;
            }

            return new Plane(hit.center().subtract(origin).add(contact.offset()), normal);
        }

        boolean contains(List<Vec3> vertices) {
            return vertices.stream().allMatch(vertex -> Math.abs(inside(vertex)) < COPLANAR_DISTANCE_TOLERANCE);
        }

        double inside(Vec3 v) {
            return normal.dot(v.subtract(point));
        }

        double farDepth(Vec3 start, Vec3 direction, Vec3 across, BeamWidthProfile profile) {
            double incidence = -normal.dot(direction);
            double center = inside(start) / incidence;
            double depthPerWidth = (Math.abs(normal.dot(across)) + Math.abs(normal.dot(direction.cross(across)))) / (2 * incidence);
            double slope = profile.slope();
            return center + BeamWidthProfile.crossingReach(profile.signedWidth() + center * slope, slope, depthPerWidth);
        }

        List<Face> cut(List<Face> faces) {
            return cut(faces, false);
        }

        List<Face> cut(List<Face> faces, boolean lightCap) {
            List<Face> result = new ArrayList<>();
            List<Vec3> cap = new ArrayList<>();
            boolean outside = false;
            for (Face surface : faces) {
                List<Vec3> face = surface.vertices();
                Vec3 a = face.getLast();
                double da = inside(a);
                for (Vec3 b : face) {
                    double db = inside(b);
                    outside |= db < 0;
                    if (db == 0) {
                        cap.add(b);
                    }
                    else if (da < 0 && db > 0 || da > 0 && db < 0) {
                        cap.add(a.lerp(b, da / (da - db)));
                    }
                    a = b;
                    da = db;
                }
                List<Vec3> clipped = BeamPolygon.clip(face, this::inside);
                if (clipped.size() < 3) {
                    continue;
                }

                result.add(new Face(clipped, surface.cap(), surface.internal()));
            }
            if (!outside) {
                return faces;
            }

            if (cap.size() < 3) {
                return result;
            }

            Vec3 center = cap.stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0 / cap.size());
            Vec3 u = Math.abs(normal.y) < 0.9 ? normal.cross(new Vec3(0, 1, 0)).normalize() : normal.cross(new Vec3(1, 0, 0)).normalize();
            Vec3 v = u.cross(normal);
            List<Vec3> sorted = cap.stream().distinct().sorted(Comparator.comparingDouble(vertex -> {
                Vec3 offset = vertex.subtract(center);
                return Math.atan2(offset.dot(v), offset.dot(u));
            })).toList();
            if (sorted.size() >= 3) {
                result.add(new Face(sorted, lightCap));
            }
            return result;
        }

        Plane transform(Vec3 origin, UnaryOperator<Vec3> rotate) {
            return new Plane(rotate.apply(point).add(origin), rotate.apply(normal));
        }
    }
}
