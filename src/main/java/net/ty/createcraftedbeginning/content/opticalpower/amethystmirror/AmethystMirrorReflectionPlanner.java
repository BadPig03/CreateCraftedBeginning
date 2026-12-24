package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.amethystlens.AmethystLensBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reception;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserRuntime;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlockEntity;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberBlock;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystMirrorReflectionPlanner {
    private static final double POINT_TOLERANCE = 1.0E-4;
    private static final double DIRECTION_TOLERANCE_SQUARED = 1.0E-10;

    private AmethystMirrorReflectionPlanner() {
    }

    static AmethystMirrorAimResult plan(ServerLevel level, ServerPlayer player, AmethystMirrorBlockEntity mirror, BlockHitResult aim) {
        BlockPos pos = mirror.getBlockPos();
        BlockPos targetPos = aim.getBlockPos();
        BlockState targetState = level.getBlockState(targetPos);
        CoordinateTransform frame = SubLevelBridge.createLogicalTransform(level, Vec3.atCenterOf(targetPos));
        boolean mounted = frame.inSubLevel();
        if (mounted && !(targetState.getBlock() instanceof PhotothermalChamberBlock)) {
            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.UNSUPPORTED);
        }

        Vec3 incoming = null;
        Vec3 origin = null;
        StraightLaserBeam selected = null;
        for (StraightLaserBeam beam : StraightLaserRuntime.hitting(level, pos)) {
            Vec3 start = beam.start();
            Vec3 direction = beam.direction();
            StraightLaserHit hit = beam.hit();
            while (true) {
                if (pos.equals(hit.obstacle()) && hit.reason() == Stop.BLOCK) {
                    if (incoming != null && incoming.distanceToSqr(direction) > DIRECTION_TOLERANCE_SQUARED) {
                        return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.MULTIPLE_INPUTS);
                    }

                    if (selected == null || beam.fluxLm() > selected.fluxLm() || beam.fluxLm() == selected.fluxLm() && beam.emitter().compareTo(selected.emitter()) < 0) {
                        selected = beam;
                        origin = start;
                        incoming = direction;
                    }
                }

                Leg leg = hit.outgoing();
                if (leg == null) {
                    break;
                }

                start = hit.center();
                if (leg instanceof Reflection reflection) {
                    direction = heading(start, reflection);
                }
                hit = leg.end();
            }
        }
        if (selected == null || !(level.getBlockEntity(selected.emitter()) instanceof LaserEmitterBlockEntity source)) {
            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.NO_INPUT);
        }

        Vec3 localTarget = aim.getLocation();
        Vec3 target = frame.transformPosition(localTarget);
        Quaternionf rotation = AmethystMirrorReflectionGeometry.solve(mirror.getStoredRotation(), Vec3.atCenterOf(pos), origin, incoming, target);
        if (rotation == null) {
            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.NO_SOLUTION);
        }

        Vec3 start = selected.start();
        double remaining = source.getBeamRange();
        StraightLaserHit path = mirror.traceAim(rotation, source, level);
        StraightLaserHit hit = path;
        int section = 0;
        while (true) {
            remaining -= hit.distance();
            Leg leg = hit.outgoing();
            if (pos.equals(hit.obstacle()) && hit.reason() == Stop.BLOCK) {
                if (!(leg instanceof Reflection reflected)) {
                    return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.MIRROR_FRAME);
                }

                Vec3 turn = hit.center();
                Vec3 direction = heading(turn, reflected);
                double distance = target.subtract(turn).dot(direction);
                if (distance > remaining + POINT_TOLERANCE) {
                    return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.BEAM_RANGE);
                }

                int segment = section + 1;
                StraightLaserHit end = reflected.end();
                Stop targetStop = mounted ? Stop.MOVING_BLOCK : Stop.BLOCK;
                Fold fold = reflected.fold();
                BeamWidthProfile profile = fold == null ? BeamWidthProfile.ONE_PIXEL : fold.profile();
                Vec3 segmentStart = turn;
                PhotothermalChamberPort requested = PhotothermalChamberPort.facing(aim.getDirection());
                while (true) {
                    end = receiver(path, segment, end, targetStop, targetPos, requested);
                    if (end.reason() == targetStop && targetPos.equals(end.obstacle())) {
                        break;
                    }

                    Transmission transmission = end.transmission();
                    if (transmission == null) {
                        break;
                    }

                    segmentStart = end.center();
                    profile = transmission.profile();
                    end = transmission.end();
                    segment++;
                }
                if (target.subtract(segmentStart).dot(direction) > 0 && end.reason() == targetStop && targetPos.equals(end.obstacle())) {
                    Vec3 beyond = turn.add(direction.scale(distance + POINT_TOLERANCE));
                    Vec3 normal = frame.transformNormal(Vec3.atLowerCornerOf(aim.getDirection().getNormal())).normalize();
                    if (level.getBlockEntity(targetPos) instanceof AmethystMirrorBlockEntity nextMirror) {
                        if (nextMirror.opticalGeometry().isReflectivePoint(target.subtract(Vec3.atCenterOf(targetPos))) && end.reflection() == null) {
                            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.MIRROR_FRAME);
                        }
                    }
                    else if (end.transmission() == null || !(targetState.getBlock() instanceof AmethystLensBlock)) {
                        Vec3 across = reflected.transverse();
                        double reach = profile.widthAt(end.distance()) * (Math.abs(normal.dot(across)) + Math.abs(normal.dot(direction.cross(across)))) / 2;
                        if (Math.abs(normal.dot(target.subtract(end.center()))) > reach + POINT_TOLERANCE) {
                            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.BLOCKED);
                        }
                    }

                    if (targetState.getBlock() instanceof PhotothermalChamberBlock && requested != null && requested.illuminatedArea(targetPos, localTarget, POINT_TOLERANCE) > 0) {
                        double incidence = direction.dot(normal);
                        if (end.port() != requested || incidence >= 0) {
                            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.BLOCKED);
                        }

                        double depth = target.subtract(segmentStart).dot(normal) / incidence;
                        Vec3 contact = segmentStart.add(direction.scale(depth));
                        if (depth <= 0 || contact.distanceToSqr(target) > POINT_TOLERANCE * POINT_TOLERANCE) {
                            return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.BLOCKED);
                        }

                        beyond = target.add(direction.scale(POINT_TOLERANCE));
                    }

                    VoxelShape shape = new AmethystMirrorAimRay(player).getBlockShape(targetState, level, targetPos);
                    BlockHitResult center = shape.clip(frame.inverseTransformPosition(segmentStart), frame.inverseTransformPosition(beyond), targetPos);
                    boolean crystalEdge = !end.crystal().isEmpty() && direction.dot(Vec3.atLowerCornerOf(aim.getDirection().getNormal())) < 0;
                    if (center != null && (center.getDirection() == aim.getDirection() || crystalEdge) && frame.transformPosition(center.getLocation()).distanceToSqr(target) <= POINT_TOLERANCE * POINT_TOLERANCE) {
                        return new AmethystMirrorAimResult(AmethystMirrorAimStatus.READY, rotation, start, turn, target);
                    }
                }
            }

            if (leg == null) {
                return AmethystMirrorAimResult.failure(AmethystMirrorAimStatus.BLOCKED);
            }

            start = hit.center();
            hit = leg.end();
            section++;
        }
    }

    private static StraightLaserHit receiver(StraightLaserHit path, int segment, StraightLaserHit end, Stop reason, BlockPos pos, @Nullable PhotothermalChamberPort port) {
        for (Reception reception : path.receptions()) {
            StraightLaserHit hit = reception.hit();
            if (reception.section() == segment && hit.reason() == reason && pos.equals(hit.obstacle()) && (hit.port() == null || hit.port() == port)) {
                return hit;
            }
        }
        return end;
    }

    private static Vec3 heading(Vec3 start, Reflection reflection) {
        Fold fold = reflection.fold();
        if (fold != null) {
            return fold.direction();
        }

        return reflection.end().center().subtract(start).normalize();
    }
}
