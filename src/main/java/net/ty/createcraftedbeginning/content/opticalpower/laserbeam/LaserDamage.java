package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.ty.createcraftedbeginning.registry.CCBDamageSources;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserDamage {
    private static final float DAMAGE = 2;
    private static final int IGNITION_SECONDS = 2;

    private LaserDamage() {
    }

    public static boolean hit(ServerLevel level, Entity target) {
        if (!target.fireImmune()) {
            target.igniteForSeconds(IGNITION_SECONDS);
        }
        return target.hurt(CCBDamageSources.laser(level), DAMAGE);
    }
}
