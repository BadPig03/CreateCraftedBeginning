package net.ty.createcraftedbeginning.compat.sable;

import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.LevelPoseProviderExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import it.unimi.dsi.fastutil.Function;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SableRenderRaycast {
    private SableRenderRaycast() {
    }

    static BlockHitResult withPose(Object provider, float partialTick, Supplier<BlockHitResult> query) {
        if (!(provider instanceof LevelPoseProviderExtension extension)) {
            return query.get();
        }

        Function<SubLevel, Pose3dc> poses = value -> {
            SubLevelAccess subLevel = (SubLevelAccess) value;
            if (subLevel instanceof ClientSubLevelAccess client) {
                return client.renderPose(partialTick);
            }

            return subLevel.logicalPose();
        };
        try {
            extension.sable$pushPoseSupplier(poses);
            try {
                return query.get();
            }
            finally {
                extension.sable$popPoseSupplier();
            }
        }
        catch (RuntimeException exception) {
            throw new IllegalStateException("Failed to raycast using the Sable render pose.", exception);
        }
    }

    static BlockHitResult clip(Level level, ClipContext context, float partialTick) {
        if (!level.isClientSide) {
            return level.clip(context);
        }

        return withPose(level, partialTick, () -> level.clip(context));
    }
}
