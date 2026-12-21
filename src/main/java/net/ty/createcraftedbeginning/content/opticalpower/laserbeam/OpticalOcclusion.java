package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.Contraption;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Panel;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalProjection.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.End;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.AxialCut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.MountedPath.Mirror;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.MountedPath.Occluder;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.MountedPath;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reception;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.VisibleBeamFaces.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class OpticalOcclusion {
    private static final AABB FULL_BLOCK = new AABB(0, 0, 0, 1, 1, 1);
    private static final List<AABB> CHAMBER_BOXES = List.copyOf(CCBShapes.PHOTOTHERMAL_CHAMBER.toAabbs());

    private final @Nullable VisibleEntityClip entities;
    private final List<OpticalSection> sections = new ArrayList<>();
    private final List<Solid> solids = new ArrayList<>();
    private final List<Detector> detectors = new ArrayList<>();
    private final List<Reception> receptions = new ArrayList<>();
    private final List<Mirror> mirrors = new ArrayList<>();
    private final List<Occluder> occluders = new ArrayList<>();
    private boolean movingShadow;
    private List<List<Vec3>> lit = List.of(VisibleBeamFaces.APERTURE);
    private @Nullable Vec3 entrance;
    private double travel;
    private boolean clipped;

    OpticalOcclusion() {
        this(null);
    }

    OpticalOcclusion(@Nullable VisibleEntityClip entities) {
        this.entities = entities;
    }

    OpticalOcclusion(Vec3 start, SquareBeamSweep frame, StraightLaserHit first, @Nullable Vec3 normal, boolean reflected) {
        this();
        List<Patch> patches = new ArrayList<>();
        Vec3 vertical = frame.direction.cross(frame.transverse);
        Axis horizontalAxis = frame.direction.x != 0 ? Axis.Z : Axis.X;
        Axis verticalAxis = frame.direction.y != 0 ? Axis.Z : Axis.Y;
        for (AxialCut cut : first.axialCuts()) {
            double x0 = (cut.minU() - 0.5) / BeamWidthProfile.PIXEL;
            double y0 = (cut.minV() - 0.5) / BeamWidthProfile.PIXEL;
            double x1 = (cut.maxU() - 0.5) / BeamWidthProfile.PIXEL;
            double y1 = (cut.maxV() - 0.5) / BeamWidthProfile.PIXEL;
            Vec3 lo = Vec3.ZERO.with(horizontalAxis, x0).with(verticalAxis, y0);
            Vec3 hi = Vec3.ZERO.with(horizontalAxis, x1).with(verticalAxis, y1);
            double u0 = lo.dot(frame.transverse);
            double u1 = hi.dot(frame.transverse);
            double v0 = lo.dot(vertical);
            double v1 = hi.dot(vertical);
            double left = Math.min(u0, u1);
            double right = Math.max(u0, u1);
            double bottom = Math.min(v0, v1);
            double top = Math.max(v0, v1);
            List<Vec3> region = List.of(new Vec3(left, bottom, 0), new Vec3(right, bottom, 0), new Vec3(right, top, 0), new Vec3(left, top, 0));
            List<List<Vec3>> next = new ArrayList<>();
            for (List<Vec3> piece : lit) {
                VisibleBeamFaces.subtract(piece, region, next);
            }
            lit = next;
            patches.add(flat(region, cut.distance(), End.BLOCK));
            clipped = true;
        }
        double distance = first.distance();
        for (List<Vec3> piece : lit) {
            patches.add(flat(piece, distance, End.JOINT));
        }
        advance(start, frame, BeamWidthProfile.ONE_PIXEL, distance, normal, reflected, patches);
    }

    static List<Patch> shell(OpticalSection section, @Nullable OpticalSection previous, boolean turns, double scale) {
        SquareBeamSweep frame = new SquareBeamSweep(section.direction(), section.transverse());
        BeamWidthProfile wide = section.profile().scaled(scale);
        double distance = section.distance();
        OpticalProjection projection = new OpticalProjection(frame, wide, distance, true);
        List<Cell> cells = new ArrayList<>();
        if (previous == null) {
            cells.add(new Cell(VisibleBeamFaces.APERTURE, null, null));
        }
        else {
            for (Patch patch : previous.patches()) {
                if (patch.end() != End.JOINT) {
                    continue;
                }

                List<Vec3> points = patch.vertices();
                if (turns) {
                    points = points.reversed().stream().map(point -> new Vec3(point.x, -point.y, 0)).toList();
                }
                cells.add(new Cell(points, null, null));
            }
        }

        List<Face> faces = new ArrayList<>();
        for (AABB box : section.blockers()) {
            projection.box(BlockPos.ZERO, box, faces);
        }
        for (Face face : faces) {
            cells = cover(cells, face, null);
        }

        List<Patch> patches = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            if (cell.face == null) {
                patches.add(flat(cell.polygon, distance, End.RANGE));
                continue;
            }

            patches.add(cell.face.patch(cell.polygon, End.BLOCK));
        }
        return patches;
    }

    private static void joinBoxes(List<AABB> boxes, Axis axis, Axis u, Axis v) {
        if (boxes.size() < 2) {
            return;
        }

        boxes.sort(Comparator.comparingDouble((AABB box) -> box.min(u)).thenComparingDouble(box -> box.max(u)).thenComparingDouble(box -> box.min(v)).thenComparingDouble(box -> box.max(v)).thenComparingDouble(box -> box.min(axis)));
        int last = 0;
        for (int i = 1; i < boxes.size(); i++) {
            AABB first = boxes.get(last);
            AABB next = boxes.get(i);
            if (first.max(axis) == next.min(axis) && first.min(u) == next.min(u) && first.max(u) == next.max(u) && first.min(v) == next.min(v) && first.max(v) == next.max(v)) {
                boxes.set(last, first.minmax(next));
                continue;
            }

            boxes.set(++last, next);
        }
        boxes.subList(last + 1, boxes.size()).clear();
    }

    private static Patch flat(List<Vec3> polygon, double depth, End end) {
        List<Vec3> vertices = new ArrayList<>(polygon.size());
        for (Vec3 point : polygon) {
            vertices.add(point.with(Axis.Z, depth));
        }
        return new Patch(vertices, end);
    }

    private static List<Cell> cover(List<Cell> cells, Face face, @Nullable Contact contact) {
        List<Cell> result = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            List<List<Vec3>> pieces = new ArrayList<>();
            List<Vec3> overlap = face.partition(cell.polygon, cell.face, pieces);
            boolean covered = OpticalProjection.visible(overlap);
            boolean partialShadow = contact == null && cell.face == null && !overlap.isEmpty() && !pieces.isEmpty();
            if (!covered && !partialShadow) {
                result.add(cell);
                continue;
            }

            for (List<Vec3> piece : pieces) {
                result.add(new Cell(piece, cell.face, cell.contact));
            }
            if (!covered) {
                continue;
            }

            result.add(new Cell(overlap, face, contact));
        }
        return result;
    }

    double inspect(BlockPos pos, VoxelShape shape, Vec3 start, TaperedBeamSweep sweep) {
        double nearest = Double.POSITIVE_INFINITY;
        Vec3 offset = Vec3.atLowerCornerOf(pos).subtract(start);
        for (AABB local : shape.toAabbs()) {
            AABB box = local.move(offset);
            double entry = sweep.firstContact(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            if (!Double.isFinite(entry) && !sweep.touchesOuter(box)) {
                continue;
            }

            solids.add(new Solid(pos.immutable(), box, entry, null, local));
            nearest = Math.min(nearest, entry);
        }
        return nearest;
    }

    // Each stationary owner is visited once. Only a complete layer can bound the search;
    // the projection still resolves the actual shadows and any nearer devices.
    boolean coversLayer(Axis normal, double speed, Vec3 center, Vec3 extent) {
        double plane = center.get(normal);
        if (solids.isEmpty() || plane != Math.rint(plane)) {
            return false;
        }

        int layer = (int) plane - (speed < 0 ? 1 : 0);
        Axis u = normal == Axis.X ? Axis.Z : Axis.X;
        Axis v = normal == Axis.Y ? Axis.Z : Axis.Y;
        int minU = Mth.floor(Math.nextDown(center.get(u) - extent.get(u)));
        int maxU = Mth.floor(center.get(u) + extent.get(u));
        int minV = Mth.floor(Math.nextDown(center.get(v) - extent.get(v)));
        int maxV = Mth.floor(center.get(v) + extent.get(v));
        long missing = ((long) maxU - minU + 1) * ((long) maxV - minV + 1);
        if (missing > solids.size()) {
            return false;
        }

        for (Solid solid : solids) {
            BlockPos pos = solid.pos;
            if (pos.get(normal) == layer && pos.get(u) >= minU && pos.get(u) <= maxU && pos.get(v) >= minV && pos.get(v) <= maxV && FULL_BLOCK.equals(solid.shape) && --missing == 0) {
                return true;
            }
        }
        return false;
    }

    void inspectMoving(BlockPos owner, AABB box, TaperedBeamSweep local) {
        double entry = local.firstContact(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
        if (!Double.isFinite(entry) && !local.touchesOuter(box)) {
            return;
        }

        solids.add(new Solid(owner.immutable(), box, entry, local.frame, null));
    }

    void detector(BlockPos pos, Kind kind) {
        detectors.add(new Detector(pos.immutable(), kind, null, null, null, null));
    }

    void movingChamber(BlockPos pos, Vec3 offset, TaperedBeamSweep local, Vec3 scale, ShipShutter ship) {
        detectors.add(new Detector(pos.immutable(), Kind.CHAMBER, offset, local.frame, scale, ship));
    }

    void movingCrystal(BlockPos pos, Vec3 offset, TaperedBeamSweep local) {
        detectors.add(new Detector(pos.immutable(), Kind.CRYSTAL, offset, local.frame, null, null));
    }

    Candidates candidates() {
        return new Candidates(List.copyOf(solids), List.copyOf(detectors));
    }

    void restore(Candidates candidates) {
        solids.addAll(candidates.solids);
        detectors.addAll(candidates.detectors);
    }

    void reflected(Panel panel) {
        Contraption carrier = panel.carrier();
        if (carrier == null || carrier.entity == null) {
            return;
        }

        mirrors.add(new Mirror(sections.size() - 1, carrier.entity.getId(), panel.pos().immutable()));
    }

    StraightLaserHit complete(StraightLaserHit hit) {
        MountedPath path = mirrors.isEmpty() || movingShadow ? null : new MountedPath(mirrors, occluders);
        if (!clipped && path == null && receptions.isEmpty()) {
            return hit;
        }

        return hit.withSections(clipped ? sections : List.of(), path, receptions);
    }

    StraightLaserHit trace(Vec3 start, TaperedBeamSweep sweep, StraightLaserHit limit, @Nullable Vec3 mirror, @Nullable Pass pass) {
        SquareBeamSweep frame = sweep.frame;
        double depth = limit.distance();
        Vec3 exit = pass == null ? mirror : pass.normal();
        boolean turns = depth > 0 && depth < sweep.range && (mirror != null || pass != null);
        if (turns && solids.isEmpty() && detectors.isEmpty() && entities == null) {
            List<Patch> patches = new ArrayList<>(lit.size());
            for (List<Vec3> piece : lit) {
                patches.add(flat(piece, depth, End.JOINT));
            }
            advance(start, frame, sweep.profile, depth, exit, mirror != null, patches);
            return limit;
        }

        Stop reason = limit.reason();
        boolean includeEnd = reason == Stop.RANGE;
        OpticalProjection projection = new OpticalProjection(frame, sweep.profile, depth, includeEnd);
        List<Cell> cells = new ArrayList<>();
        for (List<Vec3> piece : lit) {
            cells.add(new Cell(piece, null, null));
        }
        List<Face> faces = new ArrayList<>();
        List<AABB> blockers = new ArrayList<>();
        boolean projectShells = includeEnd && sweep.profile.expandsFromStart();
        for (Solid solid : solids) {
            boolean aligned = solid.frame == null || solid.frame.direction.equals(frame.direction) && solid.frame.transverse.equals(frame.transverse);
            if (projectShells && aligned) {
                blockers.add(solid.box);
            }

            if (!(solid.entry < depth || includeEnd && solid.entry == depth)) {
                continue;
            }

            OpticalProjection space = solid.frame == null ? projection : new OpticalProjection(solid.frame, sweep.profile, depth, includeEnd);
            space.box(solid.pos, solid.box, faces);
            if (solid.shape == null) {
                projectShells &= aligned;
                movingShadow = true;
                continue;
            }

            occluders.add(new Occluder(sections.size(), solid.pos, solid.shape));
        }
        solids.clear();
        for (Face face : faces) {
            cells = cover(cells, face, null);
        }

        List<LaserReceiver> receivers = new ArrayList<>(detectors.size());
        for (Detector detector : detectors) {
            SquareBeamSweep local = detector.frame == null ? frame : detector.frame;
            boolean aligned = local.direction.equals(frame.direction) && local.transverse.equals(frame.transverse);
            projectShells &= aligned;
            OpticalProjection space = detector.frame == null ? projection : new OpticalProjection(local, sweep.profile, depth, includeEnd);
            cells = detector.project(start, local, space, cells, receivers, projectShells ? blockers : null);
        }

        if (entities != null) {
            faces.clear();
            entities.project(start, projection, faces, projectShells ? blockers : null);
            for (Face face : faces) {
                cells = cover(cells, face, null);
            }
        }

        End end = turns ? End.JOINT : switch (reason) {
            case RANGE -> End.RANGE;
            case UNLOADED -> End.UNLOADED;
            default -> End.BLOCK;
        };
        List<Patch> patches = new ArrayList<>();
        List<List<Vec3>> remaining = new ArrayList<>();
        double last = -1;
        Face wall = null;
        for (Cell cell : cells) {
            if (cell.face == null) {
                patches.add(flat(cell.polygon, depth, end));
                remaining.add(cell.polygon);
                continue;
            }

            Contact contact = cell.contact;
            Patch shadow = cell.face.patch(cell.polygon, contact == null ? End.BLOCK : End.PORT);
            if (contact != null) {
                contact.receiver.receive(cell.face, shadow, contact.local, contact.surface);
            }
            else {
                clipped = true;
                if (entities != null && entities.receive(cell.face)) {
                    movingShadow = true;
                }
            }
            patches.add(shadow);
            for (Vec3 vertex : shadow.vertices()) {
                if (!(vertex.z > last || vertex.z == last && wall != null && cell.face.owner.compareTo(wall.owner) < 0)) {
                    continue;
                }

                last = vertex.z;
                wall = cell.face;
            }
        }
        int first = receptions.size();
        for (LaserReceiver receiver : receivers) {
            Reception reception = receiver.finish(sections.size(), start, frame.direction);
            if (reception != null) {
                receptions.add(reception);
            }
        }
        if (first < receptions.size()) {
            movingShadow = true;
            clipped |= !remaining.isEmpty() || receptions.size() > first + 1;
        }
        if (!clipped && (wall != null || includeEnd)) {
            StraightLaserHit received = first < receptions.size() ? receptions.get(first).hit() : null;
            for (Detector detector : detectors) {
                StraightLaserHit front = detector.fullFront(start, sweep, depth, received);
                if (front != null) {
                    return front;
                }
            }
        }
        detectors.clear();
        lit = remaining;
        if (remaining.isEmpty() && wall != null) {
            advance(start, frame, sweep.profile, last, null, false, patches);
            Vec3 center = start.add(frame.direction.scale(last));
            if (entities != null && entities.owns(wall)) {
                return new StraightLaserHit(last, center, Stop.ENTITY, null);
            }

            for (int i = first; i < receptions.size(); i++) {
                StraightLaserHit hit = receptions.get(i).hit();
                if (wall.owner.equals(hit.obstacle()) && wall.in(projection) == (hit.reason() == Stop.BLOCK)) {
                    return new StraightLaserHit(last, center, hit.reason(), hit.obstacle(), hit.port(), null, null, hit.crystal(), hit.portLight(), null, hit.mountedPort(), hit.cageFraction());
                }
            }
            if (!wall.in(projection)) {
                return new StraightLaserHit(last, center, Stop.MOVING_BLOCK, null);
            }

            return new StraightLaserHit(last, center, Stop.BLOCK, wall.owner);
        }

        if (projectShells && !blockers.isEmpty()) {
            joinBoxes(blockers, Axis.X, Axis.Y, Axis.Z);
            joinBoxes(blockers, Axis.Z, Axis.X, Axis.Y);
            joinBoxes(blockers, Axis.Y, Axis.Z, Axis.X);
            clipped = true;
            sections.add(new OpticalSection(start, frame.direction, frame.transverse, sweep.profile, travel, depth, entrance, null, patches, blockers));
            return limit;
        }

        advance(start, frame, sweep.profile, depth, turns ? exit : null, turns && mirror != null, patches);
        return limit;
    }

    private void advance(Vec3 start, SquareBeamSweep frame, BeamWidthProfile profile, double distance, @Nullable Vec3 exit, boolean reflected, List<Patch> patches) {
        sections.add(new OpticalSection(start, frame.direction, frame.transverse, profile, travel, distance, entrance, exit, patches));
        entrance = exit;
        travel += distance;
        if (!reflected || lit.size() == 1 && lit.getFirst() == VisibleBeamFaces.APERTURE) {
            return;
        }

        lit = lit.stream().map(piece -> piece.reversed().stream().map(q -> new Vec3(q.x, -q.y, 0)).toList()).toList();
    }

    enum Kind {
        CHAMBER,
        CRYSTAL,
        CAGE
    }

    record Candidates(List<Solid> solids, List<Detector> detectors) {
    }

    private record Detector(BlockPos pos, Kind kind, @Nullable Vec3 offset, @Nullable SquareBeamSweep frame, @Nullable Vec3 scale, @Nullable ShipShutter ship) {
        private List<Cell> project(Vec3 start, SquareBeamSweep local, OpticalProjection space, List<Cell> cells, List<LaserReceiver> receivers, @Nullable List<AABB> blockers) {
            Vec3 origin = offset != null ? offset : Vec3.atLowerCornerOf(pos).subtract(start);
            Vec3 relative = origin.scale(-1);
            Stop reason = frame == null ? Stop.BLOCK : Stop.MOVING_BLOCK;
            List<Face> faces = new ArrayList<>();
            if (kind == Kind.CHAMBER) {
                for (Direction side : Iterate.directions) {
                    PhotothermalChamberPort port = PhotothermalChamberPort.facing(side);
                    if (port == null || side.getAxisDirection().getStep() * local.direction.get(side.getAxis()) >= 0) {
                        continue;
                    }

                    AABB opening = scale(port.getReceivingShape().bounds()).move(origin);
                    if (blockers != null) {
                        blockers.add(opening);
                    }
                    faces.clear();
                    space.opening(pos, opening, side, faces);
                    if (faces.isEmpty()) {
                        continue;
                    }

                    PortFace mounted = ship == null ? null : ship.portFace(pos, port, local.direction);
                    LaserReceiver receiver = new LaserReceiver(pos, reason, local.direction, port, mounted);
                    receivers.add(receiver);
                    Contact contact = new Contact(receiver, relative, null);
                    for (Face face : faces) {
                        cells = cover(cells, face, contact);
                    }
                }
            }

            LaserReceiver receiver = null;
            if (kind != Kind.CHAMBER) {
                receiver = new LaserReceiver(pos, reason, local.direction, null, null);
                receivers.add(receiver);
            }
            List<AABB> shapes = switch (kind) {
                case CHAMBER -> CHAMBER_BOXES;
                case CAGE -> CageLaserInputs.RECEIVING_SHAPE;
                case CRYSTAL -> CrystalFootprint.SOLIDS;
            };
            for (int i = 0; i < shapes.size(); i++) {
                AABB shape = scale(shapes.get(i));
                AABB box = shape.move(origin);
                if (blockers != null) {
                    blockers.add(box);
                }
                faces.clear();
                space.box(pos, box, faces);
                for (Face face : faces) {
                    Direction side = face.side;
                    if (receiver == null || side == null || kind == Kind.CRYSTAL && i < CrystalFootprint.FIRST_RECEIVING_SOLID) {
                        cells = cover(cells, face, null);
                        continue;
                    }

                    Surface surface = null;
                    if (kind == Kind.CRYSTAL) {
                        Axis axis = side.getAxis();
                        double plane = side.getAxisDirection().getStep() > 0 ? shape.max(axis) : shape.min(axis);
                        surface = new Surface(side, plane);
                    }
                    cells = cover(cells, face, new Contact(receiver, relative, surface));
                }
            }
            return cells;
        }

        private @Nullable StraightLaserHit fullFront(Vec3 start, TaperedBeamSweep sweep, double limit, @Nullable StraightLaserHit received) {
            if (kind != Kind.CHAMBER || received != null && !pos.equals(received.obstacle())) {
                return null;
            }

            SquareBeamSweep axes = frame == null ? sweep.frame : frame;
            Direction side = Direction.getNearest(axes.direction.x, axes.direction.y, axes.direction.z).getOpposite();
            Axis normal = side.getAxis();
            PhotothermalChamberPort port = PhotothermalChamberPort.facing(side);
            if (port == null || Math.abs(axes.direction.get(normal)) != 1 || received != null && received.port() != port) {
                return null;
            }

            Vec3 origin = offset != null ? offset : Vec3.atLowerCornerOf(pos).subtract(start);
            double factor = scale == null ? 1 : scale.get(normal);
            double distance = (origin.get(normal) + port.frontCenter(BlockPos.ZERO).get(normal) * factor) * axes.direction.get(normal);
            if (distance < 0 || distance > limit) {
                return null;
            }

            AABB opening = scale(port.getReceivingShape().bounds()).move(origin);
            double aperture = axes.direction.get(normal) > 0 ? opening.min(normal) : -opening.max(normal);
            if (received == null && aperture <= limit) {
                return null;
            }

            double ratio = sweep.profile.widthAt(distance) / BeamWidthProfile.PIXEL;
            for (Axis axis : Axis.values()) {
                double extent = axes.extent.get(axis) * ratio;
                if (axis != normal && (opening.min(axis) > -extent || opening.max(axis) < extent)) {
                    return null;
                }
            }

            Vec3 center = start.add(sweep.frame.direction.scale(distance));
            if (received == null) {
                return new StraightLaserHit(distance, center, frame == null ? Stop.BLOCK : Stop.MOVING_BLOCK, pos);
            }

            return new StraightLaserHit(distance, center, received.reason(), pos, port, null, null, List.of(), received.portLight(), null, received.mountedPort());
        }

        private AABB scale(AABB box) {
            if (scale == null) {
                return box;
            }

            return new AABB(box.minX * scale.x, box.minY * scale.y, box.minZ * scale.z, box.maxX * scale.x, box.maxY * scale.y, box.maxZ * scale.z);
        }
    }

    private record Solid(BlockPos pos, AABB box, double entry, @Nullable SquareBeamSweep frame, @Nullable AABB shape) {
    }

    private record Cell(List<Vec3> polygon, @Nullable Face face, @Nullable Contact contact) {
    }

    private record Contact(LaserReceiver receiver, Vec3 local, @Nullable Surface surface) {
    }
}
