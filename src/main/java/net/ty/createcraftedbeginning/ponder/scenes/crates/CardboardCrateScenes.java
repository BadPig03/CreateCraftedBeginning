package net.ty.createcraftedbeginning.ponder.scenes.crates;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CardboardCrateScenes {
    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cardboard_crate", "Disposing of Items with Cardboard Crates");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(1.3f);
        scene.showBasePlate();

        BlockPos cratePos = util.grid().at(2, 1, 2);
        BlockPos chutePos = cratePos.above();
        BlockPos itemPos = cratePos.above(2);

        Selection crateSelection = util.select().position(cratePos);
        Selection chuteSelection = util.select().position(chutePos);

        Vec3 crateVec = util.vector().centerOf(cratePos);
        Vec3 itemVec = util.vector().centerOf(itemPos);
        Vec3 faceVec = util.vector().blockSurface(cratePos, Direction.NORTH);
        Vec3 itemDropMotion = Vec3.ZERO.add(0, -0.1, 0);

        ItemStack coal = new ItemStack(Items.COAL);
        ItemStack cobblestone = new ItemStack(Items.COBBLESTONE);
        ItemStack emptyCrate = new ItemStack(CCBBlocks.CARDBOARD_CRATE_BLOCK.asItem());

        scene.idle(20);
        scene.world().setBlock(cratePos, CCBBlocks.CARDBOARD_CRATE_BLOCK.getDefaultState(), false);
        scene.world().showSection(crateSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Cardboard Crates temporarily hold one type of item at a time").pointAt(crateVec).placeNearTarget().attachKeyFrame();

        scene.idle(60);
        scene.world().setBlock(chutePos, AllBlocks.CHUTE.getDefaultState(), false);
        scene.world().showSection(chuteSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Inserting a different item destroys the previous contents").colored(PonderPalette.RED).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        ElementLink<EntityElement> coalEntity = scene.world().createItemEntity(itemVec, itemDropMotion, coal.copy());

        scene.idle(5);
        scene.world().createItemOnBeltLike(chutePos, Direction.DOWN, coal.copy());
        scene.world().modifyEntity(coalEntity, Entity::discard);
        scene.overlay().showControls(faceVec, Pointing.RIGHT, 30).withItem(coal.copy());

        scene.idle(35);
        ElementLink<EntityElement> stoneEntity = scene.world().createItemEntity(itemVec, itemDropMotion, cobblestone.copyWithCount(64));

        scene.idle(5);
        scene.world().createItemOnBeltLike(chutePos, Direction.DOWN, cobblestone.copyWithCount(64));
        scene.world().modifyEntity(stoneEntity, Entity::discard);
        scene.overlay().showControls(faceVec, Pointing.RIGHT, 30).withItem(cobblestone.copyWithCount(64));

        scene.idle(35);
        scene.overlay().showText(60).text("By default, the crate holds 64 Cobblestone and destroys any more that you insert").colored(PonderPalette.RED).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        ElementLink<EntityElement> excessEntity = scene.world().createItemEntity(itemVec, itemDropMotion, cobblestone.copyWithCount(16));

        scene.idle(5);
        scene.world().createItemOnBeltLike(chutePos, Direction.DOWN, cobblestone.copyWithCount(16));
        scene.world().modifyEntity(excessEntity, Entity::discard);
        scene.overlay().showControls(faceVec, Pointing.RIGHT, 50).withItem(cobblestone.copyWithCount(64));

        scene.idle(55);
        scene.world().hideSection(chuteSelection, Direction.UP);

        scene.idle(20);
        scene.overlay().showText(60).text("Breaking a Cardboard Crate drops only the crate itself").colored(PonderPalette.RED).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        for (int i = 0; i < 10; i++) {
            scene.idle(3);
            scene.world().incrementBlockBreakingProgress(cratePos);
        }
        scene.world().createItemEntity(crateVec, Vec3.ZERO, emptyCrate.copy());

        scene.idle(30);
        scene.markAsFinished();
    }
}
