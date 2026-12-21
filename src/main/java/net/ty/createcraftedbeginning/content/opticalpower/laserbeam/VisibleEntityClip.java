package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalProjection.Face;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class VisibleEntityClip {
    private final List<Body> candidates;
    private final Map<Face, Entity> owners = new IdentityHashMap<>();
    private final Set<Entity> illuminated = new LinkedHashSet<>();

    VisibleEntityClip(List<Body> candidates) {
        this.candidates = candidates;
    }

    void project(Vec3 start, OpticalProjection projection, List<Face> faces, @Nullable List<AABB> blockers) {
        owners.clear();
        Vec3 offset = start.scale(-1);
        for (Body body : candidates) {
            AABB box = body.bounds.move(offset);
            int first = faces.size();
            projection.box(BlockPos.ZERO, box, faces);
            if (first == faces.size()) {
                continue;
            }

            if (blockers != null) {
                blockers.add(box);
            }
            for (int i = first; i < faces.size(); i++) {
                owners.put(faces.get(i), body.entity);
            }
        }
    }

    boolean receive(Face face) {
        Entity entity = owners.get(face);
        if (entity == null) {
            return false;
        }

        illuminated.add(entity);
        return true;
    }

    boolean owns(Face face) {
        return owners.containsKey(face);
    }

    List<Entity> targets() {
        return List.copyOf(illuminated);
    }

    record Body(Entity entity, AABB bounds) {
    }
}
