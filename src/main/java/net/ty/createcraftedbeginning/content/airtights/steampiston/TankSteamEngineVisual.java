package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.simibubi.create.AllPartialModels;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineMotion.Linkage;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TankSteamEngineVisual extends AbstractBlockEntityVisual<TankSteamEngineBlockEntity> implements SimpleDynamicVisual {
    private final TransformedInstance piston;
    private final TransformedInstance rod;
    private final TransformedInstance connector;
    private final TransformedInstance pin;
    @Nullable
    private TankSteamEnginePose lastPose;

    public TankSteamEngineVisual(VisualizationContext context, TankSteamEngineBlockEntity engine, float partialTick) {
        super(context, engine, partialTick);
        piston = createPart(AllPartialModels.ENGINE_PISTON);
        rod = createPart(AllPartialModels.ENGINE_LINKAGE);
        connector = createPart(AllPartialModels.ENGINE_CONNECTOR);
        pin = createPart(CCBPartialModels.STEAM_ENGINE_CRANK_PIN);
        animate(TankSteamEnginePose.resolve(engine, level));
    }

    @Override
    public void beginFrame(Context context) {
        TankSteamEnginePose pose = TankSteamEnginePose.resolve(blockEntity, level);
        if (Objects.equals(lastPose, pose)) {
            return;
        }

        animate(pose);
    }

    @Override
    public void updateLight(float partialTick) {
        relight(piston, rod, connector, pin);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        if (lastPose == null) {
            return;
        }

        consumer.accept(piston);
        consumer.accept(rod);
        Linkage linkage = lastPose.linkage();
        if (linkage == Linkage.ROD_ONLY) {
            return;
        }

        consumer.accept(connector);
        if (linkage != Linkage.SHARED_CRANK) {
            return;
        }

        consumer.accept(pin);
    }

    @Override
    protected void _delete() {
        piston.delete();
        rod.delete();
        connector.delete();
        pin.delete();
    }

    private TransformedInstance createPart(PartialModel model) {
        return instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(model)).createInstance();
    }

    private TransformedInstance reset(TransformedInstance part) {
        return part.setIdentityTransform().translate(visualPos);
    }

    private void animate(@Nullable TankSteamEnginePose pose) {
        if (pose == null) {
            piston.setVisible(false);
            rod.setVisible(false);
            connector.setVisible(false);
            pin.setVisible(false);
            lastPose = null;
            return;
        }

        Linkage linkage = pose.linkage();
        boolean drivesCrank = linkage != Linkage.ROD_ONLY;
        boolean sharedCrank = linkage == Linkage.SHARED_CRANK;
        if (lastPose == null || lastPose.linkage() != linkage) {
            piston.setVisible(true);
            rod.setVisible(true);
            instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(pose.rodModel())).stealInstance(rod);
            connector.setVisible(drivesCrank);
            pin.setVisible(sharedCrank);
        }

        pose.apply(reset(piston), reset(rod), drivesCrank ? reset(connector) : null, sharedCrank ? reset(pin) : null);
        lastPose = pose;
        piston.setChanged();
        rod.setChanged();
        if (!drivesCrank) {
            return;
        }

        connector.setChanged();
        if (!sharedCrank) {
            return;
        }

        pin.setChanged();
    }
}
