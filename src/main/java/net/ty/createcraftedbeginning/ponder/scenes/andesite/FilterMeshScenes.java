package net.ty.createcraftedbeginning.ponder.scenes.andesite;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsBlock;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsBlockEntity;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshScenes {
    public static void bellows(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("bellows_processing", "Reproducing Bulk Processing with a Bellows");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos depotPos = util.grid().at(3, 1, 3);
        BlockPos bellowsPos = depotPos.above(2);
        BlockPos motorPos = depotPos.above(2).east();
        Selection bellows = util.select().position(bellowsPos);
        Selection motor = util.select().position(motorPos);
        Selection drive = util.select().fromTo(bellowsPos, motorPos);
        Vec3 bellowsFace = util.vector().blockSurface(bellowsPos, Direction.WEST);
        Vec3 bellowsTop = util.vector().topOf(bellowsPos);
        Vec3 workpiece = util.vector().topOf(depotPos);
        ItemStack rawIron = new ItemStack(Items.RAW_IRON, 16);
        ItemStack ironIngots = new ItemStack(Items.IRON_INGOT, 16);

        ItemStack mesh = recordBlasting(scene, util, depotPos);
        scene.world().setBlock(bellowsPos, CCBBlocks.BELLOWS_BLOCK.getDefaultState().setValue(BellowsBlock.HORIZONTAL_FACING, Direction.EAST), false);
        scene.world().setBlock(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.WEST), false);
        scene.world().modifyBlockEntity(bellowsPos, BellowsBlockEntity.class, BellowsBlockEntity::markVirtual);

        scene.idle(20);
        scene.world().showSection(bellows, Direction.DOWN);

        scene.idle(20);
        scene.world().removeItemsFromBelt(depotPos);
        scene.overlay().showText(60).text("Right-click any face of the Bellows with the configured Filter Mesh to install it").colored(PonderPalette.BLUE).pointAt(bellowsFace).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(bellowsTop, Pointing.DOWN, 35).rightClick().withItem(mesh.copy());

        scene.idle(7);
        scene.world().modifyBlockEntity(bellowsPos, BellowsBlockEntity.class, entity -> entity.installFilter(mesh.copy()));

        scene.idle(73);
        scene.world().showSection(motor, Direction.WEST);

        scene.idle(15);
        scene.world().setKineticSpeed(drive, 64);
        scene.effects().rotationSpeedIndicator(bellowsPos);

        scene.idle(5);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, rawIron.copy());
        scene.world().modifyBlockEntity(bellowsPos, BellowsBlockEntity.class, entity -> entity.setProcessingPreview(true));
        scene.overlay().showText(60).text("The Bellows can then reproduce that Bulk Processing effect on compatible items below").colored(PonderPalette.GREEN).pointAt(workpiece).placeNearTarget().attachKeyFrame();

        scene.idle(30);
        scene.world().modifyBlockEntity(bellowsPos, BellowsBlockEntity.class, entity -> entity.setProcessingPreview(false));
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, ironIngots.copy());
        scene.effects().indicateSuccess(depotPos);

        scene.idle(50);
        scene.overlay().showText(60).text("When the Bellows are idle, right-click any face with an empty hand to retrieve the mesh").colored(PonderPalette.BLUE).pointAt(bellowsFace).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(bellowsTop, Pointing.DOWN, 25).rightClick();

        scene.idle(7);
        scene.world().modifyBlockEntity(bellowsPos, BellowsBlockEntity.class, BellowsBlockEntity::removeInstalledFilter);

        scene.idle(53);
        scene.markAsFinished();
    }

    public static ItemStack recordBlasting(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos depotPos) {
        BlockPos fanPos = depotPos.west(3);
        BlockPos burnerPos = depotPos.west(2);
        Selection depot = util.select().position(depotPos);
        Selection fan = util.select().position(fanPos);
        Selection burner = util.select().position(burnerPos);
        Vec3 workpiece = util.vector().centerOf(depotPos);
        ItemStack blank = CCBItems.FILTER_MESH.asStack();
        ItemStack mesh = FilterMeshItem.create(blank, AllFanProcessingTypes.BLASTING);

        scene.idle(20);
        scene.world().showSection(depot, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(fan, Direction.DOWN);

        scene.idle(20);
        scene.world().showSection(burner, Direction.DOWN);

        scene.idle(20);
        scene.world().setKineticSpeed(fan, SpeedLevel.FAST.getSpeedValue());
        scene.effects().rotationSpeedIndicator(fanPos);

        scene.idle(20);
        scene.world().createItemOnBeltLike(depotPos, Direction.NORTH, blank.copy());
        scene.overlay().showText(60).text("A blank Filter Mesh records the Bulk Processing effect it passes through").colored(PonderPalette.BLUE).pointAt(workpiece).placeNearTarget().attachKeyFrame();

        scene.idle(25);
        scene.world().removeItemsFromBelt(depotPos);
        scene.world().createItemOnBeltLike(depotPos, Direction.UP, mesh.copy());
        scene.effects().indicateSuccess(depotPos);

        scene.idle(50);
        scene.world().hideSection(fan, Direction.WEST);
        scene.world().hideSection(burner, Direction.WEST);
        return mesh;
    }
}
