package net.ty.createcraftedbeginning.content.magmacubeburner.animation;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MagmaCubeBurnerPose {
    static final int BODY_PARTS = 9;
    static final int HAT = BODY_PARTS + 1;
    private static final int GOGGLES = BODY_PARTS;
    private static final int PHASE_OFFSETS = 73;
    private static final float PIXEL = 0.0625f;

    private MagmaCubeBurnerPose() {
    }

    static float getAnimationTime(Level level, int seed) {
        return AnimationTickHolder.getRenderTime(level) + seed % PHASE_OFFSETS;
    }

    static void animate(HeatLevel heat, float time, boolean goggles, boolean keeper, boolean driver, PartConsumer consumer) {
        boolean unlit = heat == HeatLevel.SMOULDERING;
        boolean blazing = heat == HeatLevel.SEETHING;
        boolean hat = keeper || driver;
        float period = blazing ? 10 : 24;
        if (unlit && !hat) {
            period = 68;
        }
        float phase = (time % period + period) % period / period;
        float top;
        float width = 1;
        if (unlit) {
            float lift = Mth.sin(Math.min(1, phase * (hat ? 1 : 4)) * Mth.PI);
            float jump = lift * (hat ? 1.5f : 0.8f);
            consumer.draw(0, CCBPartialModels.MAGMA_UNLIT, jump * PIXEL, 1, 1);
            top = 10 + jump;
            if (goggles) {
                consumer.draw(GOGGLES, CCBPartialModels.BREEZE_COOLER_GOGGLES_SMALL, (top - 3) * PIXEL, 1, 1);
            }
        }
        else {
            float lift = Mth.catmullrom(1 - Math.abs(2 * phase - 1), 1, 0, 1, 0);
            if (hat) {
                lift *= 0.6f;
            }

            float coreHeight = 1 + 1.8f * lift;
            float coreCenter = 7 + 2.5f * lift;
            consumer.draw(0, CCBPartialModels.MAGMA_CORE, (coreCenter - 7 * coreHeight) * PIXEL, 1, coreHeight);
            float gap = 0.7f * lift;
            width = 1 - 0.3f * lift;
            for (int i = 1; i < BODY_PARTS; i++) {
                consumer.draw(i, CCBPartialModels.MAGMA_LAYERS.get(i - 1), (BODY_PARTS - 1 - i) * gap * PIXEL, width, 1);
            }
            top = 11 + 7 * gap;
            if (goggles) {
                consumer.draw(GOGGLES, CCBPartialModels.BREEZE_COOLER_GOGGLES, (8 + 4.5f * gap) * PIXEL, width, 1);
            }
        }

        if (!hat) {
            return;
        }

        float hatHeight = unlit ? 0.72f : 0.82f * width;
        float hatWidth = driver || unlit ? hatHeight : 0.94f * width;
        float hatInset = driver ? 0.3f : 1.3f;
        consumer.draw(HAT, driver ? CCBPartialModels.BREEZE_TRAIN_HAT : CCBPartialModels.BREEZE_LOGISTICS_HAT, (top - hatInset) * PIXEL, hatWidth, hatHeight);
    }

    @FunctionalInterface
    interface PartConsumer {
        void draw(int index, PartialModel model, float y, float width, float height);
    }
}
