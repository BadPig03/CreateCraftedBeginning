package net.ty.createcraftedbeginning.content.airtights.handlers.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gameevent.GameEvent;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record SculkAirEffectHandler(Holder<GameEvent> vibration) implements GasReleaseHandler {
    private static final int CONTINUOUS_COOLDOWN_TICKS = 20;

    @Override
    public int getEffectCooldown(GasStack gas) {
        return CONTINUOUS_COOLDOWN_TICKS;
    }

    @Override
    public void apply(GasReleaseContext context) {
        if (!(context.level() instanceof ServerLevel level)) {
            return;
        }

        level.gameEvent(null, vibration, context.sourcePos());
    }
}
