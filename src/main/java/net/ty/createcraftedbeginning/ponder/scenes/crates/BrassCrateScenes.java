package net.ty.createcraftedbeginning.ponder.scenes.crates;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.gui.AllIcons;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.crates.CrateContents;
import net.ty.createcraftedbeginning.content.crates.PortableCrateStorage;
import net.ty.createcraftedbeginning.content.crates.brasscrate.BrassCrateBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BrassCrateScenes {
    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("brass_crate", "Filtering and Transporting Items with Brass Crates");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(1.3f);
        scene.showBasePlate();

        BlockPos cratePos = util.grid().at(2, 1, 2);
        BlockPos chutePos = cratePos.above();
        BlockPos itemPos = cratePos.above(2);
        BlockPos destination = cratePos.west();

        Selection crateSelection = util.select().position(cratePos);
        Selection chuteSelection = util.select().position(chutePos);
        Selection movedSelection = util.select().position(destination);

        Vec3 crateVec = util.vector().centerOf(cratePos);
        Vec3 filterVec = util.vector().topOf(cratePos).add(0, -0.0625, 0);
        Vec3 itemVec = util.vector().centerOf(itemPos);
        Vec3 chuteVec = util.vector().topOf(chutePos);
        Vec3 movedVec = util.vector().centerOf(destination);
        Vec3 movedFace = util.vector().blockSurface(destination, Direction.NORTH);
        Vec3 movedTop = util.vector().topOf(destination);
        Vec3 itemDropMotion = Vec3.ZERO.add(0, -0.1, 0);

        ItemStack pearl = new ItemStack(Items.ENDER_PEARL);
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack shulkerBox = new ItemStack(Items.SHULKER_BOX);
        ItemStack toolbox = new ItemStack(AllBlocks.TOOLBOXES.get(DyeColor.BROWN));
        ItemStack packedCrate = new ItemStack(CCBBlocks.BRASS_CRATE_BLOCK.asItem());
        PortableCrateStorage.write(packedCrate, new CrateContents(pearl, 1, pearl));

        scene.idle(20);
        scene.world().setBlock(cratePos, CCBBlocks.ANDESITE_CRATE_BLOCK.getDefaultState(), false);
        scene.world().showSection(crateSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("By default, a Brass Crate holds twice as much as an Andesite Crate").colored(PonderPalette.GREEN).pointAt(crateVec).placeNearTarget().attachKeyFrame();

        scene.idle(15);
        scene.world().setBlock(cratePos, CCBBlocks.BRASS_CRATE_BLOCK.getDefaultState(), true);

        scene.idle(65);
        scene.overlay().showFilterSlotInput(filterVec, Direction.UP, 60);
        scene.overlay().showText(60).text("Set a filter on top of the crate to control which items can enter").colored(PonderPalette.BLUE).pointAt(filterVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(filterVec, Pointing.DOWN, 40).rightClick().withItem(pearl.copy());

        scene.idle(7);
        scene.world().setFilterData(crateSelection, BrassCrateBlockEntity.class, pearl.copy());

        scene.idle(53);
        scene.world().setBlock(chutePos, AllBlocks.CHUTE.getDefaultState(), false);
        scene.world().showSection(chuteSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("The crate rejects items that do not match the filter").colored(PonderPalette.RED).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(chuteVec, Pointing.DOWN, 20).showing(AllIcons.I_MTD_CLOSE).withItem(iron.copy());
        ElementLink<EntityElement> rejected = scene.world().createItemEntity(itemVec, itemDropMotion, iron.copy());

        scene.idle(30);
        scene.world().modifyEntity(rejected, Entity::discard);
        scene.overlay().showControls(chuteVec, Pointing.DOWN, 25).withItem(pearl.copy());
        ElementLink<EntityElement> accepted = scene.world().createItemEntity(itemVec, itemDropMotion, pearl.copy());

        scene.idle(5);
        scene.world().createItemOnBeltLike(chutePos, Direction.DOWN, pearl.copy());
        scene.world().modifyEntity(accepted, Entity::discard);

        scene.idle(25);
        scene.world().hideSection(chuteSelection, Direction.UP);

        scene.idle(20);
        scene.overlay().showText(60).text("The crate keeps its contents and filter when broken").colored(PonderPalette.GREEN).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        for (int i = 0; i < 10; i++) {
            scene.idle(3);
            scene.world().incrementBlockBreakingProgress(cratePos);
        }
        ElementLink<EntityElement> packed = scene.world().createItemEntity(crateVec, Vec3.ZERO, packedCrate.copy());

        scene.idle(30);
        scene.world().modifyEntity(packed, Entity::discard);
        scene.world().setBlock(destination, CCBBlocks.BRASS_CRATE_BLOCK.getDefaultState(), false);
        scene.world().setFilterData(movedSelection, BrassCrateBlockEntity.class, pearl.copy());
        scene.world().showSection(movedSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Place the crate elsewhere to keep using it with the same filter and contents").colored(PonderPalette.GREEN).pointAt(movedVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(movedFace, Pointing.RIGHT, 50).withItem(pearl.copy());

        scene.idle(80);
        scene.overlay().showText(60).text("Brass Crates cannot hold Shulker Boxes, Toolboxes or other portable crates").colored(PonderPalette.RED).pointAt(movedVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(movedTop, Pointing.DOWN, 50).showing(AllIcons.I_MTD_CLOSE).withItem(shulkerBox.copy());
        scene.overlay().showControls(movedFace, Pointing.RIGHT, 50).showing(AllIcons.I_MTD_CLOSE).withItem(toolbox.copy());

        scene.idle(60);
        scene.markAsFinished();
    }
}
