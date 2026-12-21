package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes.DoubleLineConsumer;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.AxialCut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AxialOcclusion implements DoubleLineConsumer {
    private static final double MIN = 0.5 - StraightLaserQuery.HALF_WIDTH;
    private static final double MAX = 0.5 + StraightLaserQuery.HALF_WIDTH;
    private static final Rect SOURCE = new Rect(MIN, MIN, MAX, MAX);
    private static final Comparator<Entry> ORDER = Comparator.comparingDouble(Entry::distance).thenComparing(Entry::owner);

    private final BlockPos emitter;
    private final Direction facing;
    private final BlockPos owner;
    private final Axis normal;
    private final Axis horizontal;
    private final Axis vertical;
    private final boolean positive;
    private final PriorityQueue<Entry> pending = new PriorityQueue<>(ORDER);
    private final List<AxialCut> cuts = new ArrayList<>();
    private List<Rect> lit = List.of(SOURCE);

    AxialOcclusion(BlockPos emitter, Direction facing, BlockPos owner) {
        this.emitter = emitter;
        this.facing = facing;
        this.owner = owner;
        normal = facing.getAxis();
        horizontal = normal == Axis.X ? Axis.Z : Axis.X;
        vertical = normal == Axis.Y ? Axis.Z : Axis.Y;
        positive = facing.getAxisDirection() == AxisDirection.POSITIVE;
    }

    @Override
    public void consume(double x0, double y0, double z0, double x1, double y1, double z1) {
        if (x0 >= x1 || y0 >= y1 || z0 >= z1) {
            return;
        }

        int dx = owner.getX() - emitter.getX();
        int dy = owner.getY() - emitter.getY();
        int dz = owner.getZ() - emitter.getZ();
        AABB box = new AABB(dx + x0, dy + y0, dz + z0, dx + x1, dy + y1, dz + z1);
        if (positive ? box.max(normal) <= 1 : box.min(normal) >= 0) {
            return;
        }

        double entry = StraightLaserQuery.axialEntry(normal, positive, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        if (Double.isFinite(entry)) {
            pending.add(new Entry(entry, owner.immutable(), box));
        }
    }

    @Nullable StraightLaserHit blocked(double limit, boolean includeEnd) {
        Entry first = null;
        while (!pending.isEmpty()) {
            Entry entry = pending.element();
            if (entry.distance() > limit || !includeEnd && entry.distance() == limit) {
                break;
            }

            pending.remove();
            int before = cuts.size();
            subtract(entry);
            if (cuts.size() == before) {
                continue;
            }
            if (first == null || first.distance() != entry.distance()) {
                first = entry;
            }
            if (!lit.isEmpty()) {
                continue;
            }

            Vec3 center = Vec3.atCenterOf(emitter).relative(facing, 0.5 + entry.distance());
            BeamContact impact = StraightLaserQuery.contact(facing, entry.distance(), first.box());
            return new StraightLaserHit(entry.distance(), center, Stop.BLOCK, first.owner(), null, null, null, List.of(), null, impact, null, -1, cuts);
        }

        return null;
    }

    StraightLaserHit finish(StraightLaserHit end, double distance) {
        PortFootprint light = null;
        if (end.port() != null) {
            light = measure(end.port().getReceivingShape().bounds(), distance);
        }
        if (light == null && cuts.isEmpty()) {
            return end;
        }

        return new StraightLaserHit(end.distance(), end.center(), end.reason(), end.obstacle(), end.port(), null, null, end.crystal(), light, end.impact(), null, -1, cuts);
    }

    boolean hasCuts() {
        return !cuts.isEmpty();
    }

    private void subtract(Entry entry) {
        List<Rect> next = new ArrayList<>(lit.size());
        for (Rect region : lit) {
            Rect shadow = region.intersect(entry.box(), horizontal, vertical);
            if (shadow == null) {
                next.add(region);
                continue;
            }

            cuts.add(new AxialCut(entry.distance(), shadow.left, shadow.bottom, shadow.right, shadow.top));
            if (region.left < shadow.left) {
                next.add(new Rect(region.left, region.bottom, shadow.left, region.top));
            }
            if (region.right > shadow.right) {
                next.add(new Rect(shadow.right, region.bottom, region.right, region.top));
            }
            if (region.bottom < shadow.bottom) {
                next.add(new Rect(shadow.left, region.bottom, shadow.right, shadow.bottom));
            }
            if (region.top > shadow.top) {
                next.add(new Rect(shadow.left, shadow.top, shadow.right, region.top));
            }
        }
        lit = next;
    }

    private PortFootprint measure(AABB opening, double distance) {
        double width = BeamWidthProfile.PIXEL;
        double area = 0;
        List<Patch> patches = new ArrayList<>(lit.size());
        for (Rect region : lit) {
            Rect patch = region.intersect(opening, horizontal, vertical);
            if (patch == null) {
                continue;
            }

            area += (patch.right - patch.left) * (patch.top - patch.bottom);
            patches.add(Patch.rectangle(patch.left, patch.bottom, patch.right, patch.top, width));
        }

        return new PortFootprint(Math.min(1, area / (width * width)), area, distance, distance, patches);
    }

    private record Entry(double distance, BlockPos owner, AABB box) {
    }

    private record Rect(double left, double bottom, double right, double top) {
        private @Nullable Rect intersect(AABB box, Axis horizontal, Axis vertical) {
            double u0 = Math.max(left, box.min(horizontal));
            double v0 = Math.max(bottom, box.min(vertical));
            double u1 = Math.min(right, box.max(horizontal));
            double v1 = Math.min(top, box.max(vertical));
            if (u0 >= u1 || v0 >= v1) {
                return null;
            }

            return new Rect(u0, v0, u1, v1);
        }
    }
}
