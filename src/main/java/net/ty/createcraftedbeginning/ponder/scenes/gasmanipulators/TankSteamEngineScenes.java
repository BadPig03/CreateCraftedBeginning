package net.ty.createcraftedbeginning.ponder.scenes.gasmanipulators;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.CreativeFluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.CreativeFluidTankBlockEntity.CreativeSmartFluidTank;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtighttank.AirtightTankBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.boilersteamoutlet.BoilerSteamOutletBlock;
import net.ty.createcraftedbeginning.content.airtights.steampiston.SteamPowerCycle;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TankSteamEngineScenes {
    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("tank_steam_engine", "Mounting Steam Engines on Airtight Tanks");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos tankPos = util.grid().at(1, 2, 3);
        BlockPos basePos = tankPos.below();
        BlockPos enginePos = tankPos.north();
        BlockPos shaftPos = tankPos.north(3);
        BlockPos pipePos = tankPos.east();
        BlockPos outletPos = tankPos.east(2);
        BlockPos leverPos = tankPos.east(2).below();
        BlockPos burnerPos = tankPos.east(3).below();
        BlockPos burnerEndPos = tankPos.east(4).south().below();
        BlockPos boilerPos = tankPos.east(3);
        BlockPos boilerTopPos = tankPos.east(4).south().above();
        BlockPos pumpPos = tankPos.east(3).south(2);
        BlockPos cogPos = tankPos.east(4).south(2);
        BlockPos motorPos = tankPos.east(4).south(3);
        BlockPos waterPos = tankPos.east(3).south(3);

        Selection tankSelection = util.select().fromTo(basePos, tankPos);
        Selection engineSelection = util.select().position(enginePos);
        Selection burnerSelection = util.select().fromTo(burnerPos, burnerEndPos);
        Selection boilerSelection = util.select().fromTo(boilerPos, boilerTopPos);
        Selection waterSupplySelection = util.select().fromTo(pumpPos, motorPos);
        Selection pumpSelection = util.select().position(pumpPos);
        Selection driveSelection = util.select().fromTo(cogPos, motorPos);
        Selection leverSelection = util.select().position(leverPos);
        Selection outletSelection = util.select().position(outletPos);
        Selection pipeSelection = util.select().position(pipePos);
        Selection shaftSelection = util.select().fromTo(shaftPos.west(), shaftPos.east());

        Vec3 mountingFace = util.vector().blockSurface(tankPos, Direction.NORTH);
        Vec3 mountingTop = mountingFace.add(0, 0.5, 0);
        Vec3 tankVec = util.vector().centerOf(tankPos);
        Vec3 pipeVec = util.vector().blockSurface(pipePos, Direction.WEST);
        Vec3 engineVec = util.vector().centerOf(enginePos);
        Vec3 engineTop = util.vector().topOf(enginePos);
        Vec3 leverVec = util.vector().centerOf(leverPos).add(0, 0.125, 0);
        Vec3 outletVec = util.vector().centerOf(outletPos);

        AABB mountingArea = new AABB(mountingFace, mountingFace).inflate(0.4375, 0.4375, 0.0625);
        AABB outletArea = new AABB(outletPos);
        AABB pathStart = new AABB(outletVec, outletVec).inflate(0.5, 0.3125, 0.3125);
        AABB pipeArea = pathStart.expandTowards(-1, 0, 0);
        AABB pathArea = pathStart.expandTowards(-1.5, 0, 0);
        AABB tankStart = new AABB(tankPos);
        AABB tankArea = tankStart.expandTowards(0, -1, 0);
        AABB engineArea = new AABB(enginePos);
        AABB shaftArea = new AABB(shaftPos);

        Object mountingObject = new Object();
        Object pathObject = new Object();
        Object tankObject = new Object();
        Object engineObject = new Object();
        Object outletObject = new Object();
        Object shaftObject = new Object();

        ItemStack engineItem = new ItemStack(AllBlocks.STEAM_ENGINE.get());
        ItemStack shaftItem = new ItemStack(AllBlocks.SHAFT.get());
        FluidStack water = new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME);
        GasStack steam = new GasStack(CCBGases.STEAM.get(), 8L * SteamPowerCycle.GAS_UNITS);

        float shaftSpeed = -64;
        float pumpSpeed = 64;

        scene.idle(20);
        scene.world().showSection(tankSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Steam Engines can also be mounted on Airtight Tanks and Horizontal Airtight Tanks").colored(PonderPalette.GREEN).pointAt(mountingFace).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(mountingTop, Pointing.DOWN, 40).rightClick().withItem(engineItem.copy());
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, mountingObject, mountingArea, 40);

        scene.idle(7);
        scene.world().showSection(engineSelection, Direction.SOUTH);

        scene.idle(20);
        scene.world().modifyBlockEntity(waterPos, CreativeFluidTankBlockEntity.class, tank -> {
            if (!(tank.getTankInventory() instanceof CreativeSmartFluidTank inventory)) {
                return;
            }

            inventory.setContainedFluid(water.copy());
        });

        scene.idle(10);
        scene.world().showSection(burnerSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(boilerSelection, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(waterSupplySelection, Direction.DOWN);

        scene.idle(15);
        scene.world().setKineticSpeed(driveSelection, -pumpSpeed);
        scene.world().setKineticSpeed(pumpSelection, pumpSpeed);

        scene.idle(5);
        scene.overlay().showText(60).text("Use Airtight Pipes to carry Steam from a Boiler Steam Outlet to the tank").colored(PonderPalette.INPUT).pointAt(pipeVec).placeNearTarget().attachKeyFrame();
        scene.world().showSection(leverSelection, Direction.DOWN);

        scene.idle(3);
        scene.world().showSection(outletSelection, Direction.EAST);

        scene.idle(3);
        scene.world().showSection(pipeSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, pathObject, pathStart, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, pathObject, pipeArea, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, pathObject, pathArea, 28);
        scene.world().modifyBlockEntity(basePos, AirtightTankBlockEntity.class, tank -> tank.getTankInventory().tryReplaceContents(steam.copy()).requireAccepted());

        scene.idle(48);
        scene.overlay().showText(60).text("Right-click the Engine with a Shaft to create a kinetic output").colored(PonderPalette.BLUE).pointAt(engineVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(engineTop, Pointing.DOWN, 40).rightClick().withItem(shaftItem.copy());

        scene.idle(7);
        scene.world().showSection(shaftSelection, Direction.DOWN);

        scene.idle(20);
        scene.world().modifyBlock(shaftPos, state -> CCBBlocks.STEAM_DRIVE_SHAFT.get().withPropertiesOf(state), false);

        scene.idle(15);
        scene.world().setKineticSpeed(shaftSelection, shaftSpeed);
        scene.effects().rotationSpeedIndicator(shaftPos);

        scene.idle(5);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.OUTPUT, shaftObject, shaftArea, 13);

        scene.idle(33);
        scene.overlay().showText(60).text("The Engine consumes Steam stored in the tank without requiring a Breeze Chamber").pointAt(tankVec).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, tankObject, tankStart, 3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, engineObject, engineArea, 60);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, tankObject, tankArea, 57);

        scene.idle(77);
        scene.overlay().showText(60).text("Even when the supply is cut off, the remaining Steam can keep the Engine running").colored(PonderPalette.GREEN).pointAt(engineVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(leverVec, Pointing.RIGHT, 40).rightClick();

        scene.idle(7);
        scene.world().modifyBlock(leverPos, state -> state.setValue(LeverBlock.POWERED, true), false);
        scene.world().modifyBlock(outletPos, state -> state.setValue(BoilerSteamOutletBlock.POWERED, true), false);
        scene.effects().indicateRedstone(leverPos);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, outletObject, outletArea, 53);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, engineObject, engineArea, 53);

        scene.idle(73);
        scene.world().modifyBlockEntity(basePos, AirtightTankBlockEntity.class, tank -> tank.getTankInventory().tryReplaceContents(GasStack.EMPTY).requireAccepted());
        scene.world().setKineticSpeed(shaftSelection, 0);
        scene.overlay().showText(60).text("When there isn't enough Steam left in the tank, the Engine stops...").colored(PonderPalette.RED).pointAt(tankVec).placeNearTarget().attachKeyFrame();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, tankObject, tankStart, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, tankObject, tankArea, 57);

        scene.idle(50);
        scene.overlay().showControls(leverVec, Pointing.RIGHT, 27).rightClick();

        scene.idle(7);
        scene.world().modifyBlock(leverPos, state -> state.setValue(LeverBlock.POWERED, false), false);
        scene.world().modifyBlock(outletPos, state -> state.setValue(BoilerSteamOutletBlock.POWERED, false), false);
        scene.effects().indicateRedstone(leverPos);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, pathObject, pathStart, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, pathObject, pipeArea, 3);

        scene.idle(3);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.INPUT, pathObject, pathArea, 44);

        scene.idle(14);
        scene.overlay().showText(60).text("...and automatically restarts once enough Steam has accumulated in the tank").colored(PonderPalette.GREEN).pointAt(engineVec).placeNearTarget().attachKeyFrame();

        scene.idle(30);
        scene.world().modifyBlockEntity(basePos, AirtightTankBlockEntity.class, tank -> tank.getTankInventory().tryReplaceContents(steam.copy()).requireAccepted());
        scene.world().setKineticSpeed(shaftSelection, shaftSpeed);
        scene.effects().rotationSpeedIndicator(shaftPos);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, engineObject, engineArea, 30);

        scene.idle(30);
        scene.markAsFinished();
    }
}
