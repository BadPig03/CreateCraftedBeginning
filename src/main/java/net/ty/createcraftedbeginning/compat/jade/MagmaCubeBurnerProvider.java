package net.ty.createcraftedbeginning.compat.jade;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;
import snownee.jade.util.JadeForgeUtils;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum MagmaCubeBurnerProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ItemStack BURNING_ICON = new ItemStack(Items.CAMPFIRE);
    private static final ItemStack BLAZING_ICON = new ItemStack(Items.SOUL_CAMPFIRE);
    private static final String COMPOUND_KEY_BURNING = "BurningTicks";
    private static final String COMPOUND_KEY_BLAZING = "BlazingTicks";
    private static final String COMPOUND_KEY_IS_CREATIVE = "IsCreative";

    @OnlyIn(Dist.CLIENT)
    private static void addTime(ITooltip tooltip, ItemStack icon, Component time) {
        tooltip.add(IElementHelper.get().smallItem(icon));
        tooltip.append(time);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!(accessor.getBlockEntity() instanceof MagmaCubeBurnerBlockEntity) || !data.contains(COMPOUND_KEY_IS_CREATIVE)) {
            return;
        }

        int burningTicks = data.getInt(COMPOUND_KEY_BURNING);
        int blazingTicks = data.getInt(COMPOUND_KEY_BLAZING);
        boolean creative = data.getBoolean(COMPOUND_KEY_IS_CREATIVE);
        boolean blazing = accessor.getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL) == HeatLevel.SEETHING;
        float rate = accessor.tickRate();
        IThemeHelper theme = IThemeHelper.get();
        if (creative) {
            addTime(tooltip, blazing ? BLAZING_ICON : BURNING_ICON, theme.info(Component.translatable("createcraftedbeginning.generic.infinity_mark")));
        }
        if (blazingTicks > 0) {
            addTime(tooltip, BLAZING_ICON, theme.seconds(blazingTicks, rate));
        }
        if (burningTicks <= 0) {
            return;
        }

        addTime(tooltip, BURNING_ICON, theme.seconds(burningTicks, rate));
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof MagmaCubeBurnerBlockEntity burner)) {
            return;
        }

        data.putInt(COMPOUND_KEY_BURNING, burner.getRemainingTime(false));
        data.putInt(COMPOUND_KEY_BLAZING, burner.getRemainingTime(true));
        data.putBoolean(COMPOUND_KEY_IS_CREATIVE, burner.isCreative());
    }

    @Override
    public ResourceLocation getUid() {
        return CCBBlockEntities.MAGMA_CUBE_BURNER.getId();
    }

    enum FuelTank implements IServerExtensionProvider<CompoundTag> {
        INSTANCE;

        @Override
        public List<ViewGroup<CompoundTag>> getGroups(Accessor<?> accessor) {
            if (!(accessor.getTarget() instanceof MagmaCubeBurnerBlockEntity burner)) {
                return List.of();
            }

            IFluidHandler tank = accessor.getLevel().getCapability(FluidHandler.BLOCK, burner.getBlockPos(), burner.getBlockState(), burner, Direction.DOWN);
            if (tank == null) {
                return List.of();
            }

            return JadeForgeUtils.fromFluidHandler(tank);
        }

        @Override
        public ResourceLocation getUid() {
            return JadeIds.UNIVERSAL_FLUID_STORAGE_DEFAULT;
        }
    }
}
