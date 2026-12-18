package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.createmod.catnip.outliner.Outline;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.client.render.CCBRenderTypes;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.OreVisionUpgrade;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public final class DrillOreVisionRenderer extends Outline {
    private static final ResourceLocation KEY = CCBAPI.asResource("outliner/handheld_drill/ore_vision");
    private static final int COLOR = 0xC7A4FF;
    private static final int RADIUS = OreVisionUpgrade.RADIUS;
    private static @Nullable DrillOreVisionRenderer active;

    private final ClientLevel level;
    private final ItemStack sample;
    private final DrillOreVisionLines lines = new DrillOreVisionLines();
    private final DrillOreVisionScan scan;
    private final Vector3f start = new Vector3f();
    private BlockPos center = BlockPos.ZERO;

    private DrillOreVisionRenderer(ClientLevel level, ItemStack sample) {
        this.level = level;
        this.sample = sample;
        scan = new DrillOreVisionScan(level, sample, lines);
    }

    public static void blockChanged(BlockPos pos) {
        if (active == null) {
            return;
        }

        active.scan.blockChanged(pos);
    }

    static void chunkLoaded(ClientLevel level, ChunkPos pos) {
        if (active == null || active.level != level) {
            return;
        }

        active.scan.chunkLoaded(pos);
    }

    static void clientTick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (level == null || player == null || !OreVisionUpgrade.INSTANCE.canApply(player)) {
            clear();
            return;
        }

        ItemStack sample = AirtightHandheldDrillSettings.getFilterSample(player.getMainHandItem());
        if (active == null || active.level != level || !ItemStack.isSameItemSameComponents(active.sample, sample)) {
            clear();
            active = new DrillOreVisionRenderer(level, sample);
        }
        active.update(player.blockPosition());
    }

    static void clear() {
        if (active == null) {
            return;
        }

        Outliner.getInstance().remove(KEY);
        active = null;
    }

    @Override
    public void render(PoseStack poseStack, SuperRenderTypeBuffer buffer, Vec3 camera, float partialTicks) {
        float width = params.getLineWidth();
        if (width == 0 || lines.isEmpty()) {
            return;
        }

        int minX = center.getX() - RADIUS;
        int minY = center.getY() - RADIUS;
        int minZ = center.getZ() - RADIUS;
        CoordinateTransform transform = SubLevelBridge.createRenderTransform(level, Vec3.atCenterOf(center), partialTicks);
        poseStack.pushPose();
        if (transform.inSubLevel()) {
            Vec3 origin = new Vec3(minX, minY, minZ);
            Vec3 world = transform.transformPosition(origin);
            poseStack.translate(world.x - camera.x, world.y - camera.y, world.z - camera.z);
            poseStack.mulPose(AirtightHandheldDrillClusterOutline.createLinearTransformMatrix(transform, origin, world));
        }
        else {
            poseStack.translate(minX - camera.x, minY - camera.y, minZ - camera.z);
        }

        params.loadColor(colorTemp);
        Pose pose = poseStack.last();
        VertexConsumer consumer = buffer.getBuffer(CCBRenderTypes.ORE_VISION);
        lines.visit(minX, minY, minZ,
                (x, y, z, length) -> bufferCuboidLine(pose, consumer, start.set(x, y, z), Direction.EAST, length, width, colorTemp, LightTexture.FULL_BRIGHT, true),
                (x, y, z, length) -> bufferCuboidLine(pose, consumer, start.set(x, y, z), Direction.UP, length, width, colorTemp, LightTexture.FULL_BRIGHT, true),
                (x, y, z, length) -> bufferCuboidLine(pose, consumer, start.set(x, y, z), Direction.SOUTH, length, width, colorTemp, LightTexture.FULL_BRIGHT, true));
        poseStack.popPose();
    }

    private void update(BlockPos origin) {
        center = origin;
        scan.tick(origin);
        Outliner outliner = Outliner.getInstance();
        if (lines.isEmpty()) {
            outliner.remove(KEY);
            return;
        }

        if (outliner.getOutlines().containsKey(KEY)) {
            outliner.keep(KEY);
            return;
        }

        outliner.showOutline(KEY, this).colored(COLOR).lineWidth(0.04F);
    }
}
