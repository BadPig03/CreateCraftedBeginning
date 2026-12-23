package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.instance.InstancerProvider;
import dev.engine_room.flywheel.lib.instance.FlatLit;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshInstances {
    private final InstancerProvider provider;
    private final BlockPos position;
    @Nullable
    private Mesh mesh;
    private float lastHeight;
    private int lastColor;
    private int light;

    public FilterMeshInstances(InstancerProvider provider, BlockPos position) {
        this.provider = provider;
        this.position = position;
    }

    public void update(ItemStack filter, float height) {
        if (filter.isEmpty()) {
            delete();
            return;
        }

        int color = FilterMeshItem.getColor(filter);
        boolean created = mesh == null;
        if (created) {
            TransformedInstance frame = provider.instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.FILTER_MESH_FRAME)).createInstance();
            TransformedInstance inner = provider.instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.FILTER_MESH_INNER)).createInstance();
            mesh = new Mesh(frame, inner);
            FlatLit.relight(light, frame, inner);
        }
        if (created || lastHeight != height) {
            mesh.frame.setIdentityTransform().translate(position).translateY(height).setChanged();
            mesh.inner.setTransform(mesh.frame.pose).setChanged();
            lastHeight = height;
        }
        if (!created && color == lastColor) {
            return;
        }

        mesh.inner.color(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, 0xFF);
        mesh.inner.setChanged();
        lastColor = color;
    }

    public void updateLight(int packedLight) {
        light = packedLight;
        if (mesh == null) {
            return;
        }

        FlatLit.relight(light, mesh.frame, mesh.inner);
    }

    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        if (mesh == null) {
            return;
        }

        consumer.accept(mesh.frame);
        consumer.accept(mesh.inner);
    }

    public void delete() {
        if (mesh == null) {
            return;
        }

        mesh.frame.delete();
        mesh.inner.delete();
        mesh = null;
    }

    private record Mesh(TransformedInstance frame, TransformedInstance inner) {
    }
}
