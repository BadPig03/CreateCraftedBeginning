package net.ty.createcraftedbeginning.advancement;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.registry.CCBAdvancements;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasIntakeAdvancement {
    private GasIntakeAdvancement() {
    }

    public static void award(CCBAdvancementBehaviour advancement, Gas gas) {
        if (gas != CCBGases.SPORE_AIR.get()) {
            return;
        }

        Player placer = advancement.getPlayer();
        if (placer == null || placer instanceof FakePlayer || placer.isSpectator()) {
            return;
        }

        advancement.awardPlayer(CCBAdvancements.GASEOUS_VARIATIONS);
    }
}
