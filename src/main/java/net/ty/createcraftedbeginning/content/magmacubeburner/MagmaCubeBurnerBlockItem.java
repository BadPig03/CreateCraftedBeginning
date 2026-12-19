package net.ty.createcraftedbeginning.content.magmacubeburner;

import net.createmod.catnip.math.VecHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerBlockItem extends BlockItem {
    public MagmaCubeBurnerBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    private static void giveBurnerItemTo(Player player, ItemStack heldItem, InteractionHand hand) {
        ItemStack burnerItem = new ItemStack(CCBBlocks.MAGMA_CUBE_BURNER);
        if (player.isCreative()) {
            ItemHandlerHelper.giveItemToPlayer(player, burnerItem);
            return;
        }

        if (heldItem.getCount() == 1) {
            player.setItemInHand(hand, burnerItem);
            return;
        }

        heldItem.shrink(1);
        ItemHandlerHelper.giveItemToPlayer(player, burnerItem);
    }

    private static void spawnCaptureEffects(Level level, Vec3 position) {
        if (level.isClientSide) {
            for (int i = 0; i < 40; i++) {
                Vec3 velocity = VecHelper.offsetRandomly(Vec3.ZERO, level.random, 0.125f);
                level.addParticle(ParticleTypes.FLAME, position.x, position.y + 1, position.z, velocity.x, velocity.y, velocity.z);
            }
            return;
        }

        BlockPos soundPos = BlockPos.containing(position);
        level.playSound(null, soundPos, SoundEvents.MAGMA_CUBE_SQUISH_SMALL, SoundSource.HOSTILE, 0.25f, 0.75f);
        level.playSound(null, soundPos, SoundEvents.MAGMA_CUBE_JUMP, SoundSource.HOSTILE, 0.5f, 0.75f);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack heldItem, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof MagmaCube cube) || cube.getSize() != 1 || !cube.isAlive()) {
            return InteractionResult.PASS;
        }

        Level level = player.level();
        spawnCaptureEffects(level, target.position());
        if (level.isClientSide) {
            return InteractionResult.sidedSuccess(true);
        }

        giveBurnerItemTo(player, heldItem, hand);
        target.discard();
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !CCBConfig.server().machines.magmaCubeBurner.allowSpawnerCapture.get() || !level.isLoaded(pos)) {
            return super.useOn(context);
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof TrialSpawnerBlockEntity spawner) {
            TrialSpawnerState state = spawner.getState();
            if (!state.isCapableOfSpawning() || !state.hasSpinningMob()) {
                return super.useOn(context);
            }

            TrialSpawner trialSpawner = spawner.getTrialSpawner();
            if (!(trialSpawner.getData().getOrCreateDisplayEntity(trialSpawner, level, state) instanceof MagmaCube)) {
                return super.useOn(context);
            }
        }
        else if (!(blockEntity instanceof SpawnerBlockEntity spawner) || !(spawner.getSpawner().getOrCreateDisplayEntity(level, pos) instanceof MagmaCube)) {
            return super.useOn(context);
        }

        spawnCaptureEffects(level, VecHelper.getCenterOf(blockEntity.getBlockPos()));
        if (level.isClientSide) {
            return InteractionResult.sidedSuccess(true);
        }

        giveBurnerItemTo(player, context.getItemInHand(), context.getHand());
        return InteractionResult.sidedSuccess(false);
    }
}
