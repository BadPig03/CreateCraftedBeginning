package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerInteractionPoint extends DepositOnlyArmInteractionPoint {
    private MagmaCubeBurnerInteractionPoint(ArmInteractionPointType type, Level level, BlockPos pos, BlockState state) {
        super(type, level, pos, state);
    }

    @Override
    public ItemStack insert(ArmBlockEntity arm, ItemStack stack, boolean simulate) {
        if (!(level.getBlockEntity(pos) instanceof MagmaCubeBurnerBlockEntity burner)) {
            return stack;
        }

        MagmaCubeBurnerFuel fuel = MagmaCubeBurnerFuel.resolve(level, stack);
        if (fuel == null || !burner.feed(fuel, true, simulate)) {
            return stack;
        }

        int count = stack.getCount();
        ItemStack remainder = fuel.remainder();
        if (count == 1) {
            return remainder;
        }

        if (!simulate && !remainder.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), remainder);
        }
        return stack.copyWithCount(count - 1);
    }

    public static final class MagmaCubeBurnerType extends ArmInteractionPointType {
        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.getBlock() instanceof MagmaCubeBurnerBlock;
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new MagmaCubeBurnerInteractionPoint(this, level, pos, state);
        }
    }
}
