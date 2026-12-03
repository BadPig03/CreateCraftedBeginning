package net.ty.createcraftedbeginning.gas.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.outliner.AABBOutline;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.outliner.Outliner.OutlineEntry;
import net.createmod.catnip.render.BindableTexture;
import net.createmod.catnip.render.PonderRenderTypes;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.createmod.ponder.enums.PonderSpecialTextures;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;
import java.util.function.BooleanSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
public final class GasAreaOutline extends AABBOutline {
    private static final float LINE_WIDTH = 0.0625F;
    private static final int FLOW_HOLD_TICKS = 8;

    private final Slot slot;
    private final Level level;
    private final Vec3 sourceCenter;
    private final boolean anchored;
    private BooleanSupplier visible;
    private @Nullable LerpedFloat fadeBase;
    private boolean disableCull;
    private int ticksWithoutRefresh;

    private GasAreaOutline(Slot slot, AABB localBounds, BindableTexture faceTexture, boolean disableCull, BooleanSupplier visible) {
        super(localBounds);
        this.slot = slot;
        level = slot.level();
        this.visible = visible;
        this.disableCull = disableCull;
        BlockPos sourcePos = slot.sourcePos();
        sourceCenter = sourcePos.getCenter();
        anchored = SubLevelBridge.resolve(level, sourcePos).inSubLevel();
        params.withFaceTexture(faceTexture);
    }

    public static void show(Level level, BlockPos sourcePos, Optional<Direction> direction, AABB localBounds, int color, BindableTexture faceTexture, boolean disableCull, BooleanSupplier visible) {
        show(new Slot(level, sourcePos.immutable(), direction, false), localBounds, color, faceTexture, disableCull, visible, null);
    }

    @SubscribeEvent
    public static void onLevelUnload(Unload event) {
        if (!(event.getLevel() instanceof ClientLevel level)) {
            return;
        }

        Outliner outliner = Outliner.getInstance();
        for (Object key : outliner.getOutlines().keySet().stream().filter(key -> key instanceof Slot slot && slot.level() == level).toList()) {
            outliner.remove(key);
        }
    }

    static void show(Slot slot, AABB localBounds, int color, BindableTexture faceTexture, boolean disableCull, BooleanSupplier visible, @Nullable LerpedFloat fadeBase) {
        Outliner outliner = Outliner.getInstance();
        OutlineEntry entry = outliner.getOutlines().get(slot);
        GasAreaOutline outline;
        if (entry != null && entry.getOutline() instanceof GasAreaOutline existing) {
            outline = existing;
        }
        else {
            outline = new GasAreaOutline(slot, localBounds, faceTexture, disableCull, visible);
            outliner.showOutline(slot, outline);
        }

        outline.fadeBase = fadeBase;
        outline.refresh(localBounds, color, faceTexture, disableCull, visible);
        outliner.keep(slot);
    }

    @Override
    public void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.level != level || player == null || !GogglesItem.isWearingGoggles(player) || !visible.getAsBoolean()) {
            return;
        }

        if (++ticksWithoutRefresh > FLOW_HOLD_TICKS) {
            return;
        }

        Outliner.getInstance().keep(slot);
    }

    @SuppressWarnings("DataFlowIssue")
    @Override
    public void render(PoseStack poseStack, SuperRenderTypeBuffer buffer, Vec3 camera, float partialTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.level != level || player == null || !GogglesItem.isWearingGoggles(player) || !visible.getAsBoolean()) {
            return;
        }

        CoordinateTransform transform = SubLevelBridge.createRenderTransform(level, sourceCenter, partialTicks);
        if (anchored && !transform.inSubLevel()) {
            return;
        }

        Vec3 x = transform.transformNormal(new Vec3(1, 0, 0));
        Vec3 y = transform.transformNormal(new Vec3(0, 1, 0));
        Vec3 z = transform.transformNormal(new Vec3(0, 0, 1));
        Matrix4f basis = new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0, (float) z.x, (float) z.y, (float) z.z, 0, 0, 0, 0, 1);
        Vec3 localCamera = transform.inverseTransformPosition(camera).subtract(sourceCenter);
        poseStack.pushPose();
        try {
            poseStack.mulPose(basis);
            params.loadColor(colorTemp);
            float lineWidth = LINE_WIDTH;
            if (fadeBase != null) {
                float base = fadeBase.getValue(partialTicks);
                float scale = base * base * base;
                colorTemp.w *= scale;
                lineWidth *= scale;
            }

            AABB bounds = getBounds();
            boolean cameraInside = bounds.contains(localCamera);
            double inflate = cameraInside ? -0.0078125 : 0.0078125;
            AABB relativeBounds = bounds.move(localCamera.scale(-1));
            minPosTemp1.set((float) (relativeBounds.minX - inflate), (float) (relativeBounds.minY - inflate), (float) (relativeBounds.minZ - inflate));
            maxPosTemp1.set((float) (relativeBounds.maxX + inflate), (float) (relativeBounds.maxY + inflate), (float) (relativeBounds.maxZ + inflate));
            boolean cull = !cameraInside && !disableCull;
            renderBoxFaces(poseStack, buffer, cull, null, minPosTemp1, maxPosTemp1, colorTemp, LightTexture.FULL_BRIGHT);
            VertexConsumer consumer = buffer.getLateBuffer(PonderRenderTypes.outlineTranslucent(PonderSpecialTextures.BLANK.getLocation(), true));
            renderBoxEdges(poseStack, consumer, minPosTemp1, maxPosTemp1, lineWidth, colorTemp, LightTexture.FULL_BRIGHT, true);
        }
        finally {
            poseStack.popPose();
        }
    }

    private void refresh(AABB localBounds, int color, BindableTexture faceTexture, boolean disableCull, BooleanSupplier visible) {
        setBounds(localBounds);
        params.colored(color);
        params.withFaceTexture(faceTexture);
        this.visible = visible;
        this.disableCull = disableCull;
        ticksWithoutRefresh = 0;
    }

    record Slot(Level level, BlockPos sourcePos, Optional<Direction> direction, boolean openPipe) {}
}
