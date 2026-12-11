package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GuiLaserBeam {
    private final List<FoldedLaserMesh> sections;

    public GuiLaserBeam(BlockPos emitter, BlockPos cage) {
        Vec3 surface = Vec3.atCenterOf(cage).relative(Direction.UP, 0.5);
        double gap = emitter.getY() - surface.y;
        StraightLaserHit hit = new StraightLaserHit(gap, surface, Stop.BLOCK, cage);
        StraightLaserBeam beam = new StraightLaserBeam(emitter, Direction.DOWN, StraightLaserBeam.MAX_RANGE, 1, hit);
        sections = FoldedLaserColumn.split(beam, null, null).values().stream().map(column -> FoldedLaserMesh.of(emitter, column.faces(), column.runs())).toList();
    }

    public void draw(GuiGraphics graphics) {
        VertexConsumer vertices = graphics.bufferSource().getBuffer(BeamInk.BODY);
        for (FoldedLaserMesh section : sections) {
            section.drawScene(vertices, graphics.pose().last());
        }
        graphics.bufferSource().endBatch(BeamInk.BODY);
    }
}
