package net.ty.createcraftedbeginning.ponder.scenes;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.ParticleEmitter;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class EmptyMagmaCubeBurnerScenes {
    private EmptyMagmaCubeBurnerScenes() {
    }

    public static void scene(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);

        scene.title("empty_magma_cube_burner", "Using Empty Magma Cube Burners");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();

        BlockPos basePos = util.grid().at(3, 0, 3);
        BlockPos spawnerPos = basePos.above();

        Selection spawnerSelection = util.select().position(spawnerPos);

        Vec3 spawnerVec = util.vector().centerOf(spawnerPos);
        Vec3 cubeVec = util.vector().topOf(basePos);
        Vec3 spawnerWestVec = util.vector().blockSurface(spawnerPos, Direction.WEST);
        Vec3 spawnerTopVec = util.vector().topOf(spawnerPos);

        ItemStack emptyBurnerItem = CCBBlocks.EMPTY_MAGMA_CUBE_BURNER.asStack();

        ParticleEmitter flame = scene.effects().simpleParticleEmitter(ParticleTypes.FLAME, Vec3.ZERO);

        scene.idle(20);
        scene.world().setBlock(spawnerPos, Blocks.AIR.defaultBlockState(), false);
        ElementLink<EntityElement> target = scene.world().createEntity(level -> {
            MagmaCube cube = EntityType.MAGMA_CUBE.create(level);
            if (cube == null) {
                return null;
            }

            cube.setSize(1, true);
            cube.setPos(cubeVec);
            cube.setYBodyRot(180);
            cube.setYRot(180);
            return cube;
        });

        scene.idle(20);
        scene.overlay().showText(60).text("Right-click a small Magma Cube with an Empty Magma Cube Burner to capture it").colored(PonderPalette.BLUE).pointAt(spawnerWestVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(spawnerTopVec, Pointing.DOWN, 60).rightClick().withItem(emptyBurnerItem.copy());

        scene.idle(7);
        scene.world().modifyEntity(target, Entity::discard);
        scene.effects().emitParticles(spawnerVec, flame, 1, 7);
        scene.effects().indicateSuccess(spawnerPos);

        scene.idle(73);
        scene.world().setBlock(spawnerPos, Blocks.SPAWNER.defaultBlockState(), false);
        scene.world().modifyBlockEntity(spawnerPos, SpawnerBlockEntity.class, spawner -> spawner.setEntityId(EntityType.MAGMA_CUBE, RandomSource.create()));
        scene.world().showSection(spawnerSelection, Direction.DOWN);

        scene.idle(20);
        scene.overlay().showText(60).text("Magma Cube spawners and compatible Trial Spawners can also fill an Empty Burner").colored(PonderPalette.BLUE).pointAt(spawnerWestVec).placeNearTarget().attachKeyFrame();
        scene.overlay().showControls(spawnerTopVec, Pointing.DOWN, 60).rightClick().withItem(emptyBurnerItem.copy());

        scene.idle(7);
        scene.effects().emitParticles(spawnerVec, flame, 1, 7);
        scene.effects().indicateSuccess(spawnerPos);

        scene.idle(23);
        scene.world().restoreBlocks(spawnerSelection);
        scene.world().modifyBlockEntity(spawnerPos, TrialSpawnerBlockEntity.class, spawner -> spawner.setEntityId(EntityType.MAGMA_CUBE, RandomSource.create()));

        scene.idle(7);
        scene.effects().emitParticles(spawnerVec, flame, 1, 7);
        scene.effects().indicateSuccess(spawnerPos);

        scene.idle(23);
        scene.markAsFinished();
    }
}
