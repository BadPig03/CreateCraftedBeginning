package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record OpticalSection(Vec3 start, Vec3 direction, Vec3 transverse, BeamWidthProfile profile, double travel, double distance, @Nullable Vec3 entrance, @Nullable Vec3 exit, List<Patch> patches, List<AABB> blockers) {
    public OpticalSection {
        patches = List.copyOf(patches);
        blockers = List.copyOf(blockers);
    }

    public OpticalSection(Vec3 start, Vec3 direction, Vec3 transverse, BeamWidthProfile profile, double travel, double distance, @Nullable Vec3 entrance, @Nullable Vec3 exit, List<Patch> patches) {
        this(start, direction, transverse, profile, travel, distance, entrance, exit, patches, List.of());
    }

    public List<Patch> shell(@Nullable OpticalSection previous, boolean turns, double scale) {
        return OpticalOcclusion.shell(this, previous, turns, scale);
    }

    public enum End {
        BLOCK,
        PORT,
        JOINT,
        RANGE,
        UNLOADED
    }

    // Vertices store normalized aperture coordinates (u, v) and local stop depth, not world positions.
    public record Patch(List<Vec3> vertices, End end) {
        public Patch {
            vertices = List.copyOf(vertices);
        }
    }
}
