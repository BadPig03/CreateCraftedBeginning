package net.ty.createcraftedbeginning.registry;

import com.mojang.serialization.Codec;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecBuilders;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponentType.Builder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.DrillMiningDirection;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.templates.AirtightHandheldDrillMiningTemplates;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeStatus;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilters.GasFilterData;
import net.ty.createcraftedbeginning.content.crates.sturdycrate.SturdyCrateContents;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureOutput;
import net.ty.createcraftedbeginning.content.opticalpower.loadingnetwork.LoadingNetworkBinding;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBDataComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(BuiltInRegistries.DATA_COMPONENT_TYPE, CCBAPI.MOD_ID);

    public static final DataComponentType<SturdyCrateContents> STURDY_CRATE_CONTENTS = register("sturdy_crate_contents", builder -> builder.persistent(SturdyCrateContents.CODEC).networkSynchronized(SturdyCrateContents.STREAM_CODEC));

    public static final DataComponentType<GasStack> CANISTER_CONTAINER_CONTENTS = register("canister_container_contents", builder -> builder.persistent(GasStack.OPTIONAL_CODEC).networkSynchronized(GasStack.OPTIONAL_STREAM_CODEC));
    public static final DataComponentType<ItemContainerContents> GAS_CANISTER_PACK_CONTENTS = register("gas_canister_pack_contents", builder -> builder.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));

    public static final DataComponentType<Integer> GAS_CANISTER_PACK_FLAGS = register("gas_canister_pack_flags", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DataComponentType<AirtightHandheldDrillMiningTemplates> DRILL_MINING_TEMPLATE = register("drill_mining_template", builder -> builder.persistent(AirtightHandheldDrillMiningTemplates.CODEC).networkSynchronized(AirtightHandheldDrillMiningTemplates.STREAM_CODEC));
    public static final DataComponentType<BlockPos> DRILL_MINING_SIZE = register("drill_mining_size", builder -> builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC));
    public static final DataComponentType<DrillMiningDirection> DRILL_MINING_DIRECTION = register("drill_mining_direction", builder -> builder.persistent(DrillMiningDirection.CODEC).networkSynchronized(DrillMiningDirection.STREAM_CODEC));
    public static final DataComponentType<BlockPos> DRILL_MINING_RELATIVE_POSITION = register("drill_mining_relative_position", builder -> builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC));

    public static final DataComponentType<ItemContainerContents> AIRTIGHT_UPGRADABLE_INVENTORY = register("airtight_upgradable_inventory", builder -> builder.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));
    public static final DataComponentType<List<AirtightUpgradeStatus>> AIRTIGHT_UPGRADE_STATUS = register("airtight_upgrade_status", builder -> builder.persistent(AirtightUpgradeStatus.CODEC.listOf()).networkSynchronized(CatnipStreamCodecBuilders.list(AirtightUpgradeStatus.STREAM_CODEC)));

    public static final DataComponentType<Integer> FILTER_MESH_COLOR = register("filter_mesh_color", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DataComponentType<ResourceLocation> FILTER_MESH_FAN_PROCESSING_TYPE = register("filter_mesh_fan_processing_type", builder -> builder.persistent(ResourceLocation.CODEC).networkSynchronized(ResourceLocation.STREAM_CODEC));
    public static final DataComponentType<SimpleFluidContent> FLUID_SAMPLE = register("fluid_sample", builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public static final DataComponentType<GasStack> BALLOON_GAS = register("balloon_gas", builder -> builder.persistent(GasStack.CODEC).networkSynchronized(GasStack.STREAM_CODEC));
    public static final DataComponentType<BalloonContents> BALLOON_MIXTURE = register("balloon_mixture", builder -> builder.persistent(BalloonContents.MIXED_CODEC).networkSynchronized(BalloonContents.MIXED_STREAM_CODEC));
    public static final DataComponentType<Integer> GAS_VIRTUAL_ITEM_COLOR = register("gas_virtual_item_color", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DataComponentType<GasStack> GAS_VIRTUAL_ITEM_TYPE = register("gas_virtual_item_type", builder -> builder.persistent(GasStack.OPTIONAL_CODEC).networkSynchronized(GasStack.OPTIONAL_STREAM_CODEC));
    public static final DataComponentType<GasFilterData> GAS_FILTER_DATA = register("gas_filter_data", builder -> builder.persistent(GasFilterData.CODEC).networkSynchronized(GasFilterData.STREAM_CODEC));

    public static final DataComponentType<LoadingNetworkBinding> LOADING_NETWORK = register("loading_network", builder -> builder.persistent(LoadingNetworkBinding.CODEC));

    public static final DataComponentType<CustomData> CAGED_MOB = register("caged_mob", builder -> builder.persistent(CustomData.CODEC_WITH_ID));
    public static final DataComponentType<ItemContainerContents> CAGED_ITEM = register("caged_item", builder -> builder.persistent(ItemStack.CODEC.xmap(stack -> ItemContainerContents.fromItems(List.of(stack)), ItemContainerContents::copyOne)));
    public static final DataComponentType<AmethystCaptureOutput> CAGED_OUTPUT = register("caged_output", builder -> builder.persistent(AmethystCaptureOutput.CODEC));

    public static void register(IEventBus eventBus) {
        COMPONENTS.register(eventBus);
    }

    private static <T> @NotNull DataComponentType<T> register(String name, UnaryOperator<Builder<T>> builder) {
        DataComponentType<T> type = builder.apply(DataComponentType.builder()).build();
        COMPONENTS.register(name, () -> type);
        return type;
    }
}
