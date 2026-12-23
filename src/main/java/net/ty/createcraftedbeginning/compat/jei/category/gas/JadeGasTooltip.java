package net.ty.createcraftedbeginning.compat.jei.category.gas;

import com.mojang.datafixers.util.Either;
import mezz.jei.api.helpers.IModIdHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents;
import snownee.jade.api.config.IWailaConfig;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class JadeGasTooltip {
    private final IModIdHelper modIdHelper;

    public JadeGasTooltip(IModIdHelper modIdHelper) {
        this.modIdHelper = modIdHelper;
    }

    @SubscribeEvent
    public void onGatherComponents(GatherComponents event) {
        List<Either<FormattedText, TooltipComponent>> lines = event.getTooltipElements();
        if (lines.size() < 2 || !(lines.getFirst().left().orElse(null) instanceof GasTitle(Component name, String id))) {
            return;
        }

        lines.set(0, Either.left(name));
        IWailaConfig config = IWailaConfig.get();
        if (!config.getGeneral().showItemModNameTooltip() || !modIdHelper.isDisplayingModNameEnabled()) {
            return;
        }

        MutableComponent modName = Component.literal(ChatFormatting.stripFormatting(modIdHelper.getModNameForModId(id)));
        if (!modName.equals(lines.getLast().left().orElse(null))) {
            return;
        }

        lines.set(lines.size() - 1, Either.left(modName.setStyle(config.getFormatting().getItemModNameStyle())));
    }

    record GasTitle(Component name, String modId) implements Component {
        @Override
        public Style getStyle() {
            return name.getStyle();
        }

        @Override
        public ComponentContents getContents() {
            return name.getContents();
        }

        @Override
        public List<Component> getSiblings() {
            return name.getSiblings();
        }

        @Override
        public FormattedCharSequence getVisualOrderText() {
            return name.getVisualOrderText();
        }
    }
}
