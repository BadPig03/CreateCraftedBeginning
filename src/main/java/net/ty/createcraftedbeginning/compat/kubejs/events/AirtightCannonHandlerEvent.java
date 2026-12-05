package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.rhino.Context;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonHandlers;
import net.ty.createcraftedbeginning.api.cannonhandlers.AirtightCannonShotContext;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfile;
import net.ty.createcraftedbeginning.api.gas.pressure.GameplayPressureProfiles;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSCannonHandler;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSToolHandlerPatches;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightCannonHandlerEvent implements KubeEvent {
    public void add(Context context, ResourceLocation gasId, @Nullable Object settings) {
        try {
            AirtightCannonHandlers.register(gasId, GameplayPressureProfiles.NORMAL, KubeJSCannonHandler.readSettings(context, settings));
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to register configured airtight cannon handler for gas '{}': {}", gasId, failure.getMessage());
        }
    }

    public void modify(ResourceLocation gasId, @Nullable Object changes) {
        try {
            AirtightCannonHandlers.modify(gasId, GameplayPressureProfiles.NORMAL, KubeJSToolHandlerPatches.readCannon(changes));
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to modify airtight cannon handler for gas '{}': {}", gasId, failure.getMessage());
        }
    }

    public void addPressureEffects(Context context, ResourceLocation gasId, ResourceLocation profileId, @Nullable Object effects) {
        try {
            GameplayPressureProfile profile = GameplayPressureProfiles.require(profileId);
            if (profile.equals(GameplayPressureProfiles.NORMAL)) {
                throw new IllegalArgumentException("Pressure effects require a non-normal gameplay pressure profile; use 'add' for the normal profile.");
            }

            AirtightCannonHandlers.register(gasId, profile, KubeJSCannonHandler.readPressureEffects(context, effects));
        }
        catch (IllegalArgumentException | IllegalStateException failure) {
            CCBAPI.LOGGER.error("Failed to register airtight cannon pressure effects for gas '{}' and gameplay pressure profile '{}': {}", gasId, profileId, failure.getMessage());
        }
    }

    @FunctionalInterface
    public interface IconCannonHandler {
        ResourceLocation apply(Level level);
    }

    @FunctionalInterface
    public interface ParticlesCannonHandler {
        void apply(Level level, Vec3 pos, Vec3 velocity);
    }

    @FunctionalInterface
    public interface ExplodeCannonHandler {
        void apply(Level level, Vec3 pos, AirtightCannonShotContext context);
    }

    @FunctionalInterface
    public interface TextCannonHandler {
        void apply(ItemStack cannon, TooltipContext context, List<Component> tooltip, TooltipFlag flag);
    }
}
