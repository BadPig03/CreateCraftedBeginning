package net.ty.createcraftedbeginning.content.fluids.testpaper;

import com.simibubi.create.AllSoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.ty.createcraftedbeginning.content.fluids.testpaper.FluidSamples.Sample;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TestPaperItem extends Item {
    public TestPaperItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        FluidStack sample = FluidSamples.copySample(stack);
        if (sample.isEmpty()) {
            return super.getName(stack);
        }

        return CCBLang.translateDirect("test_paper.name", sample.getHoverName());
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack paper, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || paper.getCount() != 1 || player.isSpectator() || slot.container != player.getInventory() || !slot.isActive() || !slot.mayPickup(player)) {
            return false;
        }

        ItemStack target = slot.getItem();
        if (target.isEmpty()) {
            return false;
        }

        FluidStack sample = FluidSamples.read(player.level(), target);
        return FluidSamples.record(paper, sample) || target.is(Items.GLASS_BOTTLE) || target.is(Items.BUCKET) || target.getCapability(FluidHandler.ITEM) != null;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack paper, UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !level.mayInteract(player, pos)) {
            return InteractionResult.PASS;
        }

        IFluidHandler storage = FluidSamples.findStorage(level, pos);
        if (storage == null) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        Sample sample = FluidSamples.read(storage);
        FluidStack fluid = sample.fluid();
        if (!FluidSamples.record(paper, fluid)) {
            String key = sample.mixed() ? "test_paper.mixed" : "test_paper.empty";
            player.displayClientMessage(CCBLang.translateDirect(key), true);
            AllSoundEvents.DENY.playOnServer(level, player.blockPosition(), 1, 1);
            return InteractionResult.CONSUME;
        }

        Component name = fluid.getHoverName().copy().withStyle(ChatFormatting.WHITE);
        player.displayClientMessage(CCBLang.translateDirect("test_paper.recorded", name).withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }
}
