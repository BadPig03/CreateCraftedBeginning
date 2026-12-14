package net.ty.createcraftedbeginning.mixin.compat.sable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.compat.sable.SubLevelRemovalAccess;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = SubLevel.class, remap = false)
public abstract class SubLevelMixin implements SubLevelRemovalAccess {
    @Unique
    private boolean ccb$permanentRemoval;

    @Override
    public void ccb$setPermanentRemoval(boolean permanent) {
        ccb$permanentRemoval = permanent;
    }

    @SuppressWarnings("DataFlowIssue")
    @WrapMethod(method = "onRemove")
    private void ccb$onRemove(Operation<Void> original) {
        boolean permanent = ccb$permanentRemoval;
        ccb$permanentRemoval = false;
        original.call();
        SubLevel subLevel = (SubLevel) (Object) this;
        if (!permanent || !(subLevel.getLevel() instanceof ServerLevel level)) {
            return;
        }

        LoadingNetworkSavedData.get(level).removeSubLevel(level.dimension(), subLevel.getUniqueId());
    }
}
