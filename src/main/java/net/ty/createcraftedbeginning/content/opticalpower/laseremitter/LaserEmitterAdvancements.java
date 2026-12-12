package net.ty.createcraftedbeginning.content.opticalpower.laseremitter;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.advancement.CCBAdvancementBehaviour;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserEmitterAdvancements extends CCBAdvancementBehaviour {
    private static final int REQUIRED_REFLECTIONS = 4;

    private boolean pendingEmission;
    private boolean pendingReflection;

    LaserEmitterAdvancements(LaserEmitterBlockEntity emitter) {
        super(emitter, CCBAdvancements.LIGHT_ON_THE_MOTION_OF_PHOTONS, CCBAdvancements.CORRIDOR_OF_LIGHT);
    }

    @Override
    public void lazyTick() {
        if (!pendingEmission) {
            return;
        }

        deliver();
    }

    void published(@Nullable StraightLaserHit hit) {
        pendingEmission = false;
        pendingReflection = false;
        if (hit == null || !hasOwner()) {
            return;
        }

        int reflections = 0;
        while (true) {
            boolean traveled = hit.distance() > 0;
            pendingEmission |= traveled;
            Leg next = hit.outgoing();
            if (next == null) {
                break;
            }

            hit = next.end();
            if (!traveled || !(next instanceof Reflection) || !(hit.distance() > 0)) {
                continue;
            }

            reflections++;
            if (reflections == REQUIRED_REFLECTIONS) {
                pendingReflection = true;
                break;
            }
        }
        if (!pendingEmission) {
            return;
        }

        deliver();
    }

    private void deliver() {
        if (getPlayer() == null) {
            return;
        }

        awardPlayer(CCBAdvancements.LIGHT_ON_THE_MOTION_OF_PHOTONS);
        if (pendingReflection) {
            awardPlayer(CCBAdvancements.CORRIDOR_OF_LIGHT);
        }
        pendingEmission = false;
        pendingReflection = false;
    }
}
