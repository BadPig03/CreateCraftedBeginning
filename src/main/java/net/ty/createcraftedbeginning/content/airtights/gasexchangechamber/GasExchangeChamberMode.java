package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.createmod.catnip.lang.Lang;
import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
enum GasExchangeChamberMode implements INamedIconOptions {
    INJECTION(AllIcons.I_PRIORITY_LOW),
    EXTRACTION(AllIcons.I_PRIORITY_HIGH);

    private final AllIcons icon;
    private final String translationKey;

    GasExchangeChamberMode(AllIcons icon) {
        this.icon = icon;
        translationKey = "createcraftedbeginning.gui.gas_exchange_chamber.mode." + Lang.asId(name());
    }

    @Override
    public AllIcons getIcon() {
        return icon;
    }

    @Override
    public String getTranslationKey() {
        return translationKey;
    }
}
