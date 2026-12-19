package net.ty.createcraftedbeginning.content.magmacubeburner.animation;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerMovement implements MovementBehaviour {
    private static final double STATIONARY_PARTICLE_SPEED_THRESHOLD = 0.015625;
    private static final String COMPOUND_KEY_CONDUCTOR = "Conductor";
    private static CameraEntityProvider cameraEntityProvider = context -> null;

    public static void setCameraEntityProvider(CameraEntityProvider provider) {
        cameraEntityProvider = provider;
    }

    private static LerpedFloat startHeadAngle(MovementContext context, float angle) {
        LerpedFloat headAngle = LerpedFloat.angular().startWithValue(angle);
        context.temporaryData = headAngle;
        return headAngle;
    }

    @SuppressWarnings("SuspiciousNameCombination")
    private static float getTargetAngle(MovementContext context, boolean movingDriver) {
        if (movingDriver && context.contraption.entity instanceof CarriageContraptionEntity carriage) {
            float angle = AngleHelper.deg(-Mth.atan2(context.relativeMotion.x, context.relativeMotion.z));
            if (carriage.getInitialOrientation().getAxis() != Axis.X) {
                return angle;
            }

            return angle + 180;
        }

        Entity cameraEntity = cameraEntityProvider.getCameraEntity(context);
        if (cameraEntity == null || cameraEntity.isInvisible() || context.position == null) {
            return 0;
        }

        Vec3 relativePosition = context.contraption.entity.reverseRotation(cameraEntity.position().subtract(context.position), 1);
        return AngleHelper.deg(-Mth.atan2(relativePosition.z, relativePosition.x)) - 90;
    }

    private static boolean shouldRenderHat(MovementContext context) {
        CompoundTag movementData = context.data;
        if (!movementData.contains(COMPOUND_KEY_CONDUCTOR)) {
            movementData.putBoolean(COMPOUND_KEY_CONDUCTOR, determineIfConducting(context));
        }

        return movementData.getBoolean(COMPOUND_KEY_CONDUCTOR) && context.contraption.entity instanceof CarriageContraptionEntity carriage && carriage.hasSchedule();
    }

    private static boolean determineIfConducting(MovementContext context) {
        if (!(context.contraption instanceof CarriageContraption carriageContraption)) {
            return false;
        }

        Direction assemblyDirection = carriageContraption.getAssemblyDirection();
        for (Direction controlDirection : Iterate.directionsInAxis(assemblyDirection.getAxis())) {
            if (!carriageContraption.inControl(context.localPos, controlDirection)) {
                continue;
            }

            return true;
        }

        return false;
    }

    @Override
    public void tick(MovementContext context) {
        Level level = context.world;
        Vec3 position = context.position;
        if (!level.isClientSide() || position == null) {
            return;
        }

        RandomSource random = level.getRandom();
        if (random.nextInt(3) == 0 && context.motion.length() < STATIONARY_PARTICLE_SPEED_THRESHOLD) {
            SimpleParticleType particle = switch (context.state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
                case SMOULDERING -> ParticleTypes.SMOKE;
                case SEETHING -> ParticleTypes.SOUL_FIRE_FLAME;
                default -> ParticleTypes.SMALL_FLAME;
            };
            Vec3 particlePos = position.add(VecHelper.offsetRandomly(Vec3.ZERO, random, 0.125f).multiply(1, 0, 1));
            level.addParticle(particle, particlePos.x, particlePos.y, particlePos.z, 0, 0, 0);
        }
        boolean movingDriver = shouldRenderHat(context) && !Mth.equal(context.relativeMotion.length(), 0);
        float targetAngle = getTargetAngle(context, movingDriver);
        LerpedFloat headAngle = context.temporaryData instanceof LerpedFloat angle ? angle : startHeadAngle(context, targetAngle);
        float currentAngle = headAngle.getValue();
        headAngle.chase(currentAngle + AngleHelper.getShortestAngleDiff(currentAngle, targetAngle), 0.5f, movingDriver ? Chaser.EXP : Chaser.exp(5));
        headAngle.tickChaser();
    }

    @Override
    public @Nullable ItemStack canBeDisabledVia(MovementContext context) {
        return null;
    }

    @Override
    public boolean disableBlockEntityRendering() {
        return true;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void renderInContraption(MovementContext context, VirtualRenderWorld renderWorld, ContraptionMatrices matrices, MultiBufferSource buffer) {
        boolean driver = shouldRenderHat(context);
        LerpedFloat headAngle;
        if (context.temporaryData instanceof LerpedFloat angle) {
            headAngle = angle;
        }
        else {
            boolean movingDriver = driver && !Mth.equal(context.relativeMotion.length(), 0);
            headAngle = startHeadAngle(context, getTargetAngle(context, movingDriver));
        }
        MagmaCubeBurnerRenderer.renderInContraption(context, matrices, buffer, headAngle, driver, renderWorld);
    }

    @FunctionalInterface
    public interface CameraEntityProvider {
        @Nullable Entity getCameraEntity(MovementContext context);
    }
}
