package net.ty.createcraftedbeginning.content.andesite.bellows;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.Affine;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@SuppressWarnings("ConstantExpression")
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
enum BellowsPart {
    NORTH_PLATE(CCBPartialModels.BELLOWS_NORTH_PLATE, 0, 3, 1),
    SOUTH_PLATE(CCBPartialModels.BELLOWS_SOUTH_PLATE, 0, -3, 1),
    FOLDS(CCBPartialModels.BELLOWS_FOLDS, 0, 0, 0.62F),
    UPPER_THROAT(CCBPartialModels.BELLOWS_UPPER_THROAT, -0.25F, 0, 0.82F),
    LOWER_THROAT(CCBPartialModels.BELLOWS_LOWER_THROAT, -0.75F, 0, 0.92F),
    NOZZLE(CCBPartialModels.BELLOWS_NOZZLE, -0.75F, 0, 1);

    static final List<BellowsPart> PARTS = List.of(values());
    final PartialModel model;
    private final float offsetY;
    private final float offsetZ;
    private final float closedDepth;

    BellowsPart(PartialModel model, float pixelsY, float pixelsZ, float closedDepth) {
        this.model = model;
        offsetY = pixelsY / 16;
        offsetZ = pixelsZ / 16;
        this.closedDepth = closedDepth;
    }

    static float compression(float cycle) {
        return Mth.clamp(1 - Math.abs(cycle - BellowsStroke.EXHALE_END) / (BellowsStroke.EXHALE_END - BellowsStroke.EXHALE_START), 0, 1);
    }

    static float filterHeight(float compression) {
        return -4.0F / 16 + NOZZLE.offsetY * compression;
    }

    <T extends Affine<T>> void pose(T transform, Direction facing, float compression) {
        transform.center().rotateYDegrees(180 - facing.toYRot()).translate(0, offsetY * compression, offsetZ * compression).scale(1, 1, Mth.lerp(compression, 1, closedDepth)).uncenter();
    }
}
