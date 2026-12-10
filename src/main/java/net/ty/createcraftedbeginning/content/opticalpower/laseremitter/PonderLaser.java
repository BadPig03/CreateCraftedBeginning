package net.ty.createcraftedbeginning.content.opticalpower.laseremitter;

import net.createmod.ponder.api.element.PonderElement;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedSceneElementBase;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.PonderBeamMesh;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PonderLaser extends AnimatedSceneElementBase {
    private static final double MAX_PONDER_FLUX_LM = 48;

    private final BlockPos pos;
    private final PonderBeamMesh mesh = new PonderBeamMesh();
    private double flux;
    private int lastTick = -1;
    private @Nullable StraightLaserBeam beam;

    private PonderLaser(BlockPos pos) {
        this.pos = pos;
        forceApplyFade(1);
    }

    static void setFlux(LaserEmitterBlockEntity emitter, double flux) {
        if (!(emitter.getLevel() instanceof PonderLevel world) || !emitter.isVirtual()) {
            return;
        }

        if (!Double.isFinite(flux)) {
            throw new IllegalArgumentException("Ponder luminous flux must be finite; got " + flux + " lm.");
        }

        PonderScene scene = world.scene;
        if (scene == null) {
            return;
        }

        BlockPos pos = emitter.getBlockPos();
        PonderLaser laser = null;
        for (PonderElement element : scene.getElements()) {
            if (element instanceof PonderLaser existing && existing.pos.equals(pos)) {
                laser = existing;
                break;
            }
        }
        if (laser == null) {
            if (flux <= 0) {
                return;
            }

            laser = new PonderLaser(pos);
            scene.addElement(laser);
        }
        laser.flux = Math.clamp(flux, 0, MAX_PONDER_FLUX_LM);
        laser.lastTick = -1;
    }

    @Override
    protected void renderLast(PonderLevel world, MultiBufferSource buffers, GuiGraphics graphics, float fade, float partialTick) {
        PonderScene scene = world.scene;
        if (scene == null || flux <= 0 || !(world.getBlockEntity(pos) instanceof LaserEmitterBlockEntity emitter)) {
            return;
        }

        int tick = scene.getCurrentTime();
        if (tick != lastTick) {
            lastTick = tick;
            Direction facing = emitter.getBlockState().getValue(LaserEmitterBlock.FACING);
            int range = emitter.getBeamRange();
            StraightLaserBeam current = StraightLaserBeam.forScene(world, pos, facing, range, flux);
            if (!current.equals(beam)) {
                mesh.update(current, world);
                beam = current;
            }
        }
        mesh.draw(graphics.pose().last(), buffers, pos, tick, partialTick);
    }
}
