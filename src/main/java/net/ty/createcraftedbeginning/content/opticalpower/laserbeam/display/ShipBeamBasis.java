package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record ShipBeamBasis(Vec3 start, Vec3 direction, Vec3 transverse) {
    static @Nullable ShipBeamBasis of(ServerLevel level, StraightLaserBeam beam) {
        Launch launch = beam.mounted();
        if (launch == null) {
            return null;
        }

        StraightLaserHit hit = beam.hit();
        for (Leg leg = hit.outgoing(); leg != null; leg = hit.outgoing()) {
            if (hit.reason() != Stop.MOVING_BLOCK) {
                return null;
            }

            hit = leg.end();
        }

        BlockPos obstacle = hit.obstacle();
        if (hit.reason() != Stop.MOVING_BLOCK || hit.port() == null || obstacle == null) {
            return null;
        }

        UUID bodyId = SubLevelBridge.subLevelId(level, beam.emitter());
        if (bodyId == null || !bodyId.equals(SubLevelBridge.subLevelId(level, obstacle))) {
            return null;
        }

        Vec3 launchStart = launch.start();
        AABB reach = new AABB(launchStart, launchStart).inflate(beam.range() + 1);
        List<BlockPos> anchors = SubLevelBridge.renderBodyAnchors(level, reach);
        if (anchors.size() != 1 || !bodyId.equals(SubLevelBridge.subLevelId(level, anchors.getFirst())) || !level.getEntitiesOfClass(AbstractContraptionEntity.class, reach).isEmpty()) {
            return null;
        }

        Vec3 origin = Vec3.atCenterOf(BlockPos.containing(launchStart));
        return new ShipBeamBasis(launchStart.subtract(origin), launch.direction(), launch.transverse());
    }

    Vec3 localVector(Vec3 vector) {
        return project(vector, direction.cross(transverse));
    }

    @Unmodifiable
    List<List<Vec3>> localFaces(List<List<Vec3>> faces) {
        Vec3 side = direction.cross(transverse);
        return faces.stream().map(face -> face.stream().map(vertex -> project(vertex.subtract(start), side)).toList()).toList();
    }

    private Vec3 project(Vec3 vector, Vec3 side) {
        return new Vec3(vector.dot(direction), vector.dot(transverse), vector.dot(side));
    }
}
