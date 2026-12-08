package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBEntityFlags;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class AmethystCaptureRules {
    private static volatile Map<EntityType<?>, Predicate<Mob>> scriptRules = Map.of();

    private AmethystCaptureRules() {
    }

    public static void setScriptRules(Map<EntityType<?>, Predicate<Mob>> rules) {
        scriptRules = Map.copyOf(rules);
    }

    static boolean allows(Player player, Mob mob) {
        if (!mob.isAlive() || mob.isRemoved() || mob.isPassenger() || mob.isVehicle() || mob.isLeashed()) {
            return false;
        }

        if (mob instanceof OwnableEntity pet) {
            UUID owner = pet.getOwnerUUID();
            if (owner != null && !owner.equals(player.getUUID())) {
                return false;
            }
        }

        EntityType<?> type = mob.getType();
        Predicate<Mob> rule = scriptRules.get(type);
        if (rule != null) {
            try {
                return rule.test(mob);
            }
            catch (RuntimeException exception) {
                CCBAPI.LOGGER.error("Failed to evaluate the amethyst capture cage rule for '{}'; capture denied.", EntityType.getKey(type), exception);
                return false;
            }
        }

        if (!CCBEntityFlags.AMETHYST_CAGE_CAPTURABLE.matches(type)) {
            return false;
        }

        if (type == EntityType.SLIME || type == EntityType.MAGMA_CUBE) {
            return mob instanceof Slime slime && slime.getSize() == 1;
        }

        return true;
    }

    @SubscribeEvent
    private static void serverStopped(ServerStoppedEvent event) {
        scriptRules = Map.of();
    }
}
