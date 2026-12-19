package net.ty.createcraftedbeginning.ponder.scenes;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity.Phase;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerScenes {
    private static final String COMPOUND_KEY_HELD_ITEM = "HeldItem";

    private MagmaCubeBurnerScenes() {
    }

    public static void feeding(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("magma_cube_burner_feeding", "Feeding Magma Cube Burners");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos basePos = util.grid().at(3, 1, 3);
        BlockPos burnerPos = basePos.above();
        BlockPos deployerPos = basePos.east(2);
        BlockPos deployerMotorPos = deployerPos.north();
        BlockPos armPos = basePos.north().west(2);
        BlockPos armCogPos = basePos.north(2).west(3);
        BlockPos armMotorPos = armCogPos.above();
        BlockPos depotPos = basePos.south().west(2);
        BlockPos pipePos = basePos.south();
        BlockPos pumpPos = basePos.south(2);
        BlockPos tankPos = basePos.south(3);
        BlockPos tankTopPos = tankPos.above();
        BlockPos cogPos = pumpPos.east();
        BlockPos motorPos = tankPos.east();

        Selection baseSelection = util.select().position(basePos);
        Selection burnerSelection = util.select().position(burnerPos);
        Selection deployerSelection = util.select().position(deployerPos);
        Selection deployerMotorSelection = util.select().position(deployerMotorPos);
        Selection armSelection = util.select().position(armPos);
        Selection armPowerSelection = util.select().fromTo(armCogPos, armMotorPos);
        Selection depotSelection = util.select().position(depotPos);
        Selection pipeSelection = util.select().fromTo(pipePos, pumpPos);
        Selection tankSelection = util.select().fromTo(tankPos, tankTopPos);
        Selection cogSelection = util.select().fromTo(cogPos, motorPos);
        Selection pumpSelection = util.select().position(pumpPos);

        Vec3 baseVec = util.vector().centerOf(basePos);
        Vec3 burnerTop = util.vector().topOf(basePos).add(0, 0.25, 0);
        Vec3 lift = util.vector().centerOf(burnerPos).subtract(baseVec);
        Vec3 initialOffset = lift.scale(-1);
        Vec3 depotVec = util.vector().centerOf(depotPos);
        Vec3 pumpVec = util.vector().centerOf(pumpPos);

        AABB burnerArea = new AABB(baseVec, baseVec);
        AABB intakeArea = new AABB(baseVec, baseVec);
        AABB fluidPathArea = new AABB(pumpVec, pumpVec);

        Object burnerObject = new Object();
        Object intakeObject = new Object();
        Object fluidPathObject = new Object();

        float mediumSpeed = SpeedLevel.MEDIUM.getSpeedValue();

        ItemStack coalItem = new ItemStack(Items.COAL);
        ItemStack charcoalItem = new ItemStack(Items.CHARCOAL);
        ItemStack cakeItem = AllItems.BLAZE_CAKE.asStack();
        ItemStack lavaItem = new ItemStack(Items.LAVA_BUCKET);
        ItemStack bucketItem = new ItemStack(Items.BUCKET);
        BlockState verticalPipe = AllBlocks.FLUID_PIPE.getDefaultState();
        for (Direction direction : Iterate.directions) {
            verticalPipe = verticalPipe.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), direction.getAxis().isVertical());
        }

        scene.idle(20);
        scene.world().setBlock(burnerPos, CCBBlocks.MAGMA_CUBE_BURNER.getDefaultState(), false);
        ElementLink<WorldSectionElement> movingBurner = scene.world().showIndependentSection(burnerSelection, Direction.DOWN);
        scene.world().moveSection(movingBurner, initialOffset, 0);
        scene.world().modifyBlockEntity(burnerPos, MagmaCubeBurnerBlockEntity.class, burner -> {
            WorldSectionElement section = scene.getScene().resolve(movingBurner);
            if (section == null) {
                return;
            }

            burner.setPonderParticleOffset(section::getAnimatedOffset);
        });

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, burnerObject, burnerArea, 3);

        scene.idle(3);
        burnerArea = burnerArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, burnerObject, burnerArea, 60);
        scene.overlay().showText(60).text("An Unlit Magma Cube Burner cannot heat a Basin").colored(PonderPalette.RED).pointAt(baseVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.overlay().showText(60).text("Feed it fuel such as Coal to start Burning").colored(PonderPalette.GREEN).pointAt(baseVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(burnerTop, Pointing.DOWN, 60).rightClick().withItem(coalItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);

        scene.idle(73);
        scene.overlay().showText(60).text("Feed it a Blaze Cake to switch to the Blazing state").colored(PonderPalette.GREEN).pointAt(baseVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(burnerTop, Pointing.DOWN, 60).rightClick().withItem(cakeItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.SEETHING);

        scene.idle(73);
        scene.overlay().showText(60).text("When Blazing ends, it enters the Burning state for a while").colored(PonderPalette.GREEN).pointAt(baseVec).placeNearTarget().attachKeyFrame();

        scene.idle(20);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);

        scene.idle(60);
        scene.overlay().showText(60).text("When the fuel runs out, the Burner returns to its Unlit state").colored(PonderPalette.RED).pointAt(baseVec).placeNearTarget().attachKeyFrame();

        scene.idle(40);
        setHeat(scene, burnerPos, HeatLevel.SMOULDERING);

        scene.idle(40);
        scene.world().setBlock(armMotorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.DOWN), false);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, coalItem.copy());
        scene.world().showSection(armSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(armPowerSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(depotSelection, Direction.DOWN);

        scene.idle(12);
        scene.world().setKineticSpeed(armPowerSelection, -mediumSpeed / 2);
        scene.world().setKineticSpeed(armSelection, mediumSpeed);
        scene.effects().rotationSpeedIndicator(armPos);

        scene.idle(8);
        scene.world().instructArm(armPos, Phase.MOVE_TO_INPUT, ItemStack.EMPTY, 0);
        scene.overlay().showText(60).text("Mechanical Arms and Deployers can supply fuel automatically").colored(PonderPalette.BLUE).pointAt(depotVec).attachKeyFrame();

        scene.idle(40);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().instructArm(armPos, Phase.MOVE_TO_OUTPUT, coalItem.copy(), 0);

        scene.idle(40);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);
        scene.effects().indicateSuccess(basePos);
        scene.world().instructArm(armPos, Phase.SEARCH_INPUTS, ItemStack.EMPTY, -1);

        scene.idle(40);
        scene.world().modifyBlockEntityNBT(deployerSelection, DeployerBlockEntity.class, compoundTag -> compoundTag.put(COMPOUND_KEY_HELD_ITEM, charcoalItem.copy().saveOptional(scene.world().getHolderLookupProvider())));
        scene.world().setBlock(deployerMotorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH), false);
        scene.world().showSection(deployerSelection, Direction.WEST);

        scene.idle(3);
        scene.world().showSection(deployerMotorSelection, Direction.WEST);

        scene.idle(15);
        scene.world().setKineticSpeed(deployerMotorSelection, -mediumSpeed);
        scene.world().setKineticSpeed(deployerSelection, -mediumSpeed);
        scene.effects().rotationSpeedIndicator(deployerPos);

        scene.idle(5);
        scene.world().moveDeployer(deployerPos, 1, 20);

        scene.idle(21);
        scene.world().modifyBlockEntityNBT(deployerSelection, DeployerBlockEntity.class, compoundTag -> compoundTag.put(COMPOUND_KEY_HELD_ITEM, ItemStack.EMPTY.saveOptional(scene.world().getHolderLookupProvider())));
        scene.effects().indicateSuccess(basePos);
        scene.world().moveDeployer(deployerPos, -1, 20);

        scene.idle(21);
        scene.world().hideSection(deployerSelection, Direction.EAST);
        scene.world().hideSection(deployerMotorSelection, Direction.EAST);
        scene.world().hideSection(armSelection, Direction.WEST);
        scene.world().hideSection(armPowerSelection, Direction.WEST);
        scene.world().hideSection(depotSelection, Direction.WEST);

        scene.idle(20);
        setHeat(scene, burnerPos, HeatLevel.SMOULDERING);
        scene.overlay().showText(60).text("You can also feed the Burner a bucket of fuel directly").colored(PonderPalette.BLUE).pointAt(baseVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(burnerTop, Pointing.DOWN, 22).rightClick().withItem(lavaItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);

        scene.idle(23);
        scene.overlay().showControls(burnerTop, Pointing.DOWN, 30).withItem(bucketItem.copy());

        scene.idle(50);
        setHeat(scene, burnerPos, HeatLevel.SMOULDERING);

        scene.idle(6);
        scene.world().moveSection(movingBurner, lift, 10);

        scene.idle(10);
        scene.world().setBlock(basePos, AllBlocks.FLUID_TANK.getDefaultState(), false);
        scene.world().modifyBlockEntity(basePos, FluidTankBlockEntity.class, tank -> tank.getTankInventory().setFluid(new FluidStack(Fluids.LAVA, 6000)));
        scene.world().showSection(baseSelection, Direction.NORTH);

        scene.idle(24);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, intakeObject, intakeArea, 3);

        scene.idle(3);
        intakeArea = intakeArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, intakeObject, intakeArea, 60);
        scene.overlay().showText(60).text("The Burner draws fuel as needed from a Fluid Tank directly below it").colored(PonderPalette.BLUE).pointAt(baseVec).placeNearTarget().attachKeyFrame();

        scene.idle(7);
        drainBucket(scene, basePos);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);
        scene.effects().indicateSuccess(burnerPos);

        scene.idle(73);
        scene.world().hideSection(baseSelection, Direction.SOUTH);

        scene.idle(20);
        scene.world().setBlock(basePos, verticalPipe, false);
        scene.world().showSection(baseSelection, Direction.NORTH);

        scene.idle(3);
        scene.world().showSection(tankSelection, Direction.NORTH);

        scene.idle(3);
        scene.world().showSection(pipeSelection, Direction.EAST);

        scene.idle(3);
        scene.world().setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.NORTH), false);
        scene.world().showSection(cogSelection, Direction.WEST);

        scene.idle(12);
        scene.world().modifyBlock(basePos, state -> state.setValue(PipeBlock.DOWN, false).setValue(PipeBlock.SOUTH, true), false);

        scene.idle(3);
        scene.world().setKineticSpeed(cogSelection, mediumSpeed);
        scene.world().setKineticSpeed(pumpSelection, -mediumSpeed);
        scene.effects().rotationSpeedIndicator(pumpPos);

        scene.idle(5);
        scene.world().propagatePipeChange(pumpPos);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, fluidPathObject, fluidPathArea, 3);

        scene.idle(3);
        fluidPathArea = fluidPathArea.inflate(0.375);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, fluidPathObject, fluidPathArea, 3);

        scene.idle(3);
        fluidPathArea = fluidPathArea.expandTowards(0, 0, -2);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, fluidPathObject, fluidPathArea, 60);
        scene.overlay().showText(60).text("Pipes can only supply fuel through the bottom of the Burner").colored(PonderPalette.BLUE).pointAt(pumpVec).placeNearTarget().attachKeyFrame();

        scene.idle(15);
        drainBucket(scene, tankPos);
        setHeat(scene, burnerPos, HeatLevel.SEETHING);
        scene.effects().indicateSuccess(burnerPos);

        scene.idle(45);
        scene.markAsFinished();
    }

    public static void basin(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("magma_cube_burner_basin", "Heating Basins with Magma Cube Burners");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos burnerPos = util.grid().at(3, 1, 3);
        BlockPos basinPos = burnerPos.above();
        BlockPos machinePos = burnerPos.above(3);
        BlockPos cogPos = burnerPos.above(3).east();
        BlockPos motorPos = burnerPos.above(4).east();

        Selection burnerSelection = util.select().position(burnerPos);
        Selection basinSelection = util.select().position(basinPos);
        Selection machineSelection = util.select().position(machinePos);
        Selection cogSelection = util.select().fromTo(cogPos, motorPos);

        Vec3 burnerVec = util.vector().centerOf(burnerPos);
        Vec3 fuelVec = burnerVec.add(0.5, 0, -0.5);
        Vec3 basinVec = util.vector().centerOf(basinPos);
        Vec3 basinLeft = basinVec.add(0.5, 0, -0.5);
        Vec3 basinRight = basinVec.add(-0.5, 0, 0.5);

        AABB sourceArea = new AABB(burnerVec, burnerVec);

        Object sourceObject = new Object();

        float fastSpeed = SpeedLevel.FAST.getSpeedValue();

        ItemStack coalItem = new ItemStack(Items.COAL);
        ItemStack cakeItem = AllItems.BLAZE_CAKE.asStack();
        ItemStack copperItem = new ItemStack(Items.COPPER_INGOT);
        ItemStack zincItem = AllItems.ZINC_INGOT.asStack();
        ItemStack brassItems = new ItemStack(AllItems.BRASS_INGOT.get(), 2);

        scene.idle(20);
        scene.world().showSection(burnerSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(basinSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, sourceObject, sourceArea, 3);

        scene.idle(3);
        sourceArea = sourceArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, sourceObject, sourceArea, 3);

        scene.idle(3);
        sourceArea = sourceArea.expandTowards(0, 1, 0);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, sourceObject, sourceArea, 60);
        scene.overlay().showText(60).text("Place a Magma Cube Burner directly below the Basin").colored(PonderPalette.BLUE).pointAt(basinVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.overlay().showText(60).text("An Unlit Burner cannot heat the Basin").colored(PonderPalette.RED).pointAt(burnerVec).placeNearTarget().attachKeyFrame();

        scene.idle(80);
        scene.overlay().showText(60).text("The Burning state enables Heated recipes in the Basin").colored(PonderPalette.GREEN).pointAt(basinVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(fuelVec, Pointing.RIGHT, 60).rightClick().withItem(coalItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);

        scene.idle(73);
        scene.world().setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.DOWN), false);
        scene.world().showSection(machineSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(cogSelection, Direction.DOWN);

        scene.idle(15);
        scene.world().setKineticSpeed(cogSelection, fastSpeed);
        scene.world().setKineticSpeed(machineSelection, -fastSpeed);
        scene.effects().rotationSpeedIndicator(machinePos);

        scene.idle(5);
        scene.overlay().showText(60).text("For example, mix Copper and Zinc Ingots to make Brass").pointAt(basinVec).attachKeyFrame();
        scene.overlay().showControls(basinRight, Pointing.LEFT, 45).withItem(copperItem.copy());
        scene.overlay().showControls(basinLeft, Pointing.RIGHT, 45).withItem(zincItem.copy());

        scene.idle(7);
        scene.world().modifyBlockEntity(basinPos, BasinBlockEntity.class, basin -> {
            basin.inputInventory.setStackInSlot(0, copperItem.copy());
            basin.inputInventory.setStackInSlot(1, zincItem.copy());
        });
        scene.world().modifyBlockEntity(machinePos, MechanicalMixerBlockEntity.class, mixer -> {
            mixer.startProcessingBasin();
            mixer.processingTicks = 20;
        });

        scene.idle(45);
        scene.world().modifyBlockEntity(basinPos, BasinBlockEntity.class, basin -> {
            basin.clearContent();
            basin.inputInventory.setStackInSlot(0, brassItems.copy());
        });
        scene.overlay().showControls(basinLeft, Pointing.RIGHT, 40).withItem(brassItems.copy());
        scene.effects().indicateSuccess(basinPos);

        scene.idle(45);
        scene.world().modifyBlockEntity(basinPos, BasinBlockEntity.class, BasinBlockEntity::clearContent);
        scene.overlay().showText(60).text("For Superheated recipes, the Burner must be Blazing").colored(PonderPalette.GREEN).pointAt(burnerVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(fuelVec, Pointing.RIGHT, 60).rightClick().withItem(cakeItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.SEETHING);

        scene.idle(53);
        scene.markAsFinished();
    }

    public static void bulkProcessing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("magma_cube_burner_bulk_processing", "Bulk Smoking and Blasting with Magma Cube Burners");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos burnerPos = util.grid().at(3, 1, 3);
        BlockPos fanPos = burnerPos.west(2);
        BlockPos motorPos = burnerPos.west(3);
        BlockPos depotPos = burnerPos.east(2);

        Selection burnerSelection = util.select().position(burnerPos);
        Selection fanSelection = util.select().position(fanPos);
        Selection motorSelection = util.select().position(motorPos);
        Selection depotSelection = util.select().position(depotPos);
        Selection kineticSelection = util.select().fromTo(motorPos, fanPos);

        Vec3 burnerVec = util.vector().centerOf(burnerPos);
        Vec3 fuelVec = burnerVec.add(0, -0.375, 0);
        Vec3 depotVec = util.vector().topOf(depotPos);

        AABB airCurrentArea = new AABB(burnerVec, burnerVec);

        Object airCurrentObject = new Object();

        ItemStack beefItem = new ItemStack(Items.BEEF);
        ItemStack steakItem = new ItemStack(Items.COOKED_BEEF);
        ItemStack rawIronItem = new ItemStack(Items.RAW_IRON);
        ItemStack ironItem = new ItemStack(Items.IRON_INGOT);
        ItemStack sandItem = new ItemStack(Items.SAND);
        ItemStack glassItem = new ItemStack(Items.GLASS);
        ItemStack cakeItem = AllItems.BLAZE_CAKE.asStack();
        ItemStack coalItem = new ItemStack(Items.COAL);

        float fastSpeed = SpeedLevel.FAST.getSpeedValue();

        scene.idle(20);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, beefItem.copy());
        scene.world().showSection(depotSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(burnerSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(fanSelection, Direction.EAST);

        scene.idle(3);
        scene.world().setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.EAST), false);
        scene.world().showSection(motorSelection, Direction.EAST);

        scene.idle(15);
        scene.world().setKineticSpeed(kineticSelection, fastSpeed);
        scene.effects().rotationSpeedIndicator(fanPos);

        scene.idle(5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, airCurrentObject, airCurrentArea, 3);

        scene.idle(3);
        airCurrentArea = airCurrentArea.inflate(0.5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, airCurrentObject, airCurrentArea, 3);

        scene.idle(3);
        airCurrentArea = airCurrentArea.expandTowards(-1, 0, 0).expandTowards(2, 0, 0);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, airCurrentObject, airCurrentArea, 60);
        scene.overlay().showText(60).text("Direct the air current from an Encased Fan through the Magma Cube Burner").colored(PonderPalette.BLUE).pointAt(burnerVec).attachKeyFrame();

        scene.idle(80);
        scene.overlay().showText(60).text("Air passing through an Unlit Burner enables Bulk Smoking").colored(PonderPalette.GREEN).pointAt(depotVec).attachKeyFrame();
        scene.effects().emitParticles(depotVec, scene.effects().simpleParticleEmitter(ParticleTypes.SMOKE, Vec3.ZERO), 0.5f, 40);

        scene.idle(35);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, steakItem.copy());

        scene.idle(45);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, rawIronItem.copy());
        scene.overlay().showText(60).text("In the Burning state, the air current enables Bulk Blasting").colored(PonderPalette.GREEN).pointAt(depotVec).attachKeyFrame();
        scene.overlay().showControls(fuelVec, Pointing.UP, 60).rightClick().withItem(coalItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.KINDLED);

        scene.idle(12);
        scene.effects().emitParticles(depotVec, scene.effects().simpleParticleEmitter(ParticleTypes.FLAME, Vec3.ZERO), 0.5f, 40);

        scene.idle(35);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, ironItem.copy());

        scene.idle(35);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, sandItem.copy());
        scene.overlay().showText(60).text("Blazing also enables Bulk Blasting").colored(PonderPalette.GREEN).pointAt(depotVec).attachKeyFrame();
        scene.overlay().showControls(fuelVec, Pointing.UP, 60).rightClick().withItem(cakeItem.copy());

        scene.idle(7);
        setHeat(scene, burnerPos, HeatLevel.SEETHING);

        scene.idle(12);
        scene.effects().emitParticles(depotVec, scene.effects().simpleParticleEmitter(ParticleTypes.FLAME, Vec3.ZERO), 0.5f, 40);

        scene.idle(35);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, glassItem.copy());

        scene.idle(35);
        scene.markAsFinished();
    }

    private static void setHeat(CreateSceneBuilder scene, BlockPos burnerPos, HeatLevel heat) {
        scene.world().modifyBlock(burnerPos, state -> state.setValue(BlazeBurnerBlock.HEAT_LEVEL, heat), false);
        if (!heat.isAtLeast(HeatLevel.KINDLED)) {
            return;
        }

        scene.world().modifyBlockEntity(burnerPos, MagmaCubeBurnerBlockEntity.class, burner -> burner.spawnParticleBurst(heat));
    }

    private static void drainBucket(CreateSceneBuilder scene, BlockPos tankPos) {
        scene.world().modifyBlockEntity(tankPos, FluidTankBlockEntity.class, tank -> tank.getTankInventory().drain(FluidType.BUCKET_VOLUME, FluidAction.EXECUTE));
    }
}
