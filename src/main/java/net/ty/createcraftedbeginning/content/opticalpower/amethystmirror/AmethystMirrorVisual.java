package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.transform.Translate;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystMirrorVisual extends AbstractBlockEntityVisual<AmethystMirrorBlockEntity> {
    private final TransformedInstance panel;

    public AmethystMirrorVisual(VisualizationContext context, AmethystMirrorBlockEntity mirror, float partialTick) {
        super(context, mirror, partialTick);
        panel = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.AMETHYST_MIRROR_PANEL)).createInstance();
        updateLight(partialTick);
        update(partialTick);
    }

    @Override
    public void update(float partialTick) {
        panel.setIdentityTransform().translate(getVisualPosition()).translate(Translate.CENTER).rotate(blockEntity.getRotation()).translateBack(Translate.CENTER).setChanged();
    }

    @Override
    public void updateLight(float partialTick) {
        relight(panel);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(panel);
    }

    @Override
    protected void _delete() {
        panel.delete();
    }
}
