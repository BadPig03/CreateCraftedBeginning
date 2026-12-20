package net.ty.createcraftedbeginning.ponder.scenes.breezes;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllFluids;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtightbasin.AirtightBasinBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeConnections;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlock.WindLevel;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlockEntity;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.chamberstates.InactiveChamberState;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BreezeChamberScenes {
    private static final String COMPOUND_KEY_HELD_ITEM = "HeldItem";

    public static void feeding(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("breeze_chamber_feeding", "Feeding Breeze Chambers");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos tankPos = util.grid().at(3, 1, 3);
        BlockPos chamberPos = tankPos.above();
        BlockPos pipePos = tankPos.above().north();
        BlockPos pumpPos = tankPos.above().north(2);
        BlockPos honeyPos = tankPos.above().north(3);
        BlockPos pumpCogPos = tankPos.above(2).north(2).east();
        BlockPos pumpMotorPos = tankPos.above(2).north().east();
        BlockPos deployerPos = tankPos.above().east(2);
        BlockPos deployerBottomPos = tankPos.east(2);
        BlockPos deployerMotorPos = tankPos.above().east(2).north();
        BlockPos armPos = tankPos.north().west(2);
        BlockPos armCogPos = tankPos.north(2).west(3);
        BlockPos armMotorPos = tankPos.above().north(2).west(3);
        BlockPos breadDepotPos = tankPos.south().west(2);
        BlockPos pufferFishDepotPos = tankPos.south(2);

        Selection chamberSelection = util.select().position(chamberPos);
        Selection tankSelection = util.select().position(tankPos);
        Selection supplySelection = util.select().fromTo(pipePos, honeyPos);
        Selection pumpSelection = util.select().position(pumpPos);
        Selection pumpPowerSelection = util.select().fromTo(pumpCogPos, pumpMotorPos);
        Selection deployerSelection = util.select().fromTo(deployerPos, deployerBottomPos);
        Selection deployerMotorSelection = util.select().position(deployerMotorPos);
        Selection armSelection = util.select().position(armPos);
        Selection armPowerSelection = util.select().fromTo(armCogPos, armMotorPos);
        Selection breadSelection = util.select().position(breadDepotPos);
        Selection pufferFishSelection = util.select().position(pufferFishDepotPos);

        Vec3 tankVec = util.vector().centerOf(tankPos);
        Vec3 chamberVec = util.vector().centerOf(chamberPos);
        Vec3 pipeVec = util.vector().centerOf(pipePos);
        Vec3 depotVec = util.vector().centerOf(breadDepotPos);
        Vec3 chamberInteractionVec = util.vector().topOf(chamberPos).subtract(0, 0.125, 0);

        AABB supportStartArea = new AABB(tankVec, tankVec).inflate(0.5);
        AABB supportArea = new AABB(tankVec, chamberVec);
        AABB supportOutlineArea = supportArea.inflate(0.5);

        Object supportObject = new Object();

        float mediumSpeed = SpeedLevel.MEDIUM.getSpeedValue();

        ItemStack breadItem = new ItemStack(Items.BREAD);
        ItemStack pufferFishItem = new ItemStack(Items.PUFFERFISH);
        ItemStack milkBucketItem = new ItemStack(Items.MILK_BUCKET);
        ItemStack beetrootSoupItem = new ItemStack(Items.BEETROOT_SOUP);
        ItemStack bowlItem = new ItemStack(Items.BOWL);

        scene.idle(20);
        scene.world().showSection(tankSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(chamberSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, supportObject, supportStartArea, 3);
        scene.overlay().showText(60).text("Airtight Tanks and Airtight Basins can both support a Breeze Chamber").colored(PonderPalette.RED).pointAt(tankVec).placeNearTarget().attachKeyFrame();

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, supportObject, supportOutlineArea, 57);

        scene.idle(77);
        scene.overlay().showText(60).text("Bread adds Wind Charge. A positive charge puts the Breeze into the Gale state").colored(PonderPalette.GREEN).pointAt(chamberVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(chamberInteractionVec, Pointing.DOWN, 60).rightClick().withItem(breadItem.copy());

        scene.idle(7);
        setWindLevel(scene, chamberPos, WindLevel.GALE);

        scene.idle(73);
        scene.overlay().showText(60).text("Wind Charge is consumed over time, returning the Breeze to Calm").colored(PonderPalette.RED).pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(40);
        setWindLevel(scene, chamberPos, WindLevel.CALM);

        scene.idle(40);
        scene.overlay().showText(60).text("Pufferfish reduce Wind Charge. A negative charge puts the Breeze into the Ill state").colored(PonderPalette.RED).pointAt(chamberVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(chamberInteractionVec, Pointing.DOWN, 60).rightClick().withItem(pufferFishItem.copy());

        scene.idle(7);
        setWindLevel(scene, chamberPos, WindLevel.ILL);

        scene.idle(73);
        scene.overlay().showText(60).text("Use a Milk Bucket or pump in enough Milk to clear the Ill state").colored(PonderPalette.GREEN).pointAt(chamberVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(chamberInteractionVec, Pointing.DOWN, 60).rightClick().withItem(milkBucketItem.copy());

        scene.idle(7);
        setWindLevel(scene, chamberPos, WindLevel.CALM);

        scene.idle(53);
        scene.world().setBlock(honeyPos, AllBlocks.FLUID_TANK.getDefaultState(), false);
        scene.world().modifyBlockEntity(honeyPos, FluidTankBlockEntity.class, tank -> tank.getTankInventory().setFluid(new FluidStack(AllFluids.HONEY.get().getSource(), 8000)));
        scene.world().setBlock(pumpPos, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.SOUTH), false);
        scene.world().setBlock(pipePos, AllBlocks.GLASS_FLUID_PIPE.getDefaultState().setValue(GlassFluidPipeBlock.AXIS, Axis.Z), false);
        scene.world().showSection(supplySelection, Direction.SOUTH);

        scene.idle(20);
        scene.world().setBlock(pumpCogPos, AllBlocks.LARGE_COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Axis.Z), false);
        scene.world().setBlock(pumpMotorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.NORTH), false);
        scene.world().showSection(pumpPowerSelection, Direction.DOWN);

        scene.idle(15);
        scene.world().setKineticSpeed(pumpPowerSelection, -mediumSpeed / 2);
        scene.world().setKineticSpeed(pumpSelection, mediumSpeed);
        scene.effects().rotationSpeedIndicator(pumpPos);

        scene.idle(5);
        scene.world().propagatePipeChange(pumpPos);
        scene.overlay().showText(60).text("Pump enough Honey into the chamber to add Wind Charge").colored(PonderPalette.INPUT).pointAt(pipeVec).placeNearTarget().attachKeyFrame();

        scene.idle(20);
        setWindLevel(scene, chamberPos, WindLevel.GALE);
        scene.effects().indicateSuccess(chamberPos);

        scene.idle(40);
        scene.world().hideSection(pumpPowerSelection, Direction.UP);
        scene.world().hideSection(supplySelection, Direction.NORTH);

        scene.idle(20);
        setWindLevel(scene, chamberPos, WindLevel.CALM);
        scene.world().setBlock(armMotorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.DOWN), false);
        scene.world().showSection(armSelection, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(armPowerSelection, Direction.DOWN);

        scene.idle(15);
        scene.world().setKineticSpeed(armPowerSelection, -mediumSpeed / 2);
        scene.world().setKineticSpeed(armSelection, mediumSpeed);
        scene.effects().rotationSpeedIndicator(armPos);

        scene.idle(5);
        scene.world().showSection(breadSelection, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(pufferFishSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Mechanical Arms and Deployers can automatically feed valid items").colored(PonderPalette.BLUE).pointAt(depotVec).attachKeyFrame();
        scene.world().instructArm(armPos, Phase.MOVE_TO_INPUT, ItemStack.EMPTY, 0);

        scene.idle(40);
        scene.world().removeItemsFromBelt(breadDepotPos);
        scene.world().instructArm(armPos, Phase.MOVE_TO_OUTPUT, breadItem.copy(), 0);

        scene.idle(40);
        setWindLevel(scene, chamberPos, WindLevel.GALE);
        scene.effects().indicateSuccess(chamberPos);
        scene.world().instructArm(armPos, Phase.SEARCH_INPUTS, ItemStack.EMPTY, -1);

        scene.idle(40);
        scene.world().modifyBlockEntityNBT(deployerSelection, DeployerBlockEntity.class, compoundTag -> compoundTag.put(COMPOUND_KEY_HELD_ITEM, beetrootSoupItem.copy().saveOptional(scene.world().getHolderLookupProvider())));
        scene.world().setBlock(deployerMotorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH), false);
        scene.world().showSection(deployerSelection, Direction.WEST);

        scene.idle(20);
        scene.world().showSection(deployerMotorSelection, Direction.WEST);

        scene.idle(15);
        scene.world().setKineticSpeed(deployerMotorSelection, -mediumSpeed);
        scene.world().setKineticSpeed(deployerSelection, -mediumSpeed);
        scene.effects().rotationSpeedIndicator(deployerPos);

        scene.idle(5);
        scene.world().moveDeployer(deployerPos, 1, 20);

        scene.idle(21);
        scene.world().modifyBlockEntityNBT(deployerSelection, DeployerBlockEntity.class, compoundTag -> compoundTag.put(COMPOUND_KEY_HELD_ITEM, bowlItem.copy().saveOptional(scene.world().getHolderLookupProvider())));
        scene.effects().indicateSuccess(chamberPos);
        scene.world().moveDeployer(deployerPos, -1, 20);

        scene.idle(20);
        scene.markAsFinished();
    }

    public static void processing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("breeze_chamber_processing", "Energizing and Dissipating Gases");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos tankPos = util.grid().at(3, 1, 3);
        BlockPos chamberPos = tankPos.above();
        BlockPos outputPipePos = tankPos.above().east();
        BlockPos outputPipeEndPos = tankPos.above().east(2);

        Selection tankSelection = util.select().position(tankPos);
        Selection chamberSelection = util.select().position(chamberPos);
        Selection outputPipeSelection = util.select().fromTo(outputPipePos, outputPipeEndPos);

        Vec3 tankVec = util.vector().centerOf(tankPos);
        Vec3 chamberVec = util.vector().centerOf(chamberPos);
        Vec3 outputPipeVec = util.vector().centerOf(outputPipeEndPos);

        AABB tankArea = new AABB(tankVec, tankVec);
        AABB chamberArea = new AABB(chamberVec, chamberVec);
        AABB processingPathStartArea = new AABB(tankVec, tankVec).inflate(0.5);
        AABB processingPathArea = new AABB(tankVec, tankVec);
        AABB outputPathArea = new AABB(chamberVec, chamberVec);

        Object tankObject = new Object();
        Object chamberObject = new Object();
        Object processingPathObject = new Object();
        Object outputPathObject = new Object();

        scene.idle(20);
        scene.world().showSection(tankSelection, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(chamberSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, tankObject, tankArea, 3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, chamberObject, chamberArea, 3);

        scene.idle(3);
        tankArea = tankArea.inflate(0.5);
        chamberArea = chamberArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, tankObject, tankArea, 60);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, chamberObject, chamberArea, 60);
        scene.overlay().showText(60).text("The Airtight Tank below supplies input gas; processed gas is buffered inside the Breeze Chamber").pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(74);
        setWindLevel(scene, chamberPos, WindLevel.GALE);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, processingPathObject, processingPathArea, 3);

        scene.idle(3);
        processingPathArea = processingPathArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, processingPathObject, processingPathArea, 3);

        scene.idle(3);
        processingPathArea = processingPathArea.expandTowards(0, 1, 0);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, processingPathObject, processingPathArea, 60);
        scene.overlay().showText(60).text("In Gale state, matching Energization recipes process gas drawn from the tank below").colored(PonderPalette.GREEN).pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        setWindLevel(scene, chamberPos, WindLevel.ILL);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, processingPathObject, processingPathStartArea, 3);
        scene.overlay().showText(60).text("In Ill state, the Breeze Chamber runs Dissipation recipes instead").colored(PonderPalette.BLUE).pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, processingPathObject, processingPathArea, 57);

        scene.idle(77);
        setWindLevel(scene, chamberPos, WindLevel.CALM);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, processingPathObject, processingPathStartArea, 3);
        scene.overlay().showText(60).text("Calm Breeze Chambers do not process gas").colored(PonderPalette.RED).pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, processingPathObject, processingPathArea, 57);

        scene.idle(77);
        setWindLevel(scene, chamberPos, WindLevel.GALE);
        scene.world().showSection(outputPipeSelection, Direction.WEST);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, outputPathObject, outputPathArea, 3);

        scene.idle(3);
        outputPathArea = outputPathArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, outputPathObject, outputPathArea, 3);

        scene.idle(3);
        outputPathArea = outputPathArea.expandTowards(2, 0, 0);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, outputPathObject, outputPathArea, 60);
        scene.overlay().showText(60).text("Processed gas can be extracted from the Breeze Chamber itself through an Airtight Pipe").colored(PonderPalette.OUTPUT).pointAt(outputPipeVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.world().hideSection(outputPipeSelection, Direction.EAST);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, chamberObject, chamberArea, 60);
        scene.overlay().showText(60).text("If its internal output buffer cannot accept more product, processing pauses until enough output is extracted").colored(PonderPalette.RED).pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(60);
        scene.markAsFinished();
    }

    public static void precipitation(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("airflow_precipitation", "Airflow Precipitation in an Airtight Basin");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(1.2f);
        scene.showBasePlate();

        BlockPos basinPos = util.grid().at(3, 1, 3);
        BlockPos chamberPos = basinPos.above();
        BlockPos pipePos = basinPos.east();
        BlockPos pipeEndPos = basinPos.east(2);

        Selection basinSelection = util.select().position(basinPos);
        Selection pipeSelection = util.select().fromTo(pipePos, pipeEndPos);
        Selection chamberSelection = util.select().position(chamberPos);

        Vec3 inletVec = util.vector().blockSurface(basinPos, Direction.EAST);
        Vec3 pipeVec = util.vector().topOf(pipeEndPos);
        Vec3 chargeVec = util.vector().topOf(basinPos).add(0, -0.1875, 0);
        Vec3 chamberVec = util.vector().centerOf(chamberPos);
        Vec3 feedVec = util.vector().topOf(chamberPos);
        Vec3 outletVec = util.vector().blockSurface(basinPos, Direction.WEST);
        Vec3 productVec = util.vector().blockSurface(basinPos, Direction.NORTH).add(0, -0.25, 0);

        GasStack naturalAir = new GasStack(CCBGases.NATURAL_AIR.get(), 500);
        ItemStack canister = new ItemStack(CCBItems.GAS_CANISTER.get());
        canister.set(CCBDataComponents.CANISTER_CONTAINER_CONTENTS, naturalAir.copy());
        ItemStack bread = new ItemStack(Items.BREAD);
        ItemStack clay = new ItemStack(Items.CLAY_BALL);

        scene.world().showSection(basinSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(pipeSelection, Direction.WEST);

        scene.idle(20);
        scene.overlay().showControls(pipeVec, Pointing.DOWN, 16).withItem(canister.copy());

        scene.idle(17);
        scene.world().modifyBlockEntity(basinPos, AirtightBasinBlockEntity.class, basin -> basin.findGasPortHandler().fill(naturalAir.copy(), GasAction.EXECUTE));

        scene.idle(5);
        scene.overlay().showText(60).text("Gas can enter an Airtight Basin from the side").colored(PonderPalette.INPUT).pointAt(inletVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.overlay().showText(60).text("The Wind Charge changes appearance with the gas in the basin").pointAt(chargeVec).placeNearTarget().attachKeyFrame();

        scene.idle(60);
        scene.world().showSection(chamberSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showControls(feedVec, Pointing.DOWN, 16).rightClick().withItem(bread.copy());

        scene.idle(6);
        setWindLevel(scene, chamberPos, WindLevel.GALE);

        scene.idle(17);
        scene.overlay().showText(60).text("Only a Breeze Chamber in Gale state can precipitate products from the gas below").colored(PonderPalette.GREEN).pointAt(chamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(23);
        scene.world().modifyBlockEntity(basinPos, AirtightBasinBlockEntity.class, basin -> {
            basin.findGasPortHandler().drain(naturalAir.copy(), GasAction.EXECUTE);
            basin.getOutputInventory().setStackInSlot(0, clay.copy());
        });
        scene.effects().indicateSuccess(basinPos);

        scene.idle(57);
        scene.overlay().showText(60).text("Without a side outlet, products stay in the basin").colored(PonderPalette.OUTPUT).pointAt(outletVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(productVec, Pointing.UP, 60).withItem(clay.copy());

        scene.idle(60);
        scene.markAsFinished();
    }

    public static void assemblyDriver(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("breeze_chamber_assembly_driver", "Supporting Airtight Assembly Drivers");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.9f);
        scene.showBasePlate();

        BlockPos smallTankBottomPos = util.grid().at(5, 1, 1);
        BlockPos smallTankTopPos = smallTankBottomPos.above(2);
        BlockPos smallChamberPos = smallTankBottomPos.above(3);
        BlockPos smallEnginePos = smallTankBottomPos.above().west();
        BlockPos smallInletPipePos = smallTankBottomPos.north();
        BlockPos largeTankBottomPos = smallTankBottomPos.west(2).south(2);
        BlockPos largeTankTopPos = smallTankBottomPos.above(3).west(4).south(4);
        BlockPos largeChamberLeftPos = smallTankBottomPos.above(4).west(2).south(2);
        BlockPos largeChamberRightPos = smallTankBottomPos.above(4).west(4).south(4);
        BlockPos largeEngineRightPos = smallTankBottomPos.above(3).west().south(2);
        BlockPos largeInletPipePos = smallTankBottomPos.west(5).south(3);

        Selection smallTankSelection = util.select().fromTo(smallTankBottomPos, smallTankTopPos);
        Selection smallChamberSelection = util.select().position(smallChamberPos);
        Selection smallEngineSelection = util.select().position(smallEnginePos);
        Selection smallInletPipeSelection = util.select().position(smallInletPipePos);
        Selection largeTankSelection = util.select().fromTo(largeTankBottomPos, largeTankTopPos);
        Selection largeChamberSelection = util.select().fromTo(largeChamberLeftPos, largeChamberRightPos);
        Selection largeEngineRightSelection = util.select().position(largeEngineRightPos);
        Selection largeSupplySelection = util.select().position(largeEngineRightPos).add(util.select().position(largeInletPipePos));

        Vec3 smallChamberVec = util.vector().centerOf(smallChamberPos);
        Vec3 smallTankVec = util.vector().centerOf(smallTankTopPos);
        Vec3 largeChamberVec = util.vector().centerOf(largeChamberLeftPos);

        AABB smallChamberArea = new AABB(smallChamberVec, smallChamberVec);
        AABB largeChamberArea = new AABB(largeChamberVec, util.vector().centerOf(largeChamberRightPos));

        Object smallChamberObject = new Object();
        Object largeChamberObject = new Object();

        float mediumSpeed = SpeedLevel.MEDIUM.getSpeedValue();

        scene.idle(20);
        scene.world().showSection(smallTankSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(smallChamberSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(smallEngineSelection, Direction.EAST);

        scene.idle(20);
        setWindLevel(scene, smallChamberPos, WindLevel.GALE);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, smallChamberObject, smallChamberArea, 3);

        scene.idle(3);
        smallChamberArea = smallChamberArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, smallChamberObject, smallChamberArea, 60);
        scene.overlay().showText(60).text("A Gale Breeze Chamber can provide Wind Charging to an Airtight Assembly Driver").colored(PonderPalette.GREEN).pointAt(smallChamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.world().setBlock(smallInletPipePos, AirtightPipeConnections.straight(CCBBlocks.AIRTIGHT_PIPE_BLOCK.getDefaultState(), Axis.Z), false);
        scene.world().showSection(smallInletPipeSelection, Direction.SOUTH);

        scene.idle(15);
        scene.world().setKineticSpeed(smallEngineSelection, mediumSpeed);
        scene.effects().rotationSpeedIndicator(smallEnginePos);

        scene.idle(25);
        scene.overlay().showText(60).text("While the Driver is active, the chamber stops normal gas processing and serves the Driver instead").colored(PonderPalette.RED).pointAt(smallTankVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, smallChamberObject, smallChamberArea, 60);
        scene.overlay().showText(60).text("Only Gale chambers contribute Wind Charging Level; Calm and Ill chambers contribute none").colored(PonderPalette.RED).pointAt(smallChamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(7);
        setWindLevel(scene, smallChamberPos, WindLevel.CALM);
        scene.world().setKineticSpeed(smallEngineSelection, 0);
        scene.effects().rotationSpeedIndicator(smallEnginePos);

        scene.idle(23);
        setWindLevel(scene, smallChamberPos, WindLevel.ILL);

        scene.idle(50);
        scene.world().showSection(largeTankSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(largeChamberSelection, Direction.DOWN);

        scene.idle(20);
        for (int i = 0; i <= 1; i++) {
            for (int j = 0; j <= 1; j++) {
                BlockPos chamberPos = smallTankBottomPos.above(4).south(2 + i * 2).west(2 + j * 2);
                setWindLevel(scene, chamberPos, WindLevel.GALE);
            }
        }
        scene.world().setBlock(largeInletPipePos, AirtightPipeConnections.straight(CCBBlocks.AIRTIGHT_PIPE_BLOCK.getDefaultState(), Axis.X), false);
        scene.world().showSection(largeSupplySelection, Direction.SOUTH);

        scene.idle(15);
        scene.world().setKineticSpeed(largeEngineRightSelection, mediumSpeed * 2);
        scene.effects().rotationSpeedIndicator(largeEngineRightPos);

        scene.idle(5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, largeChamberObject, largeChamberArea, 3);

        scene.idle(3);
        largeChamberArea = largeChamberArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, largeChamberObject, largeChamberArea, 60);
        scene.overlay().showText(60).text("Gale chambers stack their contributions; well-charged chambers contribute more").colored(PonderPalette.GREEN).pointAt(largeChamberVec).placeNearTarget().attachKeyFrame();

        scene.idle(60);
        scene.markAsFinished();
    }

    private static void setWindLevel(CreateSceneBuilder scene, BlockPos chamberPos, WindLevel windLevel) {
        scene.world().modifyBlock(chamberPos, state -> state.setValue(BreezeChamberBlock.WIND_LEVEL, windLevel), false);
        scene.world().modifyBlockEntity(chamberPos, BreezeChamberBlockEntity.class, chamber -> {
            switch (windLevel) {
                case GALE -> chamber.SwitchToGaleState();
                case ILL -> chamber.SwitchToIllState();
                case CALM -> chamber.setChamberState(new InactiveChamberState());
            }
        });
    }
}
