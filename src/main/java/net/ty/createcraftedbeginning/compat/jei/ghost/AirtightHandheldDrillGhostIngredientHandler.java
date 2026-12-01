package net.ty.createcraftedbeginning.compat.jei.ghost;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillGhostItemSubmitPacket;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillScreen;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirtightHandheldDrillGhostIngredientHandler implements IGhostIngredientHandler<AirtightHandheldDrillScreen> {
    @Override
    public <I> @NotNull List<Target<I>> getTargetsTyped(AirtightHandheldDrillScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        Slot filter = screen.getMenu().getFilterSlot();
        if (ingredient.getType() != VanillaTypes.ITEM_STACK || !(ingredient.getIngredient() instanceof ItemStack sample) || !filter.isActive() || !filter.mayPlace(sample)) {
            return List.of();
        }

        return List.of(new GhostTarget<>(screen, filter));
    }

    @Override
    public void onComplete() {
    }

    private static class GhostTarget<I> implements Target<I> {
        private final Rect2i area;
        private final AirtightHandheldDrillScreen screen;
        private final Slot filter;

        private GhostTarget(AirtightHandheldDrillScreen screen, Slot filter) {
            this.screen = screen;
            this.filter = filter;
            area = new Rect2i(screen.getGuiLeft() + filter.x, screen.getGuiTop() + filter.y, 16, 16);
        }

        @Override
        public Rect2i getArea() {
            return area;
        }

        @Override
        public void accept(I ingredient) {
            if (!(ingredient instanceof ItemStack itemStack) || !filter.isActive() || !filter.mayPlace(itemStack)) {
                return;
            }

            CatnipServices.NETWORK.sendToServer(new AirtightHandheldDrillGhostItemSubmitPacket(screen.getMenu().containerId, itemStack.copyWithCount(1)));
        }
    }
}
