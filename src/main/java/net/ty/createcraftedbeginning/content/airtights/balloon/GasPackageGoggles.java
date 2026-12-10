package net.ty.createcraftedbeginning.content.airtights.balloon;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.infrastructure.config.CClient;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.EntityHitResult;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.platform.client.GoggleCargoLines;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPackageGoggles {
    private GasPackageGoggles() {
    }

    public static boolean append(List<Component> tooltip, PackageEntity packageEntity) {
        ItemStack box = packageEntity.getBox();
        BalloonContents contents = GasPackageCargo.read(box);
        if (contents.isEmpty()) {
            return false;
        }

        if (tooltip.isEmpty()) {
            String title = BalloonItem.isBalloon(box) ? "gui.balloon.contents" : "gui.package.contents";
            CCBLang.translate(title).forGoggles(tooltip);
            ItemContainerContents items = box.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY);
            for (ItemStack item : items.nonEmptyItems()) {
                GoggleCargoLines.appendItem(tooltip, item.getHoverName(), item.getCount());
            }
        }
        else {
            tooltip.add(CommonComponents.EMPTY);
            CCBLang.translate("gui.gas_container").forGoggles(tooltip);
        }
        for (GasStack gas : contents.gases()) {
            GoggleCargoLines.appendGas(tooltip, gas);
        }
        return true;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (!(client.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof PackageEntity packageEntity) || client.options.hideGui || player == null || player.isSpectator() || !GogglesItem.isWearingGoggles(player)) {
            return;
        }

        List<Component> tooltip = new ArrayList<>();
        if (!append(tooltip, packageEntity)) {
            return;
        }

        CClient config = AllConfigs.client();
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int width = tooltip.stream().mapToInt(client.font::width).max().orElseThrow();
        int x = Math.clamp(screenWidth / 2 + config.overlayOffsetX.get(), 0, Math.max(0, screenWidth - width - 20));
        int y = Math.clamp(screenHeight / 2 + config.overlayOffsetY.get(), 18, Math.max(18, screenHeight - tooltip.size() * 10 - 20));
        graphics.renderComponentTooltip(client.font, tooltip, x, y);
        GuiGameElement.of(AllItems.GOGGLES.asStack()).at(x + 10, y - 16, 450).render(graphics);
    }
}
