package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.SharedConstants;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureCageAnimation {
    private static final float DEATH_FALL_FRACTION = 0.7F;
    private static final float FRAME_CONTRACTED_TIME = 0.83333F;
    private static final Keyframe[] POSITION = {new Keyframe(0, 0, 0, 0), new Keyframe(0.16667F, 0, 0, 1), new Keyframe(0.375F, 1, 0, -1), new Keyframe(0.58333F, -1, 0, 0), new Keyframe(0.79167F, 0, -1, 1)};
    @SuppressWarnings("ConstantExpression")
    private static final Keyframe[] ROTATION = {new Keyframe(0, 0, 0, 0), new Keyframe(0.25F, 5.019F, 4.9809F, 0.4369F), new Keyframe(0.5F, -5, -10, 0), new Keyframe(0.75F, 7.4717F, -0.6518F, 4.9574F)};

    private AmethystCaptureCageAnimation() {
    }

    static float phase() {
        return AnimationTickHolder.getRenderTime() % SharedConstants.TICKS_PER_SECOND / SharedConstants.TICKS_PER_SECOND;
    }

    static float frameScale(float phase) {
        float contraction = phase / FRAME_CONTRACTED_TIME;
        if (phase > FRAME_CONTRACTED_TIME) {
            contraction = (1 - phase) / (1 - FRAME_CONTRACTED_TIME);
        }
        return Mth.catmullrom(contraction, 0.9F, 1, 0.9F, 1);
    }

    static void applyDeathPose(PoseStack poses, float progress) {
        float fall = Mth.clamp(progress / DEATH_FALL_FRACTION, 0, 1);
        fall = fall * fall * (3 - 2 * fall);
        poses.translate(0, 0.15F * -fall, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(90 * fall));
    }

    static void applyOccupantPose(PoseStack poses, float phase) {
        Vector3f value = new Vector3f();
        sample(POSITION, phase, value);
        poses.translate(value.x / 16, value.y / 16, value.z / 16);
        sample(ROTATION, phase, value);
        poses.mulPose(new Quaternionf().rotationZYX(value.z * Mth.DEG_TO_RAD, value.y * Mth.DEG_TO_RAD, value.x * Mth.DEG_TO_RAD));
    }

    private static void sample(Keyframe[] keys, float phase, Vector3f result) {
        int count = keys.length;
        int index = count - 1;
        while (phase < keys[index].time) {
            index--;
        }

        Keyframe previous = keys[(index + count - 1) % count];
        Keyframe start = keys[index];
        Keyframe end = keys[(index + 1) % count];
        Keyframe next = keys[(index + 2) % count];
        float endTime = index == count - 1 ? 1 : end.time;
        float fraction = (phase - start.time) / (endTime - start.time);
        result.set(Mth.catmullrom(fraction, previous.x, start.x, end.x, next.x), Mth.catmullrom(fraction, previous.y, start.y, end.y, next.y), Mth.catmullrom(fraction, previous.z, start.z, end.z, next.z));
    }

    private record Keyframe(float time, float x, float y, float z) {
    }
}
