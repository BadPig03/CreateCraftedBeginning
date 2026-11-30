package net.ty.createcraftedbeginning.registry.registrate;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.client.model.generators.BlockModelProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightMeterCTBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AirtightPipeCTBehaviour;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.ShaftDrivenAirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentBlock;
import net.ty.createcraftedbeginning.content.airtights.airvents.AirVentCTBehaviour;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeBlock;
import net.ty.createcraftedbeginning.foundation.block.CCBSharedProperties;
import net.ty.createcraftedbeginning.gas.network.DirectionalGasPipe;
import net.ty.createcraftedbeginning.gas.network.DirectionalGasPipe.DirectionalFacing;
import net.ty.createcraftedbeginning.gas.visual.GasPipeOrientation;
import net.ty.createcraftedbeginning.registry.CCBDisplaySources;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBItemTags;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPipeRegistration {
    private GasPipeRegistration() {
    }

    @Contract(pure = true)
    public static <B extends AirVentBlock> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airVent() {
        return builder -> builder.blockstate((context, provider) -> provider.simpleBlock(context.getEntry(), provider.models().getExistingFile(provider.modLoc("block/air_vent/block")))).onRegister(CreateRegistrate.connectedTextures(AirVentCTBehaviour::new)).item().build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightPipe() {
        return builder -> builder.blockstate((context, provider) -> new AirtightPipeBlockStateGenerator(provider.models(), provider.getMultipartBuilder(context.getEntry())).generate()).onRegister(CreateRegistrate.connectedTextures(AirtightPipeCTBehaviour::new)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightMeter(String modelName) {
        return builder -> builder.blockstate((context, provider) -> {
            BlockModelProvider models = provider.models();
            ModelFile horizontalModel = models.getExistingFile(provider.modLoc("block/airtight_meters/" + modelName));
            ModelFile verticalModel = models.getExistingFile(provider.modLoc("block/airtight_meters/" + modelName + "_vertical"));
            provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
                Axis axis = state.getValue(BlockStateProperties.AXIS);
                ModelFile model = axis == Axis.Y ? verticalModel : horizontalModel;
                int rotationY = axis == Axis.Z ? 270 : 0;
                return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationY(rotationY).build();
            }, BlockStateProperties.WATERLOGGED);
        }).onRegister(CreateRegistrate.connectedTextures(AirtightMeterCTBehaviour::new)).item().properties(Properties::fireResistant).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).transform(itemBuilder -> itemBuilder.model(AssetLookup.customGenericItemModel("airtight_meters", modelName + "_item"))).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightCheckValve() {
        return builder -> builder.blockstate((context, provider) -> provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
            Axis axis = state.getValue(AirtightCheckValveBlock.AXIS);
            boolean isInverted = state.getValue(AirtightCheckValveBlock.INVERTED);
            String modelPath = isInverted ? "block/airtight_check_valve/block_inverted" : "block/airtight_check_valve/block";
            ModelFile model = provider.models().getExistingFile(provider.modLoc(modelPath));
            if (axis == Axis.Y) {
                DirectionalFacing facing = state.getValue(DirectionalGasPipe.DIRECTIONAL_FACING);
                int rotationY = facing == DirectionalFacing.EAST || facing == DirectionalFacing.WEST ? 90 : 0;
                return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationY(rotationY).build();
            }

            int rotationY = axis == Axis.X ? 90 : 180;
            return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationX(90).rotationY(rotationY).build();
        }, BlockStateProperties.WATERLOGGED)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> smartAirtightPipe() {
        return builder -> builder.blockstate((context, provider) -> provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
            Axis axis = state.getValue(SmartAirtightPipeBlock.AXIS);
            Direction panel = GasPipeOrientation.panel(state, axis);
            boolean sideways = axis != Axis.Y && panel.getAxis() != Axis.Y;
            String modelPath = sideways ? "block/smart_airtight_pipe/block_sideways" : "block/smart_airtight_pipe/block";
            ModelFile model = provider.models().getExistingFile(provider.modLoc(modelPath));
            return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationX(GasPipeOrientation.rotationX(axis, panel)).rotationY(GasPipeOrientation.rotationY(axis, panel)).build();
        }, BlockStateProperties.WATERLOGGED)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightPump() {
        return builder -> builder.blockstate((context, provider) -> provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
            Direction direction = state.getValue(BlockStateProperties.FACING);
            int rotationX = switch (direction) {
                case DOWN -> 180;
                case UP -> 0;
                default -> 90;
            };
            int rotationY = direction.getAxis().isVertical() ? 0 : ((int) direction.toYRot() + 180) % 360;

            return ConfiguredModel.builder().modelFile(AssetLookup.partialBaseModel(context, provider)).rotationX(rotationX).rotationY(rotationY).build();
        }, BlockStateProperties.WATERLOGGED)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends ShaftDrivenAirtightPumpBlock> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> shaftDrivenAirtightPump() {
        return builder -> builder.blockstate((context, provider) -> provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
            Axis axis = state.getValue(BlockStateProperties.FACING).getAxis();
            Axis shaftAxis = context.getEntry().getRotationAxis(state);
            Direction panel = switch (axis) {
                case X -> shaftAxis == Axis.Y ? Direction.SOUTH : Direction.UP;
                case Y -> shaftAxis == Axis.X ? Direction.SOUTH : Direction.EAST;
                case Z -> shaftAxis == Axis.X ? Direction.UP : Direction.EAST;
            };
            boolean sideways = axis != Axis.Y && panel.getAxis() != Axis.Y;
            String modelPath = sideways ? "block/shaft_driven_airtight_pump/block_sideways" : "block/shaft_driven_airtight_pump/block";
            ModelFile model = provider.models().getExistingFile(provider.modLoc(modelPath));
            return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationX(GasPipeOrientation.rotationX(axis, panel)).rotationY(GasPipeOrientation.rotationY(axis, panel)).build();
        }, BlockStateProperties.WATERLOGGED)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightRegulatorPump() {
        return builder -> builder.blockstate((context, provider) -> provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
            Axis axis = state.getValue(BlockStateProperties.FACING).getAxis();
            Direction panel = GasPipeOrientation.panel(state, axis);
            boolean sideways = axis != Axis.Y && panel.getAxis() != Axis.Y;
            String modelPath = sideways ? "block/airtight_regulator_pump/block_sideways" : "block/airtight_regulator_pump/block";
            ModelFile model = provider.models().getExistingFile(provider.modLoc(modelPath));
            return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationX(GasPipeOrientation.rotationX(axis, panel)).rotationY(GasPipeOrientation.rotationY(axis, panel)).build();
        }, BlockStateProperties.WATERLOGGED)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightPressureReducingValve() {
        return builder -> builder.blockstate((context, provider) -> {
            ModelFile upright = provider.models().getExistingFile(provider.modLoc("block/airtight_pressure_reducing_valve/block"));
            ModelFile sideways = provider.models().getExistingFile(provider.modLoc("block/airtight_pressure_reducing_valve/block_sideways"));
            provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
                Direction outlet = state.getValue(BlockStateProperties.FACING);
                Direction panel = GasPipeOrientation.panel(state, outlet.getAxis());
                if (outlet.getAxis().isVertical()) {
                    int rotationX = outlet == Direction.DOWN ? 90 : 270;
                    int rotationY = ((int) panel.toYRot() + (outlet == Direction.DOWN ? 180 : 0)) % 360;
                    return ConfiguredModel.builder().modelFile(upright).rotationX(rotationX).rotationY(rotationY).build();
                }

                boolean sidePanel = panel.getAxis().isHorizontal();
                boolean rollOver = sidePanel ? panel == outlet.getCounterClockWise() : panel == Direction.DOWN;
                int rotationY = ((int) outlet.toYRot() + (rollOver ? 0 : 180)) % 360;
                return ConfiguredModel.builder().modelFile(sidePanel ? sideways : upright).rotationX(rollOver ? 180 : 0).rotationY(rotationY).build();
            }, BlockStateProperties.WATERLOGGED);
        }).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightValve() {
        return builder -> builder.blockstate((context, provider) -> provider.getVariantBuilder(context.getEntry()).forAllStatesExcept(state -> {
            Axis axis = state.getValue(AirtightValveBlock.AXIS);
            Direction panel = GasPipeOrientation.panel(state, axis);
            boolean sideways = axis != Axis.Y && panel.getAxis() != Axis.Y;
            String stateName = state.getValue(AirtightValveBlock.OPEN) ? "open" : "closed";
            if (sideways) {
                stateName += "_sideways";
            }
            ModelFile model = provider.models().getExistingFile(provider.modLoc("block/airtight_valve/block_" + stateName));
            return ConfiguredModel.builder().modelFile(model).uvLock(false).rotationX(GasPipeOrientation.rotationX(axis, panel)).rotationY(GasPipeOrientation.rotationY(axis, panel)).build();
        }, BlockStateProperties.WATERLOGGED)).item().properties(Properties::fireResistant).transform(itemBuilder -> itemBuilder.model(AssetLookup::customItemModel)).tag(CCBItemTags.AIRTIGHT_COMPONENTS.tag).build();
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airVentProperties() {
        return builder -> builder.initialProperties(CCBSharedProperties::softMetal).tag(BlockTags.MINEABLE_WITH_PICKAXE).properties(properties -> properties.mapColor(MapColor.DEEPSLATE).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().dynamicShape());
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightFlowmeterProperties() {
        return builder -> AirtightBlockProperties.applyComponent(builder).transform(DisplaySource.displaySource(CCBDisplaySources.AIRTIGHT_FLOWMETER_FLOW_RATE));
    }

    @Contract(pure = true)
    public static <B extends Block> @NotNull NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> airtightManometerProperties() {
        return builder -> AirtightBlockProperties.applyComponent(builder).transform(DisplaySource.displaySource(CCBDisplaySources.AIRTIGHT_MANOMETER_MAX_PRESSURE)).transform(DisplaySource.displaySource(CCBDisplaySources.AIRTIGHT_MANOMETER_PRESSURE_DIFFERENCE));
    }
}
