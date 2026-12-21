package net.ty.createcraftedbeginning.ponder.scenes.end;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.end.endwarpgate.EndWarpGateBlock;
import net.ty.createcraftedbeginning.content.end.endwarpgate.EndWarpGateFrameBlock;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBParticleTypes;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class EndWarpGateScenes {
    private EndWarpGateScenes() {
    }

    public static void assembly(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("end_warp_gate_assembly", "Building an End Warp Gate");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.8f);
        scene.setSceneOffsetY(-1);

        BlockPos center = util.grid().at(4, 3, 5);
        BlockPos baseCorner = center.west(2).below(2);
        BlockPos corner = center.west(2).above(2);
        Selection floor = util.select().layer(0);
        Selection bottom = util.select().fromTo(baseCorner, center.east(2).below(2));
        Selection nearPost = util.select().fromTo(center.west(2).below(), center.west(2).above());
        Selection farPost = util.select().fromTo(center.east(2).below(), center.east(2).above());
        Selection last = util.select().position(corner);
        Selection opening = util.select().fromTo(center.west().below(), center.east().above());
        Selection top = util.select().fromTo(center.west().above(2), center.east(2).above(2)).add(opening);
        Selection frame = util.select().fromTo(baseCorner, center.east(2).above(2)).substract(opening);
        Vec3 baseVec = util.vector().topOf(baseCorner);
        Vec3 openingEdge = util.vector().blockSurface(center.west(), Direction.WEST);
        Vec3 cornerVec = util.vector().centerOf(corner);
        Vec3 centerVec = util.vector().centerOf(center);
        Vec3 throwVec = util.vector().centerOf(center.north(5).below());
        AABB cornerBox = new AABB(corner);
        AABB start = new AABB(centerVec, centerVec).inflate(0.08);
        AABB openingBox = new AABB(center).inflate(1, 1, 0);
        Object outline = new Object();
        Object cornerOutline = new Object();
        ItemStack pearl = new ItemStack(Items.ENDER_PEARL);
        BlockState casing = CCBBlocks.END_WARP_GATE_FRAME.getDefaultState();
        BlockState surface = CCBBlocks.END_WARP_GATE.getDefaultState().setValue(EndWarpGateBlock.AXIS, Axis.X);

        scene.showBasePlate();

        scene.idle(20);
        scene.overlay().showText(60).text("Build an upright frame with End Alloy Casings").pointAt(baseVec).placeNearTarget().attachKeyFrame();
        scene.world().showSection(bottom, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(nearPost, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(farPost, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(top, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("All four corners are required").colored(PonderPalette.RED).pointAt(cornerVec).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, cornerOutline, cornerBox, 57);

        scene.idle(60);
        scene.world().showSection(last, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("The opening must be 3 to 21 blocks wide and 3 to 21 blocks tall").pointAt(openingEdge).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, outline, start, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, outline, openingBox, 57);

        scene.idle(77);
        scene.overlay().showText(60).text("Throw an Ender Pearl through the opening").colored(PonderPalette.BLUE).pointAt(openingEdge).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(throwVec, Pointing.RIGHT, 24).withItem(pearl.copy());

        scene.idle(24);
        throwPearl(scene, throwVec, centerVec);
        scene.world().setBlock(center, surface, false);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, outline, start, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, outline, openingBox, 17);

        scene.idle(5);
        scene.world().setBlocks(opening, surface, false);

        scene.idle(38);
        scene.overlay().showText(60).text("End Warp Gates connect the Overworld and the End").colored(PonderPalette.GREEN).pointAt(openingEdge).placeNearTarget().attachKeyFrame();

        scene.idle(12);
        scene.world().setBlocks(floor, Blocks.END_STONE.defaultBlockState(), false);
        scene.world().setBlocks(frame, casing.setValue(EndWarpGateFrameBlock.GENERATED, true), false);

        scene.idle(48);
        scene.markAsFinished();
    }

    public static void pairing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("end_warp_gate_pairing", "Pairing End Warp Gates");
        scene.configureBasePlate(0, 0, 13);
        scene.removeShadow();
        scene.scaleSceneView(0.74f);
        scene.setSceneOffsetY(-1);

        BlockPos center = util.grid().at(10, 3, 2);
        BlockPos target = center.west(6).south(6);
        BlockPos corner = center.west(8).south(6).above(2);
        Selection source = util.select().fromTo(center.west(2).below(2), center.east(2).above(2));
        Selection opening = util.select().fromTo(center.west().below(), center.east().above());
        Selection destination = util.select().fromTo(center.west(8).south(4).below(2), center.west(4).south(8).above(3));
        Selection extraRow = util.select().fromTo(center.west(6).south(4).above(3), center.west(6).south(8).above(3));
        Selection lintel = util.select().fromTo(center.west(6).south(5).above(2), center.west(6).south(7).above(2));
        Selection manualOpening = util.select().fromTo(center.west(6).south(5).below(), center.west(6).south(7).above());
        Selection autoOpening = util.select().fromTo(center.west(7).south(6).below(), center.west(5).south(6).above());
        Selection autoFrame = util.select().fromTo(corner, center.west(4).south(6).below(2)).substract(autoOpening);
        Vec3 sourceVec = util.vector().centerOf(center);
        Vec3 targetVec = util.vector().centerOf(target);
        Vec3 targetEdge = util.vector().blockSurface(center.west(6).south(7), Direction.SOUTH);
        Vec3 throwVec = util.vector().centerOf(center.north(3).below());
        Vec3 cornerVec = util.vector().centerOf(corner);
        Vec3 release = util.vector().centerOf(center.west(8).south(5).above(2));
        Vec3 drop = release.subtract(cornerVec).scale(0.09).add(0, 0.1, 0);
        Vec3 targetBase = util.vector().topOf(center.west(6).south(6).below(3));
        AABB sourceAnchor = new AABB(center.below(2));
        AABB targetAnchor = new AABB(targetBase, targetBase).inflate(0.5, 0.05, 0.5);
        AABB sourceStart = new AABB(sourceVec, sourceVec).inflate(0.08);
        AABB targetStart = new AABB(targetVec, targetVec).inflate(0.08);
        AABB sourceBox = new AABB(center).inflate(1, 1, 0);
        AABB targetBox = new AABB(target).inflate(0, 1, 1);
        AABB tallBox = targetBox.expandTowards(0, 1, 0);
        AABB cornerBox = new AABB(corner);
        Object sourceOutline = new Object();
        Object targetOutline = new Object();
        ItemStack endStone = new ItemStack(Blocks.END_STONE);
        BlockState casing = CCBBlocks.END_WARP_GATE_FRAME.getDefaultState();
        BlockState surface = CCBBlocks.END_WARP_GATE.getDefaultState().setValue(EndWarpGateBlock.AXIS, Axis.X);
        BlockState air = Blocks.AIR.defaultBlockState();

        scene.showBasePlate();

        scene.idle(20);
        scene.world().showSection(source, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("One horizontal block in the Overworld corresponds to eight in the End").pointAt(targetBase).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, sourceOutline, sourceAnchor, 60);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, targetOutline, targetAnchor, 60);

        scene.idle(80);
        scene.overlay().showText(60).text("You can build a frame on the other side in advance").colored(PonderPalette.BLUE).pointAt(targetEdge).placeNearTarget().attachKeyFrame();
        scene.world().showSection(destination, Direction.DOWN);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, targetOutline, targetAnchor, 35);

        scene.idle(60);
        scene.overlay().showText(60).text("The openings must match in both width and height").colored(PonderPalette.RED).pointAt(targetEdge).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, sourceOutline, sourceStart, 3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, targetOutline, targetStart, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, sourceOutline, sourceBox, 57);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, targetOutline, tallBox, 57);

        scene.idle(60);
        scene.world().setBlocks(extraRow, air, true);
        scene.world().setBlocks(lintel, casing, false);

        scene.idle(17);
        scene.overlay().showText(60).text("The two frames can face different directions").colored(PonderPalette.GREEN).pointAt(targetEdge).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, sourceOutline, sourceStart, 3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, targetOutline, targetStart, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, sourceOutline, sourceBox, 37);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, targetOutline, targetBox, 37);

        scene.idle(27);
        throwPearl(scene, throwVec, sourceVec);
        scene.world().setBlocks(opening, surface, false);
        scene.world().setBlocks(manualOpening, surface.setValue(EndWarpGateBlock.AXIS, Axis.Z), false);

        scene.idle(40);
        scene.world().setBlocks(opening, air, false);
        scene.world().setBlocks(destination, air, false);

        scene.idle(20);
        scene.overlay().showText(60).text("If no matching frame is found, the gate tries to build one on the other side").pointAt(targetVec).attachKeyFrame();

        scene.idle(15);
        throwPearl(scene, throwVec, sourceVec);
        scene.world().setBlocks(opening, surface, false);
        scene.world().setBlocks(autoFrame, casing.setValue(EndWarpGateFrameBlock.GENERATED, true), false);
        scene.world().setBlocks(autoOpening, surface, false);

        scene.idle(55);
        scene.overlay().showText(60).text("Breaking an automatically generated casing drops only End Stone").colored(PonderPalette.RED).pointAt(cornerVec).attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, targetOutline, cornerBox, 25);

        scene.idle(25);
        scene.world().destroyBlock(corner);
        scene.world().setBlocks(autoOpening, air, false);
        scene.world().setBlocks(opening, air, false);
        scene.world().createItemEntity(cornerVec, drop, endStone.copy());

        scene.idle(7);
        scene.overlay().showControls(release, Pointing.DOWN, 28).withItem(endStone.copy());

        scene.idle(28);
        scene.markAsFinished();
    }

    public static void train(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("end_warp_gate_train", "Sending Trains Through End Warp Gates");
        scene.configureBasePlate(0, 0, 17);
        scene.removeShadow();
        scene.scaleSceneView(0.64f);
        scene.setSceneOffsetY(-1);

        BlockPos entrance = util.grid().at(13, 1, 6);
        BlockPos exit = entrance.west(7).south(7);
        BlockPos bogey = entrance.above().north(3);
        Selection gates = util.select().fromTo(entrance.west(3).south(), entrance.east(3).south().above(5)).add(util.select().fromTo(entrance.west(6).south(4), entrance.west(6).south(10).above(5)));
        Selection obstruction = util.select().position(exit);
        Selection approach = util.select().fromTo(entrance.north(6), entrance.north());
        Selection lastTrack = util.select().position(entrance);
        Selection departure = util.select().fromTo(entrance.west(13).south(7), entrance.west(8).south(7));
        Selection front = util.select().fromTo(entrance.north(2).above().west(), entrance.north(2).above(3).east());
        Selection middle = util.select().fromTo(entrance.north(3).above().west(), entrance.north(3).above(3).east());
        Selection rear = util.select().fromTo(entrance.north(4).above().west(), entrance.north(4).above(3).east());
        Vec3 entryVec = util.vector().centerOf(entrance);
        Vec3 exitVec = util.vector().centerOf(exit);
        Vec3 chestVec = util.vector().topOf(exit);
        Vec3 destinationVec = util.vector().centerOf(entrance.above(4).west(6).south(7));
        Vec3 frontVec = util.vector().centerOf(entrance.above().north(2));
        Vec3 bogeyVec = util.vector().centerOf(bogey);
        Vec3 rearVec = util.vector().centerOf(entrance.above().north(4));
        Vec3 inGate = util.vector().centerOf(entrance.above().south());
        Vec3 outGate = util.vector().centerOf(entrance.above().west(6).south(7));
        Vec3 across = outGate.subtract(inGate);
        Vec3 forward = exitVec.add(0, 1, 0).subtract(outGate);
        Vec3 drop = entryVec.add(0, 1, 0).subtract(inGate).scale(0.08).add(0, 0.12, 0);
        AABB entryBox = new AABB(entrance);
        AABB exitBox = new AABB(exit);
        Object entryOutline = new Object();
        Object exitOutline = new Object();
        ItemStack rail = new ItemStack(AllBlocks.TRACK.get());
        BlockState track = AllBlocks.TRACK.getDefaultState();

        scene.showBasePlate();

        scene.idle(20);
        scene.world().showSection(gates, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(obstruction, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Once the gate is active, lay straight tracks perpendicular to its face").colored(PonderPalette.BLUE).pointAt(entryVec).placeNearTarget().attachKeyFrame();
        scene.world().showSection(approach, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showControls(entryVec, Pointing.RIGHT, 25).rightClick().withItem(rail.copy());

        scene.idle(25);
        scene.world().showSection(lastTrack, Direction.DOWN);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, exitOutline, exitBox, 60);

        scene.idle(15);
        scene.overlay().showText(60).text("If the exit is blocked, the last track at the entrance drops as an item").colored(PonderPalette.RED).pointAt(chestVec).placeNearTarget().attachKeyFrame();

        scene.idle(10);
        scene.world().setBlock(entrance, Blocks.AIR.defaultBlockState(), false);
        ElementLink<EntityElement> droppedTrack = scene.world().createItemEntity(entryVec, drop, rail.copy());

        scene.idle(50);
        scene.world().modifyEntity(droppedTrack, Entity::discard);

        scene.idle(20);
        scene.overlay().showText(60).text("Clear the exit and place the entrance track again").colored(PonderPalette.BLUE).pointAt(entryVec).placeNearTarget().attachKeyFrame();
        scene.world().destroyBlock(exit);

        scene.idle(20);
        scene.overlay().showControls(entryVec, Pointing.RIGHT, 30).rightClick().withItem(rail.copy());

        scene.idle(30);
        scene.world().setBlock(entrance, track.setValue(TrackBlock.SHAPE, TrackShape.TS), false);
        scene.world().setBlock(exit, track.setValue(TrackBlock.SHAPE, TrackShape.TE), false);

        scene.idle(30);
        scene.overlay().showText(60).text("The tracks on both sides connect automatically").colored(PonderPalette.GREEN).pointAt(exitVec).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, entryOutline, entryBox, 56);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, exitOutline, exitBox, 56);

        scene.idle(60);
        scene.world().showSection(departure, Direction.DOWN);

        scene.idle(20);
        ElementLink<WorldSectionElement> engine = scene.world().showIndependentSection(front, Direction.DOWN);
        ElementLink<WorldSectionElement> wheels = scene.world().showIndependentSection(middle, Direction.DOWN);
        ElementLink<WorldSectionElement> cab = scene.world().showIndependentSection(rear, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Trains can now travel between dimensions").colored(PonderPalette.GREEN).pointAt(destinationVec).placeNearTarget().attachKeyFrame();

        scene.idle(10);
        scene.world().moveSection(engine, inGate.subtract(frontVec), 15);
        scene.world().moveSection(wheels, inGate.subtract(bogeyVec), 20);
        scene.world().moveSection(cab, inGate.subtract(rearVec), 25);
        scene.world().animateBogey(bogey, -8, 40);

        scene.idle(15);
        emerge(scene, engine, frontVec, across, forward.scale(5), 25);

        scene.idle(5);
        emerge(scene, wheels, bogeyVec, across, forward.scale(4), 20);

        scene.idle(5);
        emerge(scene, cab, rearVec, across, forward.scale(3), 15);

        scene.idle(25);
        scene.markAsFinished();
    }

    private static void throwPearl(CreateSceneBuilder scene, Vec3 start, Vec3 target) {
        Vec3 motion = target.subtract(start).scale(0.105);
        ElementLink<EntityElement> pearl = scene.world().createEntity(level -> {
            ThrownEnderpearl entity = new ThrownEnderpearl(EntityType.ENDER_PEARL, level);
            entity.setPos(start);
            entity.setNoGravity(true);
            entity.setDeltaMovement(motion);
            return entity;
        });

        scene.idle(10);
        scene.world().modifyEntity(pearl, Entity::discard);
        scene.effects().emitParticles(target, (level, x, y, z) -> level.addParticle(CCBParticleTypes.END_WARP_GATE_OPENING.getParticleOptions(), x, y, z, level.random.nextGaussian() * 0.6, level.random.nextGaussian() * 0.6, level.random.nextGaussian() * 0.6), 6, 6);
    }

    private static void emerge(CreateSceneBuilder scene, ElementLink<WorldSectionElement> section, Vec3 pivot, Vec3 across, Vec3 travel, int ticks) {
        scene.world().configureCenterOfRotation(section, pivot);
        scene.world().rotateSection(section, 0, -90, 0, 0);
        scene.world().moveSection(section, across, 0);
        scene.world().moveSection(section, travel, ticks);
    }
}
