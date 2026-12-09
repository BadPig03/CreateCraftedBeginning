package net.ty.createcraftedbeginning.content.airtights.handlers.release.sculk;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.gameevent.GameEvent;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class HighPressureSculkAirEffectHandler extends SculkAirEffectHandler {
    public HighPressureSculkAirEffectHandler() {
        super(GameEvent.RESONATE_10);
    }
}
