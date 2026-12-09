package net.ty.createcraftedbeginning.content.airtights.handlers.release.steam;

import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class HighPressureSteamEffectHandler extends SteamEffectHandler {
    public HighPressureSteamEffectHandler() {
        super(80, 1);
    }
}
