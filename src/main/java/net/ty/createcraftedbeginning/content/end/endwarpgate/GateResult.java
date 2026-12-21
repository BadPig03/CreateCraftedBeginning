package net.ty.createcraftedbeginning.content.end.endwarpgate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Locale;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
enum GateResult {
    SUCCESS,
    INVALID,
    CONFLICT,
    UNAVAILABLE,
    NO_SPACE,
    DENIED,
    FAILED;

    Component message() {
        return Component.translatable("message.createcraftedbeginning.end_warp_gate." + name().toLowerCase(Locale.ROOT));
    }
}
