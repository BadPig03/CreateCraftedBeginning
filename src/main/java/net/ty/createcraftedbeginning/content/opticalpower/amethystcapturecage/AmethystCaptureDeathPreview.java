package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.IdentityHashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
record AmethystCaptureDeathPreview(DataComponentMap contents, long endsAt) {
    private static final Map<AmethystCaptureCageBlockEntity, AmethystCaptureDeathPreview> ACTIVE = new IdentityHashMap<>();

    static void clear(AmethystCaptureCageBlockEntity cage) {
        ACTIVE.remove(cage);
    }

    static @Nullable AmethystCaptureDeathPreview get(AmethystCaptureCageBlockEntity cage) {
        return ACTIVE.get(cage);
    }

    static void start(AmethystCaptureCageBlockEntity cage, CustomData mob, long endsAt) {
        CustomData hurt = mob.update(tag -> tag.putShort(AmethystCaptureBurn.COMPOUND_KEY_HURT_TIME, (short) 1));
        DataComponentMap contents = DataComponentMap.builder().set(CCBDataComponents.CAGED_MOB, hurt).build();
        ACTIVE.put(cage, new AmethystCaptureDeathPreview(contents, endsAt));
    }

    @SubscribeEvent
    private static void levelTicked(Post event) {
        Level level = event.getLevel();
        if (!level.isClientSide || ACTIVE.isEmpty()) {
            return;
        }

        long now = level.getGameTime();
        ACTIVE.entrySet().removeIf(entry -> {
            AmethystCaptureCageBlockEntity cage = entry.getKey();
            return cage.getLevel() == level && (cage.isRemoved() || now >= entry.getValue().endsAt);
        });
    }

    @SubscribeEvent
    private static void levelUnloaded(Unload event) {
        LevelAccessor level = event.getLevel();
        if (!level.isClientSide()) {
            return;
        }

        ACTIVE.keySet().removeIf(cage -> cage.getLevel() == level);
    }

    float progress(long now, float partialTick) {
        return 1 - (endsAt - now - partialTick) / LivingEntity.DEATH_DURATION;
    }
}
