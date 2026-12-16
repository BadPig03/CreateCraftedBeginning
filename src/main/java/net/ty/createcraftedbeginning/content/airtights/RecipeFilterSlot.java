package net.ty.createcraftedbeginning.content.airtights;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class RecipeFilterSlot extends FilteringBehaviour {
    private final Supplier<@Nullable ItemStack> masterFilter;

    public RecipeFilterSlot(SmartBlockEntity part, ValueBoxTransform transform, Supplier<@Nullable ItemStack> masterFilter) {
        super(part, transform);
        this.masterFilter = masterFilter;
    }

    @Override
    public boolean isSafeNBT() {
        return false;
    }

    @Override
    public ItemRequirement getRequiredItems() {
        return ItemRequirement.NONE;
    }

    @Override
    public void destroy() {
    }

    @Override
    public boolean mayInteract(Player player) {
        return super.mayInteract(player) && masterFilter.get() != null;
    }

    @Override
    public ItemStack getFilter(Direction side) {
        ItemStack current = masterFilter.get();
        if (current == null) {
            return ItemStack.EMPTY;
        }

        return current;
    }

    @Override
    public boolean setFilter(Direction side, ItemStack stack) {
        return masterFilter.get() != null && super.setFilter(side, stack);
    }
}
