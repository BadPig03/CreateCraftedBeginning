package net.ty.createcraftedbeginning.content.airtights.gasfactorygauge;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import com.simibubi.create.foundation.gui.menu.GhostItemMenu;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.ty.createcraftedbeginning.platform.client.ClientScreenBridge;
import net.ty.createcraftedbeginning.registry.CCBMenuTypes;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasFactoryGaugeSetGasMenu extends GhostItemMenu<GasFactoryGaugeBehaviour> {
    private final @Nullable Selection selection;

    public GasFactoryGaugeSetGasMenu(int id, Inventory inventory, RegistryFriendlyByteBuf extraData) {
        this(CCBMenuTypes.GAS_FACTORY_GAUGE_SET_GAS_MENU.get(), id, inventory, extraData);
    }

    private GasFactoryGaugeSetGasMenu(MenuType<?> type, int id, Inventory inventory, GasFactoryGaugeBehaviour contentHolder) {
        super(type, id, inventory, contentHolder);
        selection = new Selection(contentHolder.getPanelPosition(), contentHolder.network, contentHolder.getFilter().copy());
    }

    private GasFactoryGaugeSetGasMenu(MenuType<?> type, int id, Inventory inventory, RegistryFriendlyByteBuf extraData) {
        super(type, id, inventory, extraData);
        selection = null;
    }

    @Contract("_, _, _ -> new")
    static GasFactoryGaugeSetGasMenu create(int id, Inventory inventory, GasFactoryGaugeBehaviour behaviour) {
        return new GasFactoryGaugeSetGasMenu(CCBMenuTypes.GAS_FACTORY_GAUGE_SET_GAS_MENU.get(), id, inventory, behaviour);
    }

    @Override
    protected ItemStackHandler createGhostInventory() {
        return new ItemStackHandler(1);
    }

    @Override
    protected boolean allowRepeats() {
        return true;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected @Nullable GasFactoryGaugeBehaviour createOnClient(RegistryFriendlyByteBuf extraData) {
        if (!(ClientScreenBridge.resolveFactoryPanelBehaviour(extraData) instanceof GasFactoryGaugeBehaviour behaviour)) {
            return null;
        }

        return behaviour;
    }

    @Override
    protected void addSlots() {
        addPlayerSlots(13, 112);
        addSlot(new SlotItemHandler(ghostInventory, 0, 86, 28));
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide()) {
            return super.stillValid(player);
        }

        return selection != null && selection.isCurrent(contentHolder, player);
    }

    @Override
    protected void saveData(GasFactoryGaugeBehaviour behaviour) {
        ItemStack gasSource = ghostInventory.getStackInSlot(0);
        if (gasSource.isEmpty() || selection == null || !selection.isCurrent(behaviour, player) || !behaviour.selectGas(player, gasSource)) {
            return;
        }

        player.level().playSound(null, behaviour.getPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.25F, 0.1F);
    }

    private record Selection(FactoryPanelPosition position, UUID network, ItemStack initialFilter) {
        private boolean isCurrent(GasFactoryGaugeBehaviour behaviour, Player player) {
            return player.level() == behaviour.getWorld() && FactoryPanelBehaviour.at(player.level(), position) == behaviour && network.equals(behaviour.network) && behaviour.mayInteract(player) && ItemStack.matches(initialFilter, behaviour.getFilter());
        }
    }
}
