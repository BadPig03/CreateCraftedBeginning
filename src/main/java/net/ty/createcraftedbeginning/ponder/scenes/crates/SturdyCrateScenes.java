package net.ty.createcraftedbeginning.ponder.scenes.crates;

import com.simibubi.create.AllItems;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.crates.CrateContents;
import net.ty.createcraftedbeginning.content.crates.PortableCrateStorage;
import net.ty.createcraftedbeginning.content.crates.brasscrate.BrassCrateBlockEntity;
import net.ty.createcraftedbeginning.content.crates.sturdycrate.SturdyCrateBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SturdyCrateScenes {
    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("sturdy_crate", "Carrying and Accessing Items in Sturdy Crates");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(1.3f);
        scene.showBasePlate();

        BlockPos cratePos = util.grid().at(2, 1, 2);
        BlockPos cactusPos = cratePos.above();
        BlockPos dropPos = cratePos.above(2);

        Selection crateSelection = util.select().position(cratePos);
        Selection cactusSelection = util.select().fromTo(cratePos, cactusPos);

        Vec3 crateVec = util.vector().centerOf(cratePos);
        Vec3 topVec = util.vector().topOf(cratePos);
        Vec3 filterVec = topVec.add(0, -0.0625, 0);
        Vec3 faceVec = util.vector().blockSurface(cratePos, Direction.NORTH);
        Vec3 cactusTop = util.vector().topOf(cactusPos);
        Vec3 dropVec = util.vector().centerOf(dropPos);

        ItemStack pearl = new ItemStack(Items.ENDER_PEARL);
        ItemStack sheet = new ItemStack(AllItems.STURDY_SHEET.asItem());
        ItemStack sturdyCrate = new ItemStack(CCBBlocks.STURDY_CRATE_BLOCK.asItem());
        PortableCrateStorage.write(sturdyCrate, new CrateContents(pearl, 1, pearl));

        scene.idle(20);
        scene.world().setBlock(cratePos, CCBBlocks.BRASS_CRATE_BLOCK.getDefaultState(), false);
        scene.world().setFilterData(crateSelection, BrassCrateBlockEntity.class, pearl.copy());
        scene.world().showSection(crateSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Crafting a Sturdy Crate preserves the items in the Brass Crate").colored(PonderPalette.GREEN).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(topVec, Pointing.DOWN, 40).withItem(sheet.copy());
        scene.overlay().showControls(faceVec, Pointing.RIGHT, 40).withItem(pearl.copy());

        scene.idle(40);
        scene.world().setBlock(cratePos, CCBBlocks.STURDY_CRATE_BLOCK.getDefaultState(), true);
        scene.world().setFilterData(crateSelection, SturdyCrateBlockEntity.class, pearl.copy());

        scene.idle(40);
        scene.overlay().showText(60).text("The original filter is kept as well").colored(PonderPalette.GREEN).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showFilterSlotInput(filterVec, Direction.UP, 45);
        scene.overlay().showControls(faceVec, Pointing.RIGHT, 45).withItem(pearl.copy());

        scene.idle(60);
        scene.world().hideSection(crateSelection, Direction.UP);

        scene.idle(20);
        scene.world().setBlock(cratePos, Blocks.AIR.defaultBlockState(), false);
        ElementLink<EntityElement> packed = scene.world().createItemEntity(crateVec, Vec3.ZERO, sturdyCrate.copy());
        scene.world().modifyEntity(packed, entity -> entity.setNoGravity(true));
        scene.overlay().showText(60).text("Just like with a Bundle, you can store and retrieve items directly in your inventory").colored(PonderPalette.BLUE).pointAt(crateVec).placeNearTarget().attachKeyFrame();

        scene.idle(60);
        scene.world().modifyEntity(packed, Entity::discard);
        scene.world().setBlock(cratePos, Blocks.SAND.defaultBlockState(), false);
        scene.world().setBlock(cactusPos, Blocks.CACTUS.defaultBlockState(), false);
        scene.world().showSection(cactusSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("A dropped Sturdy Crate is immune to damage").colored(PonderPalette.GREEN).pointAt(cactusTop).placeNearTarget().attachKeyFrame();
        scene.world().createItemEntity(dropVec, Vec3.ZERO, sturdyCrate.copy());

        scene.idle(60);
        scene.markAsFinished();
    }
}
