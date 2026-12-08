package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBBlockTags;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.atomic.AtomicInteger;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
public final class LaserTransparency {
    private static final AtomicInteger REVISION = new AtomicInteger();

    private LaserTransparency() {
    }

    public static boolean passes(BlockState state) {
        return state.isAir() || CCBBlockTags.LASER_TRANSPARENT.matches(state) && !(state.getBlock() instanceof LaserOpticBlock) && !state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get()) && !state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get());
    }

    public static int revision() {
        return REVISION.get();
    }

    @SubscribeEvent
    private static void onTagsUpdated(TagsUpdatedEvent event) {
        if (!event.shouldUpdateStaticData()) {
            return;
        }

        REVISION.incrementAndGet();
    }
}
