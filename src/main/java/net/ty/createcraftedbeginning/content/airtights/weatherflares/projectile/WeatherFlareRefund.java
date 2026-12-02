package net.ty.createcraftedbeginning.content.airtights.weatherflares.projectile;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WeatherFlareRefund {
    private static final ThreadLocal<Entity> RESOLVED_DROP = new ThreadLocal<>();

    private WeatherFlareRefund() {
    }

    public static boolean isResolvedDrop(Entity entity) {
        return RESOLVED_DROP.get() == entity;
    }

    static boolean deliver(Level level, Vec3 pos, ItemStack stack) {
        ItemEntity original = new ItemEntity(level, pos.x, pos.y, pos.z, stack);
        Item item = stack.getItem();
        if (!item.hasCustomEntity(stack)) {
            return level.addFreshEntity(original);
        }

        Entity drop = item.createEntity(level, original, stack);
        if (drop == null) {
            drop = original;
        }
        if (drop.getClass() != ItemEntity.class) {
            return level.addFreshEntity(drop);
        }

        Entity previous = RESOLVED_DROP.get();
        RESOLVED_DROP.set(drop);
        try {
            return level.addFreshEntity(drop);
        }
        finally {
            if (previous == null) {
                RESOLVED_DROP.remove();
            }
            else {
                RESOLVED_DROP.set(previous);
            }
        }
    }
}
