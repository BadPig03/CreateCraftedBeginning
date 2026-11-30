package net.ty.createcraftedbeginning.ponder.scenes.andesite;

import com.simibubi.create.content.kinetics.base.IRotate.SpeedLevel;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshScenes {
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
