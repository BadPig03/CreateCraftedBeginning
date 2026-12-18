package net.ty.createcraftedbeginning.content.magmacubeburner.animation;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.model.BakedModelHelper;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.BakedModelBuilder;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.util.RendererReloadCache;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.resources.model.BakedModel;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import net.ty.createcraftedbeginning.content.magmacubeburner.animation.MagmaCubeBurnerPose.PartConsumer;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerVisual extends AbstractBlockEntityVisual<MagmaCubeBurnerBlockEntity> implements SimpleDynamicVisual, PartConsumer {
    private static final RendererReloadCache<PartialModel, Model> BLAZING = new RendererReloadCache<>(MagmaCubeBurnerVisual::bakeBlazing);

    private final TransformedInstance[] instances = new TransformedInstance[MagmaCubeBurnerPose.HAT + 1];
    private final PartialModel[] models = new PartialModel[instances.length];
    private int active;
    private float angle;
    private boolean blazing;

    public MagmaCubeBurnerVisual(VisualizationContext context, MagmaCubeBurnerBlockEntity burner, float partialTick) {
        super(context, burner, partialTick);
        animate(partialTick);
    }

    private static Model bakeBlazing(PartialModel part) {
        BakedModel retextured = BakedModelHelper.generateModel(part.get(), sprite -> CCBPartialModels.MAGMA_BLAZING.getTarget());
        return new BakedModelBuilder(retextured).build();
    }

    @Override
    public void beginFrame(Context context) {
        if (!isVisible(context.frustum()) || doDistanceLimitThisFrame(context)) {
            return;
        }

        animate(context.partialTick());
    }

    @SuppressWarnings("ConstantExpression")
    @Override
    public void draw(int index, PartialModel model, float y, float width, float height) {
        active |= 1 << index;
        TransformedInstance instance = instances[index];
        if (instance == null) {
            instance = instancerProvider().instancer(InstanceTypes.TRANSFORMED, resolveModel(index, model)).createInstance();
            instances[index] = instance;
            relight(instance);
        }
        else if (models[index] != model) {
            instancerProvider().instancer(InstanceTypes.TRANSFORMED, resolveModel(index, model)).stealInstance(instance);
        }

        models[index] = model;
        instance.setIdentityTransform().translate(getVisualPosition()).translate(0.5F, y, 0.5F).rotateY(angle).scale(width, height, width);
        if (index != MagmaCubeBurnerPose.HAT) {
            instance.translate(-0.5F, 0, -0.5F);
        }
        instance.setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(instances);
    }

    @Override
    public void collectCrumblingInstances(Consumer<@Nullable Instance> consumer) {
        for (TransformedInstance instance : instances) {
            if (instance == null) {
                continue;
            }

            consumer.accept(instance);
        }
    }

    @Override
    protected void _delete() {
        for (TransformedInstance instance : instances) {
            if (instance == null) {
                continue;
            }

            instance.delete();
        }
    }

    private Model resolveModel(int index, PartialModel model) {
        if (blazing && index < MagmaCubeBurnerPose.BODY_PARTS) {
            return BLAZING.get(model);
        }

        return Models.partial(model);
    }

    private void animate(float partialTick) {
        HeatLevel heat = blockEntity.getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL);
        float time = MagmaCubeBurnerPose.getAnimationTime(level, blockEntity.getBlockPos().hashCode());
        boolean nextBlazing = heat == HeatLevel.SEETHING;
        if (blazing != nextBlazing) {
            blazing = nextBlazing;
            Arrays.fill(models, 0, MagmaCubeBurnerPose.BODY_PARTS, null);
        }

        angle = blockEntity.getHeadAngle(partialTick);
        active = 0;
        MagmaCubeBurnerPose.animate(heat, time, blockEntity.hasGoggles(), blockEntity.isStockKeeper(), false, this);
        for (int i = 0; i < instances.length; i++) {
            if ((active & 1 << i) != 0 || instances[i] == null) {
                continue;
            }

            instances[i].delete();
            instances[i] = null;
            models[i] = null;
        }
    }
}
