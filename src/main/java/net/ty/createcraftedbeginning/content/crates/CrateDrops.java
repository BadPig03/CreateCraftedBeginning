package net.ty.createcraftedbeginning.content.crates;

import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.ty.createcraftedbeginning.content.crates.cardboardcrate.CardboardCrateBlock;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CrateDrops {
    private CrateDrops() {
    }

    public static boolean dropMounted(MountedStorageManager storage, BlockPos localPos, BlockState state, ServerLevel level, BlockPos dropPos) {
        if (state.getBlock() instanceof CardboardCrateBlock || level.restoringBlockSnapshots || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            return false;
        }

        MountedItemStorage mounted = storage.getAllItemStorages().get(localPos);
        if (!(mounted instanceof CrateMountedItemStorage<?> crate) || mounted.type != MountedItemStorageType.REGISTRY.get(state.getBlock())) {
            return false;
        }

        List<ItemEntity> drops = new ArrayList<>();
        crate.collectDrops(level, dropPos, state, stack -> {
            ItemEntity item = new ItemEntity(level, dropPos.getX() + 0.5, dropPos.getY() + 0.5, dropPos.getZ() + 0.5, stack);
            item.setDefaultPickUpDelay();
            drops.add(item);
        });
        CommonHooks.handleBlockDrops(level, dropPos, state, null, drops, null, ItemStack.EMPTY);
        return true;
    }

    static void split(ItemStack contents, Consumer<ItemStack> drop) {
        int stackSize = contents.getMaxStackSize();
        while (!contents.isEmpty()) {
            drop.accept(contents.split(stackSize));
        }
    }
}
