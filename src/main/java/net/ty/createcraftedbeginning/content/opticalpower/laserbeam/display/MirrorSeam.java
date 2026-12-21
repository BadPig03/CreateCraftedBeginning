package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamPolygon;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Material;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MirrorSeam {
    private static final double EPSILON = 1.0E-9;
    private static final double EPSILON_SQUARED = 1.0E-18;

    private final List<Face> faces;
    private final Material material;
    private final List<Plane> planes = new ArrayList<>();

    MirrorSeam(List<Face> faces, BeamShell layer) {
        material = switch (layer) {
            case OUTER -> Material.OUTER;
            case MIDDLE -> Material.MIDDLE;
            case INNER -> Material.INNER;
            case GOLD -> Material.GOLD;
            case CORE -> Material.CORE;
        };
        this.faces = faces;
        for (Face face : faces) {
            List<Vec3> vertices = face.vertices();
            Vec3 area = areaNormal(vertices);
            double lengthSquared = area.lengthSqr();
            Vec3 first = vertices.getFirst();
            double spanSquared = 0;
            for (Vec3 point : vertices) {
                spanSquared = Math.max(spanSquared, first.distanceToSqr(point));
            }
            if (lengthSquared <= EPSILON_SQUARED * spanSquared) {
                continue;
            }

            planes.add(new Plane(first, area.scale(1 / Math.sqrt(lengthSquared))));
        }
    }

    private static Vec3 areaNormal(List<Vec3> polygon) {
        int vertexCount = polygon.size();
        if (vertexCount < 3) {
            return Vec3.ZERO;
        }

        Vec3 origin = polygon.getFirst();
        Vec3 area = Vec3.ZERO;
        Vec3 previous = polygon.get(1).subtract(origin);
        for (int i = 2; i < vertexCount; i++) {
            Vec3 current = polygon.get(i).subtract(origin);
            area = area.add(previous.cross(current));
            previous = current;
        }
        return area;
    }

    Material material() {
        return material;
    }

    List<Face> faces() {
        return faces;
    }

    List<List<Vec3>> outside(List<List<Vec3>> fragments, boolean ownsCoplanar) {
        if (planes.size() < 4 || fragments.isEmpty()) {
            return fragments;
        }

        List<List<Vec3>> result = new ArrayList<>();
        for (List<Vec3> polygon : fragments) {
            boolean disjoint = false;
            for (Plane plane : planes) {
                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                for (Vec3 vertex : polygon) {
                    double distance = plane.distance(vertex);
                    min = Math.min(min, distance);
                    max = Math.max(max, distance);
                }
                if (min >= 0 && (max > 0 || ownsCoplanar && areaNormal(polygon).dot(plane.normal()) > 0)) {
                    disjoint = true;
                    break;
                }
            }
            if (disjoint) {
                result.add(polygon);
                continue;
            }

            List<Vec3> inside = polygon;
            for (Plane plane : planes) {
                if (!plane.crosses(inside)) {
                    continue;
                }

                List<Vec3> outside = BeamPolygon.clip(inside, plane::distance);
                if (areaNormal(outside).lengthSqr() > EPSILON_SQUARED) {
                    result.add(outside);
                }
                inside = BeamPolygon.clip(inside, p -> -plane.distance(p));
                if (inside.size() < 3) {
                    break;
                }
            }
        }
        return result;
    }

    private record Plane(Vec3 point, Vec3 normal) {
        private boolean crosses(List<Vec3> polygon) {
            for (Vec3 vertex : polygon) {
                if (distance(vertex) > 0) {
                    return true;
                }
            }
            return false;
        }

        private double distance(Vec3 vertex) {
            double signedDistance = vertex.subtract(point).dot(normal);
            if (Math.abs(signedDistance) < EPSILON) {
                return 0;
            }

            return signedDistance;
        }
    }
}
