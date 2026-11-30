package net.ty.createcraftedbeginning.ponder.scenes.gaspipes;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightManometerBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlockEntity;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightPressureReducingValveScenes {
    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("airtight_pressure_reducing_valve", "Limiting Outlet Pressure with an Airtight Pressure-Reducing Valve");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(1.3F);
        scene.showBasePlate();

        BlockPos valvePos = util.grid().at(3, 1, 3);
        BlockPos inletPos = valvePos.west(2);
        BlockPos pipePos = valvePos.west();
        BlockPos meterPos = valvePos.east();
        BlockPos outletPos = valvePos.east(2);

        Selection inlet = util.select().fromTo(inletPos, pipePos);
        Selection valve = util.select().position(valvePos);
        Selection outlet = util.select().fromTo(meterPos, outletPos);
        Vec3 valveFace = util.vector().blockSurface(valvePos, Direction.NORTH);
        Vec3 panel = util.vector().topOf(valvePos);
        Vec3 dial = util.vector().blockSurface(meterPos, Direction.NORTH);
        Vec3 farVent = util.vector().blockSurface(valvePos, Direction.SOUTH);
        long initialPressure = GasPressure.pascals(1);
        long outletLimit = GasPressure.pascals(4);
        long ventingPressure = GasPressure.pascals(3);
        long loweredLimit = GasPressure.pascals(2);

        scene.idle(20);
        scene.world().showSection(inlet, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(valve, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(outlet, Direction.DOWN);
        scene.world().modifyBlockEntity(meterPos, AirtightManometerBlockEntity.class, meter -> meter.setPreviewPressure(initialPressure, initialPressure));

        scene.idle(20);
        scene.overlay().showText(60).text("Gas can only pass through the valve in the direction of the arrow").pointAt(valveFace).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.overlay().showText(60).text("The valve relies on a pressure difference; it cannot boost pressure").pointAt(dial).placeNearTarget().attachKeyFrame();
        scene.world().modifyBlockEntity(meterPos, AirtightManometerBlockEntity.class, meter -> meter.setPreviewPressure(outletLimit, outletLimit));

        scene.idle(80);
        scene.overlay().showText(60).text("Hold right-click on the purple panel to set the outlet pressure limit").colored(PonderPalette.BLUE).pointAt(panel).placeNearTarget().attachKeyFrame();
        scene.overlay().showCenteredScrollInput(valvePos, Direction.UP, 60);
        scene.overlay().showControls(panel, Pointing.DOWN, 60).rightClick();

        scene.idle(55);
        scene.world().modifyBlockEntity(valvePos, AirtightPressureReducingValveBlockEntity.class, device -> device.setOutletSetPressurePa(loweredLimit));
        scene.effects().emitParticles(valveFace, scene.effects().simpleParticleEmitter(ParticleTypes.POOF, new Vec3(0, 0.015, -0.06)), 0.15F, 40);
        scene.effects().emitParticles(farVent, scene.effects().simpleParticleEmitter(ParticleTypes.POOF, new Vec3(0, 0.015, 0.06)), 0.15F, 40);
        scene.world().modifyBlockEntity(meterPos, AirtightManometerBlockEntity.class, meter -> meter.setPreviewPressure(ventingPressure, ventingPressure));

        scene.idle(25);
        scene.overlay().showText(60).text("The valve vents excess gas when outlet pressure exceeds both the limit and ambient pressure").pointAt(valveFace).placeNearTarget().attachKeyFrame();
        scene.world().modifyBlockEntity(meterPos, AirtightManometerBlockEntity.class, meter -> meter.setPreviewPressure(loweredLimit, loweredLimit));

        scene.idle(60);
        scene.markAsFinished();
    }
}
