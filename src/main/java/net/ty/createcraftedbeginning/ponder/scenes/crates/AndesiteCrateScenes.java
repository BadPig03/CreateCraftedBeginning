package net.ty.createcraftedbeginning.ponder.scenes.crates;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.ponder.CCBPonderScenes.generateItemDropVelocity;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AndesiteCrateScenes {
    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("andesite_crate", "Storing Items in Andesite Crates");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(1.3f);
        scene.showBasePlate();

        BlockPos cratePos = util.grid().at(2, 1, 2);
        BlockPos chutePos = cratePos.above();
        BlockPos itemPos = cratePos.above(2);
        BlockPos funnelPos = cratePos.north();

        Selection crateSelection = util.select().position(cratePos);
        Selection chuteSelection = util.select().position(chutePos);
        Selection funnelSelection = util.select().position(funnelPos);

        Vec3 crateVec = util.vector().centerOf(cratePos);
        Vec3 itemVec = util.vector().centerOf(itemPos);
        Vec3 outputVec = util.vector().centerOf(funnelPos);
        Vec3 itemDropMotion = Vec3.ZERO.add(0, -0.1, 0);
        RandomSource random = RandomSource.create();

        ItemStack diamondPickaxeItem = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemStack andesiteCrateItem = new ItemStack(CCBBlocks.ANDESITE_CRATE_BLOCK.asItem());

        scene.idle(20);
        scene.world().setBlock(cratePos, CCBBlocks.ANDESITE_CRATE_BLOCK.getDefaultState(), false);
        scene.world().showSection(crateSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Andesite Crates can store many identical items").pointAt(crateVec).placeNearTarget().attachKeyFrame();

        scene.idle(60);
        scene.world().setBlock(chutePos, AllBlocks.CHUTE.getDefaultState(), false);
        scene.world().showSection(chuteSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("This works even for items that cannot be stacked").colored(PonderPalette.BLUE).pointAt(crateVec).placeNearTarget().attachKeyFrame();
        for (int i = 0; i < 5; i++) {
            scene.idle(10);
            ElementLink<EntityElement> pickaxeEntity = scene.world().createItemEntity(itemVec, itemDropMotion, diamondPickaxeItem.copy());

            scene.idle(2);
            scene.world().createItemOnBeltLike(chutePos, Direction.DOWN, diamondPickaxeItem.copy());
            scene.world().modifyEntity(pickaxeEntity, Entity::discard);
        }
        scene.world().setBlock(funnelPos, AllBlocks.ANDESITE_FUNNEL.getDefaultState().setValue(FunnelBlock.FACING, Direction.NORTH).setValue(FunnelBlock.EXTRACTING, true), false);
        scene.world().showSection(funnelSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Use logistics devices such as Chutes and Funnels to insert and extract items").colored(PonderPalette.BLUE).pointAt(outputVec).placeNearTarget().attachKeyFrame();

        scene.idle(10);
        scene.world().flapFunnel(funnelPos, true);
        ElementLink<EntityElement> extracted = scene.world().createItemEntity(outputVec, Vec3.ZERO, diamondPickaxeItem.copy());

        scene.idle(50);
        scene.world().modifyEntity(extracted, Entity::discard);
        scene.world().hideSection(funnelSelection, Direction.NORTH);
        scene.world().hideSection(chuteSelection, Direction.UP);

        scene.idle(20);
        scene.overlay().showText(60).text("Breaking the crate spills its contents").pointAt(crateVec).placeNearTarget().attachKeyFrame();
        for (int i = 0; i < 10; i++) {
            scene.idle(3);
            scene.world().incrementBlockBreakingProgress(cratePos);
        }
        scene.world().createItemEntity(crateVec, generateItemDropVelocity(random), andesiteCrateItem.copy());
        for (int i = 0; i < 4; i++) {
            scene.world().createItemEntity(crateVec, generateItemDropVelocity(random), diamondPickaxeItem.copy());
        }

        scene.idle(30);
        scene.markAsFinished();
    }
}
