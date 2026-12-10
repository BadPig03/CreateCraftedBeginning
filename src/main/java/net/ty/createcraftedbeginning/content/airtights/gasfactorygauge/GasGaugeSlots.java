package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.compat.CCBCompatBootstrap;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidLogisticsGaugeCompat;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasGaugeSlots {
    private GasGaugeSlots() {
    }

    public static void install(FactoryPanelBlockEntity host, PanelSlot slot, boolean gas) {
        FactoryPanelBehaviour old = host.panels.get(slot);
        if (gas == old instanceof GasFactoryGaugeBehaviour) {
            return;
        }

        replace(host, slot, gas);
    }

    public static void restore(FactoryPanelBlockEntity host, PanelSlot slot, CompoundTag data) {
        boolean gas = data.getBoolean(GasFactoryGaugeBehaviour.COMPOUND_KEY_GAS_GAUGE);
        if (!gas && host.panels.get(slot).getClass() == FactoryPanelBehaviour.class && CCBCompatBootstrap.hasFactoryGaugeApi() && FluidLogisticsGaugeCompat.hasSavedGauge(data)) {
            replace(host, slot, false);
            return;
        }

        install(host, slot, gas);
    }

    public static void preparePlacement(FactoryPanelBlockEntity host, PanelSlot slot, boolean gas) {
        FactoryPanelBehaviour current = host.panels.get(slot);
        if (current.isActive() || !gas && !(current instanceof GasFactoryGaugeBehaviour)) {
            return;
        }

        replace(host, slot, gas);
    }

    public static void adoptPlacedSlot(FactoryPanelBehaviour previous) {
        FactoryPanelBlockEntity host = previous.panelBE();
        install(host, previous.slot, true);
        FactoryPanelBehaviour gas = host.panels.get(previous.slot);
        gas.enable();
        gas.setNetwork(previous.network);
        host.redraw = true;
        host.notifyUpdate();
    }

    private static void replace(FactoryPanelBlockEntity host, PanelSlot slot, boolean gas) {
        FactoryPanelBehaviour old = host.panels.get(slot);
        FactoryPanelBehaviour replacement = gas ? new GasFactoryGaugeBehaviour(host, slot) : CCBCompatBootstrap.newOrdinaryPanel(host, slot);
        host.removeBehaviour(old.getType());
        host.panels.put(slot, replacement);
        host.attachBehaviourLate(replacement);
    }
}
