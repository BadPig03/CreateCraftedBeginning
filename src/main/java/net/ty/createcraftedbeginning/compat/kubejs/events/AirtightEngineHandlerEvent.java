package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.enginehandlers.AirtightEngineHandler;
import net.ty.createcraftedbeginning.api.enginehandlers.AirtightEngineHandlers;
import net.ty.createcraftedbeginning.api.enginehandlers.DefaultEngineHandler;
import net.ty.createcraftedbeginning.api.gas.Gas;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightEngineHandlerEvent implements KubeEvent {
    public void add(ResourceLocation gasId, @Nullable Object workFactor, @Nullable Object maxLevel) {
        Gas gasType = Gas.findById(gasId);
        if (gasType.isEmpty()) {
            throw new IllegalArgumentException("Airtight engine gas '" + gasId + "' must be a registered, non-empty gas.");
        }

        String target = "Airtight engine fuel '" + gasId + '\'';
        if (AirtightEngineHandlers.resolve(gasType) != DefaultEngineHandler.INSTANCE) {
            throw new IllegalArgumentException(target + " is already registered.");
        }

        double factor = workFactor instanceof Number number ? number.doubleValue() : Double.NaN;
        if (!(factor > 0 && factor <= AirtightEngineHandlers.MAX_WORK_FACTOR)) {
            Object argument = workFactor instanceof CharSequence ? "'" + workFactor + '\'' : workFactor;
            throw new IllegalArgumentException(target + " parameter 'workFactor' must be a number in (0, " + AirtightEngineHandlers.MAX_WORK_FACTOR + "]; got " + argument + '.');
        }

        double level = maxLevel instanceof Number number ? number.doubleValue() : Double.NaN;
        if (level < 1 || level > AirtightEngineHandler.MAX_LEVEL || level % 1.0 != 0) {
            Object argument = maxLevel instanceof CharSequence ? "'" + maxLevel + '\'' : maxLevel;
            throw new IllegalArgumentException(target + " parameter 'maxLevel' must be an integer in [1, " + AirtightEngineHandler.MAX_LEVEL + "]; got " + argument + '.');
        }

        AirtightEngineHandlers.register(gasId, factor, (int) level);
    }
}
