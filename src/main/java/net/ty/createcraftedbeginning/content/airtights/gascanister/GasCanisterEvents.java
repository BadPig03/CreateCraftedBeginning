package net.ty.createcraftedbeginning.content.airtights.gascanister;

import net.createmod.catnip.nbt.NBTHelper;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.canister.GasCanisterContainer;
import net.ty.createcraftedbeginning.api.canister.event.GasTypeChangedEvent;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.creativegascanister.CreativeGasCanisterContainerContents;
import net.ty.createcraftedbeginning.content.airtights.gascanister.GasCanisterOverlayPacket.Source;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerClients;
import net.ty.createcraftedbeginning.content.airtights.gascanister.container.CanisterContainerSuppliers;
import net.ty.createcraftedbeginning.content.airtights.gascanisterpack.GasCanisterPackContainerContents;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class GasCanisterEvents {
    private static final Map<Player, GasCanisterOverlayPacket> LAST_OVERLAY_STATES = new WeakHashMap<>();

    private GasCanisterEvents() {
    }

    @SubscribeEvent
    private static void onPlayerPostTick(Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        GasCanisterOverlayPacket readings = selectOverlaySources(CanisterContainerSuppliers.getAllSuppliers(player));
        Gas currentGasType = readings.primary().content().getGasType();
        CompoundTag playerData = player.getPersistentData();
        Gas storedGasType = Gas.findById(NBTHelper.readResourceLocation(playerData, CanisterContainerClients.COMPOUND_KEY_STORED_GAS_TYPE));
        if (currentGasType != storedGasType) {
            NBTHelper.writeResourceLocation(playerData, CanisterContainerClients.COMPOUND_KEY_STORED_GAS_TYPE, currentGasType.getResourceLocation());
            NeoForge.EVENT_BUS.post(new GasTypeChangedEvent(player, currentGasType, storedGasType));
        }

        if (readings.equals(LAST_OVERLAY_STATES.get(player))) {
            return;
        }

        LAST_OVERLAY_STATES.put(player, readings);
        CatnipServices.NETWORK.sendToClient(serverPlayer, readings);
    }

    @SubscribeEvent
    private static void onPlayerLoggedOut(PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        LAST_OVERLAY_STATES.remove(player);
        CanisterContainerSuppliers.invalidateCache(player);
    }

    @SubscribeEvent
    private static void onLevelUnload(Unload event) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }

        CanisterContainerSuppliers.invalidateCaches(level);
    }

    private static GasCanisterOverlayPacket selectOverlaySources(List<GasCanisterContainer> containers) {
        Source primary = Source.EMPTY;
        for (GasCanisterContainer container : containers) {
            for (int tankIndex = 0; tankIndex < container.getTanks(); tankIndex++) {
                GasStack storedGas = container.getGasInTank(tankIndex);
                Gas gasType = storedGas.getGasType();
                long maxAmount = container.getTankMaxAmount(tankIndex);
                if (storedGas.isEmpty() || maxAmount <= 0) {
                    continue;
                }

                boolean firstSource = primary == Source.EMPTY;
                if (firstSource) {
                    primary = createSource(container, tankIndex, storedGas, maxAmount);
                }

                if (!CanisterContainerSuppliers.isOrdinaryEquipmentFuel(gasType)) {
                    continue;
                }

                if (firstSource) {
                    return new GasCanisterOverlayPacket(primary, Optional.empty());
                }

                return new GasCanisterOverlayPacket(primary, Optional.of(createSource(container, tankIndex, storedGas, maxAmount)));
            }
        }
        return new GasCanisterOverlayPacket(primary, Optional.empty());
    }

    private static Source createSource(GasCanisterContainer container, int tankIndex, GasStack storedGas, long maxAmount) {
        int packType = Source.SINGLE_CANISTER;
        boolean isCreative = container instanceof CreativeGasCanisterContainerContents;
        if (container instanceof GasCanisterPackContainerContents packContents) {
            packType = packContents.getContainer().getOrDefault(CCBDataComponents.GAS_CANISTER_PACK_FLAGS, 0);
            isCreative = packContents.isCreative(tankIndex);
        }
        else if (isCreative) {
            packType = Source.CREATIVE_CANISTER;
        }

        return new Source(storedGas, maxAmount, container.getTankPressurePa(tankIndex), packType, isCreative);
    }
}
