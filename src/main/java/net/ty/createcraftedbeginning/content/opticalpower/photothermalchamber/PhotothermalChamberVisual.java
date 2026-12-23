package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.instance.Instancer;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Direction;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PhotothermalChamberVisual extends AbstractBlockEntityVisual<PhotothermalChamberBlockEntity> implements SimpleDynamicVisual {
    private final TransformedInstance[] ports = new TransformedInstance[PhotothermalChamberPort.getPorts().size()];
    private int illuminatedPorts;
    private Direction facing;

    public PhotothermalChamberVisual(VisualizationContext context, PhotothermalChamberBlockEntity chamber, float partialTick) {
        super(context, chamber, partialTick);
        facing = blockState.getValue(PhotothermalChamberBlock.FACING);
        refreshPorts();
    }

    @Override
    public void beginFrame(Context context) {
        refreshPorts();
    }

    @Override
    public void updateLight(float partialTick) {
        int light = computePackedLight();
        for (PhotothermalChamberPort port : PhotothermalChamberPort.getPorts()) {
            if ((illuminatedPorts & port.getMask()) != 0) {
                continue;
            }

            ports[port.ordinal()].light(light).setChanged();
        }
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        for (TransformedInstance instance : ports) {
            consumer.accept(instance);
        }
    }

    @Override
    protected void _delete() {
        for (TransformedInstance instance : ports) {
            instance.delete();
        }
    }

    private void refreshPorts() {
        Direction currentFacing = blockEntity.getBlockState().getValue(PhotothermalChamberBlock.FACING);
        int mask = 0;
        for (PhotothermalChamberPort port : PhotothermalChamberPort.getPorts()) {
            boolean illuminated = blockEntity.isPortIlluminated(port);
            int bit = port.getMask();
            if (illuminated) {
                mask |= bit;
            }
            int index = port.ordinal();
            TransformedInstance instance = ports[index];
            boolean rotated = port == PhotothermalChamberPort.DOWN && currentFacing != facing;
            if (instance != null && !rotated && ((mask ^ illuminatedPorts) & bit) == 0) {
                continue;
            }

            PartialModel model = PhotothermalChamberRenderer.getPortModel(port, illuminated);
            Instancer<TransformedInstance> instancer = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(model));
            if (instance == null) {
                instance = instancer.createInstance();
                ports[index] = instance;
            }
            else {
                instancer.stealInstance(instance);
            }
            PhotothermalChamberRenderer.posePort(instance.setIdentityTransform().translate(visualPos), port, currentFacing, illuminated);
            instance.light(illuminated ? LightTexture.FULL_BRIGHT : computePackedLight()).setChanged();
        }
        illuminatedPorts = mask;
        facing = currentFacing;
    }
}
