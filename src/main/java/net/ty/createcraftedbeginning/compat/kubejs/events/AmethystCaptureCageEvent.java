package net.ty.createcraftedbeginning.compat.kubejs.events;

import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.kubejs.script.ScriptType;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.ty.createcraftedbeginning.compat.kubejs.CCBEvents;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureRules;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCaptureCageEvent implements KubeEvent {
    private final Map<EntityType<?>, Predicate<Mob>> rules = new HashMap<>();

    private AmethystCaptureCageEvent() {
    }

    public static void reload() {
        AmethystCaptureCageEvent event = new AmethystCaptureCageEvent();
        CCBEvents.AMETHYST_CAPTURE_CAGE.post(ScriptType.SERVER, event);
        AmethystCaptureRules.setScriptRules(event.rules);
    }

    public void setRule(ResourceLocation id, Predicate<Mob> predicate) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElseThrow(() -> new IllegalArgumentException("Unknown entity type '" + id + "' for the amethyst capture cage rule."));
        rules.put(type, Objects.requireNonNull(predicate, "Amethyst capture cage predicate must not be null."));
    }
}
