package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.turbinehandlers.AirtightTurbineHandler;
import net.ty.createcraftedbeginning.api.turbinehandlers.AirtightTurbineHandlers;
import net.ty.createcraftedbeginning.api.turbinehandlers.DefaultTurbineHandler;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightTurbineHandlerEvent implements KubeEvent {
    private static double readLevel(String target, String parameter, @Nullable Object value) {
        if (value instanceof Number number) {
            double level = number.doubleValue();
            if (level > 0 && level <= AirtightTurbineHandler.MAX_LEVEL) {
                return level;
            }
        }

        Object argument = value instanceof CharSequence ? "'" + value + '\'' : value;
        throw new IllegalArgumentException(target + " parameter '" + parameter + "' must be a number in (0, " + AirtightTurbineHandler.MAX_LEVEL + "]; got " + argument + '.');
    }

    public void add(ResourceLocation gasId, @Nullable Object baseLevel, @Nullable Object maxLevel) {
        Gas gas = Gas.findById(gasId);
        if (gas.isEmpty()) {
            throw new IllegalArgumentException("Airtight turbine gas '" + gasId + "' must be a registered, non-empty gas.");
        }

        String target = "Airtight turbine parameters for gas '" + gasId + '\'';
        if (AirtightTurbineHandlers.resolve(gas) != DefaultTurbineHandler.INSTANCE) {
            throw new IllegalArgumentException(target + " are already registered.");
        }

        double base = readLevel(target, "baseLevel", baseLevel);
        double maximum = readLevel(target, "maxLevel", maxLevel);
        if (base > maximum) {
            throw new IllegalArgumentException(target + " parameter 'baseLevel' must not exceed 'maxLevel'; got baseLevel=" + base + ", maxLevel=" + maximum + '.');
        }

        float storedBaseLevel = (float) base;
        if (storedBaseLevel == 0) {
            throw new IllegalArgumentException(target + " parameter 'baseLevel' is too small to represent as a positive level; got " + base + '.');
        }

        AirtightTurbineHandlers.register(gasId, storedBaseLevel, (float) maximum);
    }
}
