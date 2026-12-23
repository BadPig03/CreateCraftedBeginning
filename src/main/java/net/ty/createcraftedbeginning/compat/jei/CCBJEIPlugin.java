package net.ty.createcraftedbeginning.compat.jei;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.crusher.AbstractCrushingRecipe;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.logistics.redstoneRequester.RedstoneRequesterScreen;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasRegistries;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.compat.CCBCompatMods;
import net.ty.createcraftedbeginning.compat.jei.category.AirflowPrecipitationCategory;
import net.ty.createcraftedbeginning.compat.jei.category.CCBRecipeCategory;
import net.ty.createcraftedbeginning.compat.jei.category.CCBRecipeCategory.Builder;
import net.ty.createcraftedbeginning.compat.jei.category.CCBRecipeCategory.Factory;
import net.ty.createcraftedbeginning.compat.jei.category.ChillingCategory;
import net.ty.createcraftedbeginning.compat.jei.category.CoolingCategory;
import net.ty.createcraftedbeginning.compat.jei.category.DissipationCategory;
import net.ty.createcraftedbeginning.compat.jei.category.EnergizationCategory;
import net.ty.createcraftedbeginning.compat.jei.category.ForgingPressCategory;
import net.ty.createcraftedbeginning.compat.jei.category.ForgingPressCrushingCategory;
import net.ty.createcraftedbeginning.compat.jei.category.FractionationTowerCategory;
import net.ty.createcraftedbeginning.compat.jei.category.GasExchangeCategory;
import net.ty.createcraftedbeginning.compat.jei.category.LaserProcessingCategory;
import net.ty.createcraftedbeginning.compat.jei.category.MagmaFuelCategory;
import net.ty.createcraftedbeginning.compat.jei.category.ReactorKettleCategory;
import net.ty.createcraftedbeginning.compat.jei.category.WindChargingCategory;
import net.ty.createcraftedbeginning.compat.jei.category.gas.GasStackHelper;
import net.ty.createcraftedbeginning.compat.jei.category.gas.GasStackRenderer;
import net.ty.createcraftedbeginning.compat.jei.category.gas.JadeGasTooltip;
import net.ty.createcraftedbeginning.compat.jei.functionalstorage.FunctionalStorageJEICompat;
import net.ty.createcraftedbeginning.compat.jei.ghost.AirtightHandheldDrillGhostIngredientHandler;
import net.ty.createcraftedbeginning.compat.jei.ghost.GasFactoryGaugeGhostIngredientHandler;
import net.ty.createcraftedbeginning.compat.jei.ghost.GasFilterGhostIngredientHandler;
import net.ty.createcraftedbeginning.compat.jei.ghost.RedstoneRequesterGhostIngredientHandler;
import net.ty.createcraftedbeginning.compat.jei.recipe.FilterMeshRecipes;
import net.ty.createcraftedbeginning.compat.jei.recipe.PotionFractionationDisplayRecipes;
import net.ty.createcraftedbeginning.compat.jei.recipe.ReactorKettleRecipeConversion;
import net.ty.createcraftedbeginning.compat.jei.stockkeeper.StockKeeperRequestGasGuiHandler;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressRecipeLookup;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.AirtightHandheldDrillScreen;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeScreen;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeSetGasScreen;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.GasFilterScreen;
import net.ty.createcraftedbeginning.content.opticalpower.chunkstabilizer.management.ChunkStabilizerScreen;
import net.ty.createcraftedbeginning.recipe.AirflowPrecipitationRecipe;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.ChillingRecipe;
import net.ty.createcraftedbeginning.recipe.CoolingRecipe;
import net.ty.createcraftedbeginning.recipe.DissipationRecipe;
import net.ty.createcraftedbeginning.recipe.EnergizationRecipe;
import net.ty.createcraftedbeginning.recipe.ForgingPressRecipe;
import net.ty.createcraftedbeginning.recipe.FractionationTowerRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;
import net.ty.createcraftedbeginning.recipe.ReactorKettleBrewingRecipes;
import net.ty.createcraftedbeginning.recipe.ReactorKettleMixingRecipe;
import net.ty.createcraftedbeginning.recipe.ReactorKettleRecipe;
import net.ty.createcraftedbeginning.recipe.WindChargingFoodValue;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipeLookup.WindChargingData;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@JeiPlugin
public class CCBJEIPlugin implements IModPlugin {
    public static final IIngredientType<GasStack> GAS_STACK = () -> GasStack.class;
    public static final GasStackHelper GAS_STACK_HELPER = new GasStackHelper();

    @Nullable
    private IJeiRuntime runtime;
    @Nullable
    private JadeGasTooltip jadeGasTooltip;

    private final List<CCBRecipeCategory<?>> allCategories = new ArrayList<>();

    public static void consumeAllRecipes(Consumer<? super RecipeHolder<?>> consumer) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return;
        }

        connection.getRecipeManager().getRecipes().forEach(consumer);
    }

    public static <I extends RecipeInput, R extends Recipe<I>> void consumeTypedRecipes(Consumer<? super RecipeHolder<R>> consumer, RecipeType<R> recipeType) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return;
        }

        connection.getRecipeManager().getAllRecipesFor(recipeType).forEach(consumer);
    }

    private static void registerGasStackIngredients(IModIngredientRegistration registry) {
        GAS_STACK_HELPER.setColorHelper(registry.getColorHelper());
        List<GasStack> gasStacks = GasRegistries.GAS_REGISTRY.holders().filter(Objects::nonNull).filter(holder -> !holder.value().isEmpty()).map(holder -> new GasStack(holder, GasUnits.GU_PER_KGU)).toList();
        registry.register(GAS_STACK, gasStacks, GAS_STACK_HELPER, new GasStackRenderer(), Gas.HOLDER_CODEC.xmap(holder -> new GasStack(holder, GasUnits.GU_PER_KGU), GasStack::getGasHolder));
    }

    private static boolean isAutomatableMixingRecipe(RecipeHolder<?> holder) {
        Recipe<?> recipe = holder.value();
        return recipe instanceof ShapelessRecipe && recipe.getIngredients().size() > 1 && !MechanicalPressBlockEntity.canCompress(recipe) && !AllRecipeTypes.shouldIgnoreInAutomation(holder);
    }

    private static void addAutomaticWindChargingRecipes(List<RecipeHolder<WindChargingRecipe>> recipes) {
        recipes.removeIf(holder -> holder.value().isReturnOnly());
        List<WindChargingRecipe> overrideRecipes = recipes.stream().map(RecipeHolder::value).filter(recipe -> !recipe.isFluidRecipe()).toList();
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            recipes.removeIf(holder -> holder.value().isFluidRecipe());
            recipes.addAll(CCBRecipeReloads.getGeneration(level.getRecipeManager()).windChargingFluids(level).getDisplayRecipes());
        }

        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack itemStack = item.getDefaultInstance();
            if (itemStack.isEmpty() || overrideRecipes.stream().anyMatch(overrideRecipe -> overrideRecipe.getIngredient().test(itemStack))) {
                continue;
            }

            WindChargingData chargingData = new WindChargingFoodValue(itemStack).calculate();
            if (chargingData.amount() <= 0) {
                continue;
            }

            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            ResourceLocation recipeId = CCBAPI.asResource("jei/wind_charging/" + itemId.getNamespace() + '/' + itemId.getPath());
            WindChargingRecipe chargingRecipe = new StandardProcessingRecipe.Builder<>(WindChargingRecipe::new, recipeId).withItemIngredients(Ingredient.of(item)).duration(chargingData.time()).build();
            recipes.add(new RecipeHolder<>(recipeId, chargingRecipe));
        }
    }

    @Override
    public ResourceLocation getPluginUid() {
        return CCBAPI.asResource("jei_plugin");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(CCBItems.FILTER_MESH.get(), FilterMeshSubtypeInterpreter.INSTANCE);
        CCBCompatMods.FUNCTIONAL_STORAGE.executeIfInstalled(() -> {
            FunctionalStorageHook.registerItemSubtypes(registration);
            return () -> {};
        });
    }

    @Override
    public void registerIngredients(IModIngredientRegistration registry) {
        registerGasStackIngredients(registry);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        loadCategories();
        registration.addRecipeCategories(new MagmaFuelCategory());
        registration.addRecipeCategories(allCategories.toArray(IRecipeCategory[]::new));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        allCategories.forEach(category -> category.registerRecipes(registration));
        FilterMeshRecipes.registerRecipes(registration);
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            registration.addRecipes(MagmaFuelCategory.TYPE, MagmaFuelCategory.recipes(level));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        allCategories.forEach(category -> category.registerCatalysts(registration));
        registration.addRecipeCatalyst(CCBBlocks.MAGMA_CUBE_BURNER.asStack(), MagmaFuelCategory.TYPE);
        FilterMeshRecipes.registerFanProcessingCatalyst(registration, CCBBlocks.BELLOWS_BLOCK.asStack());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiScreenHandler(ChunkStabilizerScreen.class, new ChunkStabilizerScreenHandler());
        GasFactoryGaugeScreenHandler gasGaugeHandler = new GasFactoryGaugeScreenHandler();
        registration.addGuiScreenHandler(GasFactoryGaugeScreen.class, gasGaugeHandler);
        registration.addGlobalGuiHandler(gasGaugeHandler);
        registration.addGhostIngredientHandler(AirtightHandheldDrillScreen.class, new AirtightHandheldDrillGhostIngredientHandler());
        registration.addGhostIngredientHandler(GasFactoryGaugeSetGasScreen.class, new GasFactoryGaugeGhostIngredientHandler());
        registration.addGhostIngredientHandler(GasFilterScreen.class, new GasFilterGhostIngredientHandler());
        registration.addGhostIngredientHandler(RedstoneRequesterScreen.class, new RedstoneRequesterGhostIngredientHandler());

        registration.addGuiContainerHandler(StockKeeperRequestScreen.class, new StockKeeperRequestGasGuiHandler());
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.addRecipeManagerPlugin(new VirtualGasItemRecipeLookupPlugin(registration.getJeiHelpers(), () -> runtime));
        registration.addRecipeManagerPlugin(new FilterMeshRecipeLookupPlugin(() -> runtime));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        this.runtime = runtime;
        if (!CCBCompatMods.JADE.isLoaded()) {
            return;
        }

        jadeGasTooltip = new JadeGasTooltip(runtime.getJeiHelpers().getModIdHelper());
        NeoForge.EVENT_BUS.register(jadeGasTooltip);
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        if (jadeGasTooltip == null) {
            return;
        }

        NeoForge.EVENT_BUS.unregister(jadeGasTooltip);
        jadeGasTooltip = null;
    }

    private void loadCategories() {
        allCategories.clear();
        builder(CoolingRecipe.class).addTypedRecipes(CCBRecipeTypes.COOLING).catalyst(CCBBlocks.BREEZE_COOLER_BLOCK::get).itemIcon(CCBBlocks.BREEZE_COOLER_BLOCK).emptyBackground(177, 50).build("cooling", CoolingCategory::new);
        builder(DissipationRecipe.class).addTypedRecipes(CCBRecipeTypes.DISSIPATION).catalyst(CCBBlocks.BREEZE_CHAMBER_BLOCK::get).catalyst(CCBBlocks.AIRTIGHT_TANK_BLOCK::get).doubleItemIcon(CCBBlocks.BREEZE_CHAMBER_BLOCK, CCBBlocks.AIRTIGHT_TANK_BLOCK).emptyBackground(177, 70).build("dissipation", DissipationCategory::new);
        builder(EnergizationRecipe.class).addTypedRecipes(CCBRecipeTypes.ENERGIZATION).catalyst(CCBBlocks.BREEZE_CHAMBER_BLOCK::get).catalyst(CCBBlocks.AIRTIGHT_TANK_BLOCK::get).doubleItemIcon(CCBBlocks.BREEZE_CHAMBER_BLOCK, CCBBlocks.AIRTIGHT_TANK_BLOCK).emptyBackground(177, 70).build("energization", EnergizationCategory::new);
        builder(ForgingPressRecipe.class).addTypedRecipes(CCBRecipeTypes.FORGING_PRESS).catalyst(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK::get).emptyBackground(177, 103).build("forging_press", ForgingPressCategory::new);
        builder(ForgingPressRecipe.class).enableWhen(CCBConfig.server().machines.airtightForgingPress.enableAutomaticPressingRecipes).addAllRecipesIf(AirtightForgingPressRecipeLookup::isAllowedAutomaticPressingRecipe, ForgingPressRecipe::convertPressingToForgingPressRecipe).catalyst(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK::get).doubleItemIcon(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK, AllBlocks.MECHANICAL_PRESS).emptyBackground(177, 103).build("forging_press_auto_pressing", ForgingPressCategory::new);
        builder(AbstractCrushingRecipe.class).enableWhen(CCBConfig.server().machines.airtightForgingPress.enableAutomaticCrushingRecipes).addAllRecipesIf(AirtightForgingPressRecipeLookup::isAllowedAutomaticCrushingRecipe, holder -> new RecipeHolder<>(holder.id(), (AbstractCrushingRecipe) holder.value())).addRecipeListConsumer(recipes -> recipes.removeIf(holder -> ForgingPressCrushingCategory.getDisplayInputs(holder.value()).isEmpty())).catalyst(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK::get).doubleItemIcon(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK, AllBlocks.CRUSHING_WHEEL).emptyBackground(177, 103).build("forging_press_auto_crushing", ForgingPressCrushingCategory::new);
        builder(ForgingPressRecipe.class).enableWhen(CCBConfig.server().machines.airtightForgingPress.enableAutomaticSmithingRecipes).addAllRecipesIf(holder -> AirtightForgingPressRecipeLookup.isAllowedAutomaticSmithingRecipe(holder) && ForgingPressRecipe.canConvertSmithingRecipe(holder.value()), ForgingPressRecipe::convertToForgingPressRecipe).catalyst(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK::get).doubleItemIcon(CCBBlocks.AIRTIGHT_FORGING_PRESS_BLOCK, Blocks.SMITHING_TABLE).emptyBackground(177, 103).build("forging_press_auto_smithing", ForgingPressCategory::new);
        builder(ChillingRecipe.class).addTypedRecipes(CCBRecipeTypes.CHILLING).catalystStack(ChillingCategory.getCatalystStack()).doubleItemIcon(AllItems.PROPELLER.get(), CCBBlocks.BREEZE_COOLER_BLOCK).emptyBackground(178, 72).build("chilling", ChillingCategory::new);
        builder(LaserProcessingRecipe.class).addTypedRecipes(CCBRecipeTypes.LASER_PROCESSING).catalyst(CCBBlocks.LASER_EMITTER_BLOCK::get).catalyst(CCBItems.AMETHYST_CAPTURE_CAGE::get).doubleItemIcon(CCBBlocks.LASER_EMITTER_BLOCK, CCBItems.AMETHYST_CAPTURE_CAGE).emptyBackground(177, 70).build("laser_processing", LaserProcessingCategory::new);
        builder(LaserProcessingRecipe.class).addRecipeListConsumer(LaserProcessingCategory::addPolishingRecipes).catalyst(CCBBlocks.LASER_EMITTER_BLOCK::get).catalyst(CCBItems.AMETHYST_CAPTURE_CAGE::get).doubleItemIcon(CCBBlocks.LASER_EMITTER_BLOCK, AllItems.SAND_PAPER).emptyBackground(177, 70).build("laser_sandpaper_polishing", LaserProcessingCategory::new);
        builder(GasExtractionRecipe.class).addTypedRecipes(CCBRecipeTypes.GAS_EXTRACTION).catalyst(CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK::get).doubleItemIcon(CCBItems.GAS_CANISTER, CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK).emptyBackground(177, 70).build("gas_extraction", GasExchangeCategory::new);
        builder(GasInjectionRecipe.class).addTypedRecipes(CCBRecipeTypes.GAS_INJECTION).catalyst(CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK::get).doubleItemIcon(CCBBlocks.GAS_EXCHANGE_CHAMBER_BLOCK, CCBItems.GAS_CANISTER).emptyBackground(177, 70).build("gas_injection", GasExchangeCategory::new);
        builder(FractionationTowerRecipe.class).addTypedRecipes(CCBRecipeTypes.FRACTIONATION_TOWER).addRecipeListConsumer(recipes -> recipes.removeIf(holder -> holder.value().isCondensation())).catalyst(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL::get).catalyst(CCBBlocks.AIRTIGHT_TANK_BLOCK::get).doubleItemIcon(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL, AllBlocks.BLAZE_BURNER).emptyBackground(177, 103).build("fractionation_tower_fractionation", FractionationTowerCategory::new);
        builder(FractionationTowerRecipe.class).addRecipeListConsumer(recipes -> {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                return;
            }

            recipes.addAll(PotionFractionationDisplayRecipes.createDisplayRecipes(level));
        }).catalyst(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL::get).catalyst(CCBBlocks.AIRTIGHT_TANK_BLOCK::get).doubleItemIcon(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL, Blocks.BREWING_STAND).emptyBackground(177, 103).build("potion_fractionation", FractionationTowerCategory::new);
        builder(FractionationTowerRecipe.class).addTypedRecipes(CCBRecipeTypes.FRACTIONATION_TOWER).addRecipeListConsumer(recipes -> recipes.removeIf(holder -> !holder.value().isCondensation())).catalyst(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL::get).catalyst(CCBBlocks.AIRTIGHT_TANK_BLOCK::get).doubleItemIcon(CCBItems.AIRTIGHT_FRACTIONATION_TOWER_INSTRUMENT_PANEL, CCBBlocks.BREEZE_COOLER_BLOCK).emptyBackground(177, 103).build("fractionation_tower_condensation", FractionationTowerCategory::new);
        builder(ReactorKettleRecipe.class).addTypedRecipes(CCBRecipeTypes.REACTOR_KETTLE).catalyst(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK::get).emptyBackground(177, 103).build("reactor_kettle", ReactorKettleCategory::new);
        builder(ReactorKettleRecipe.class).enableWhen(CCBConfig.server().machines.airtightReactorKettle.enableAutomaticMixingRecipes).addAllRecipesIf(ReactorKettleMixingRecipe::isSupported, ReactorKettleMixingRecipe::convert).catalyst(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK::get).doubleItemIcon(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK, AllBlocks.MECHANICAL_MIXER).emptyBackground(177, 103).build("reactor_kettle_mixing", ReactorKettleCategory::new);
        builder(ReactorKettleRecipe.class).enableWhen(CCBConfig.server().machines.airtightReactorKettle.enableAutomaticBrewingRecipes).addRecipeListConsumer(recipes -> {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                return;
            }

            recipes.addAll(ReactorKettleBrewingRecipes.getRecipes(level));
        }).catalyst(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK::get).doubleItemIcon(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK, Blocks.BREWING_STAND).emptyBackground(177, 103).build("reactor_kettle_auto_brewing", ReactorKettleCategory::new);
        builder(ReactorKettleRecipe.class).enableWhen(CCBConfig.server().machines.airtightReactorKettle.enableAutomaticShapelessRecipes).addAllRecipesIf(CCBJEIPlugin::isAutomatableMixingRecipe, ReactorKettleRecipeConversion::convertToReactorKettleRecipe).catalyst(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK::get).doubleItemIcon(CCBBlocks.AIRTIGHT_REACTOR_KETTLE_BLOCK, Blocks.CRAFTING_TABLE).emptyBackground(177, 103).build("reactor_kettle_auto_mixing", ReactorKettleCategory::new);
        builder(AirflowPrecipitationRecipe.class).addTypedRecipes(CCBRecipeTypes.AIRFLOW_PRECIPITATION).catalyst(CCBBlocks.BREEZE_CHAMBER_BLOCK::get).catalyst(CCBBlocks.AIRTIGHT_BASIN_BLOCK::get).doubleItemIcon(CCBBlocks.BREEZE_CHAMBER_BLOCK, CCBBlocks.AIRTIGHT_BASIN_BLOCK).emptyBackground(177, 103).build("airflow_precipitation", AirflowPrecipitationCategory::new);
        builder(WindChargingRecipe.class).addTypedRecipes(CCBRecipeTypes.WIND_CHARGING).addRecipeListConsumer(CCBJEIPlugin::addAutomaticWindChargingRecipes).catalyst(CCBBlocks.BREEZE_CHAMBER_BLOCK::get).itemIcon(CCBBlocks.BREEZE_CHAMBER_BLOCK).emptyBackground(177, 50).build("wind_charging", WindChargingCategory::new);
    }

    @Contract("_ -> new")
    private <T extends Recipe<? extends RecipeInput>> @NotNull CategoryBuilder<T> builder(Class<T> recipeClass) {
        return new CategoryBuilder<>(recipeClass);
    }

    private static final class FunctionalStorageHook {
        private static void registerItemSubtypes(ISubtypeRegistration registration) {
            FunctionalStorageJEICompat.registerItemSubtypes(registration);
        }
    }

    private class CategoryBuilder<T extends Recipe<?>> extends Builder<T> {
        public CategoryBuilder(Class<? extends T> recipeClass) {
            super(recipeClass);
        }

        @Override
        public CCBRecipeCategory<T> build(ResourceLocation id, Factory<T> factory) {
            CCBRecipeCategory<T> category = super.build(id, factory);
            allCategories.add(category);
            return category;
        }
    }
}
