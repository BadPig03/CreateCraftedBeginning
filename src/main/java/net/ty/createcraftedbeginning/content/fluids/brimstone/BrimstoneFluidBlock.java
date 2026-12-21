package net.ty.createcraftedbeginning.content.fluids.brimstone;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.ty.createcraftedbeginning.registry.CCBDamageSources;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class BrimstoneFluidBlock extends LiquidBlock {
    private static final float CONTACT_DAMAGE = 10;
    private static final float IGNITION_SECONDS = 15;

    public BrimstoneFluidBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        switch (entity) {
            case LivingEntity living -> {
                if (living.fireImmune() || living.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                    living.hurt(CCBDamageSources.brimstone(level), CONTACT_DAMAGE);
                }
                else {
                    living.igniteForSeconds(IGNITION_SECONDS);
                    living.hurt(CCBDamageSources.brimstoneFire(level), CONTACT_DAMAGE);
                }
            }
            case ItemEntity item when !item.fireImmune() -> item.igniteForSeconds(IGNITION_SECONDS);
            default -> {
            }
        }
    }
}
