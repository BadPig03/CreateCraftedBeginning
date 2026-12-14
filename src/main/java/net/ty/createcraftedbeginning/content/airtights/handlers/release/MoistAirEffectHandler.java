package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.platform.EntityConversionBridge;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record MoistAirEffectHandler(int drowningDamage) implements GasReleaseHandler {
    private static final int UNDERWATER_CONVERSION_TICKS = 300;

    @Override
    public void apply(GasReleaseContext context) {
        Level level = context.level();
        List<LivingEntity> entities = context.findEntities(LivingEntity.class);
        for (LivingEntity entity : entities) {
            if (entity.isOnFire()) {
                entity.extinguishFire();
            }
            if (entity.isSensitiveToWater()) {
                entity.hurt(level.damageSources().drown(), drowningDamage);
            }
            if (entity instanceof WaterAnimal || entity instanceof Axolotl) {
                entity.setAirSupply(entity.getMaxAirSupply());
            }
            if (!(entity instanceof Zombie zombie)) {
                continue;
            }

            EntityConversionBridge.tryStartUnderwaterConversion(zombie, UNDERWATER_CONVERSION_TICKS);
        }
    }
}
