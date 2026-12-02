package net.ty.createcraftedbeginning.content.opticalpower.amethystantenna;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentMap.Builder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.opticalpower.amethystantenna.AmethystAntennaSerialization.StoredState;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkBinding;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkSavedData;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystAntennaBlockEntity extends SmartBlockEntity {
    private static final int RECONCILE_INTERVAL = 20;
    private UUID identity = UUID.randomUUID();
    private @Nullable LoadingNetworkBinding binding;
    private @Nullable PendingPlacement pendingPlacement;

    public AmethystAntennaBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(RECONCILE_INTERVAL);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        AmethystAntennaConnection.reconcile(this, binding);
    }

    @Override
    protected void read(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.read(tag, provider, clientPacket);
        StoredState stored = AmethystAntennaSerialization.read(tag, identity);
        identity = stored.identity();
        binding = stored.binding();
    }

    @Override
    protected void write(CompoundTag tag, Provider provider, boolean clientPacket) {
        super.write(tag, provider, clientPacket);
        LoadingNetworkBinding current = binding();
        if (!clientPacket && current == null) {
            current = binding;
        }
        AmethystAntennaSerialization.write(tag, identity, current);
    }

    @Override
    protected void collectImplicitComponents(Builder components) {
        super.collectImplicitComponents(components);
        LoadingNetworkBinding current = binding();
        if (current == null) {
            return;
        }

        components.set(CCBDataComponents.LOADING_NETWORK, current);
    }

    public UUID identity() {
        return identity;
    }

    public @Nullable LoadingNetworkBinding binding() {
        if (binding != null && level instanceof ServerLevel serverLevel) {
            return LoadingNetworkSavedData.get(serverLevel).binding(binding.id());
        }

        return binding;
    }

    void place(ServerLevel level, @Nullable Player player, @Nullable LoadingNetworkBinding network) {
        pendingPlacement = new PendingPlacement(player, network);
        if (level.captureBlockSnapshots) {
            return;
        }

        commitPlacement(level);
    }

    void commitPlacement(ServerLevel level) {
        PendingPlacement placement = pendingPlacement;
        if (placement == null) {
            return;
        }

        pendingPlacement = null;
        Player player = placement.player();
        LoadingNetworkBinding network = placement.binding();
        if (network == null && player != null) {
            network = LoadingNetworkSavedData.get(level).create(player.getUUID());
        }
        if (!attach(network) || player == null) {
            return;
        }

        if (placement.binding() != null) {
            player.displayClientMessage(CCBLang.translateDirect("loading_network.connected"), true);
        }
        AmethystAntennaAdvancements.awardPlacement(this, level, player.getUUID(), network);
    }

    boolean attach(@Nullable LoadingNetworkBinding network) {
        binding = network;
        boolean registered = AmethystAntennaConnection.reconcile(this, network);
        notifyUpdate();
        return registered;
    }

    private record PendingPlacement(@Nullable Player player, @Nullable LoadingNetworkBinding binding) {}
}
