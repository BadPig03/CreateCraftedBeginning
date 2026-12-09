package net.ty.createcraftedbeginning.content.airtights.handlers.release.sculk;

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
public class SculkAirEffectHandler implements GasReleaseHandler {
    private static final int CONTINUOUS_COOLDOWN_TICKS = 20;

    private final Holder<GameEvent> vibration;

    public SculkAirEffectHandler() {
        this(GameEvent.RESONATE_5);
    }

    SculkAirEffectHandler(Holder<GameEvent> vibration) {
        this.vibration = vibration;
    }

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
