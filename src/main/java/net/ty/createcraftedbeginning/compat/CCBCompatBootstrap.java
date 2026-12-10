package net.ty.createcraftedbeginning.compat;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.ty.createcraftedbeginning.compat.createdragonsplus.CreateDragonsPlusCompat;
import net.ty.createcraftedbeginning.compat.curios.CuriosCompat;
import net.ty.createcraftedbeginning.compat.dndesires.DnDesiresCompat;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidLogisticsGaugeCompat;
import net.ty.createcraftedbeginning.compat.fluidlogistics.GasGaugeClientCompat;
import net.ty.createcraftedbeginning.compat.fluidlogistics.GasPackageResourceType;
import net.ty.createcraftedbeginning.compat.functionalstorage.FunctionalStorageCompat;
import net.ty.createcraftedbeginning.compat.functionalstorage.client.FunctionalStorageClientCompat;
import net.ty.createcraftedbeginning.compat.jei.CCBJEICompat;
import net.ty.createcraftedbeginning.compat.sable.MultiblockAssemblyCompat;
import net.ty.createcraftedbeginning.compat.sable.SableSubLevelCompat;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasGaugeItem;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBCompatBootstrap {
    private static final DefaultArtifactVersion GAS_RESOURCE_API_VERSION = new DefaultArtifactVersion("1.3.3");
    private static volatile boolean gasPackageResourceRegistered;

    private CCBCompatBootstrap() {
    }

    public static boolean hasFactoryGaugeApi() {
        return ModList.get().getModContainerById(CCBCompatMods.CREATE_FLUID_LOGISTICS.id()).filter(container -> container.getModInfo().getVersion().compareTo(GAS_RESOURCE_API_VERSION) >= 0).isPresent();
    }

    public static boolean hasActiveGasPackageTooltip() {
        return gasPackageResourceRegistered && GasPackageResourceType.isResourceApiReady();
    }

    public static Item createGasGaugeItem(Properties properties) {
        if (hasFactoryGaugeApi()) {
            return FluidLogisticsGaugeCompat.createGaugeItem(properties);
        }

        return new GasGaugeItem(properties);
    }

    public static FactoryPanelBehaviour newOrdinaryPanel(FactoryPanelBlockEntity host, PanelSlot slot) {
        if (hasFactoryGaugeApi()) {
            return FluidLogisticsGaugeCompat.newOrdinaryPanel(host, slot);
        }

        return new FactoryPanelBehaviour(host, slot);
    }

    public static void initialize() {
        CCBCompatMods.CREATE_DRAGONS_PLUS.executeIfInstalled(() -> CreateDragonsPlusCompat::register);
        CCBCompatMods.CURIOS.executeIfInstalled(() -> CuriosCompat::register);
        CCBCompatMods.DNDESIRES.executeIfInstalled(() -> DnDesiresCompat::register);
        if (hasFactoryGaugeApi()) {
            GasPackageResourceType.register();
            gasPackageResourceRegistered = true;
        }
        CCBCompatMods.SABLE.executeIfInstalled(() -> SableSubLevelCompat::register);
        CCBCompatMods.FUNCTIONAL_STORAGE.executeIfInstalled(() -> FunctionalStorageHook::register);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        CCBCompatMods.CURIOS.executeIfInstalled(() -> {
            CuriosHook.registerCapabilities(event);
            return () -> {};
        });
        CCBCompatMods.FUNCTIONAL_STORAGE.executeIfInstalled(() -> {
            FunctionalStorageHook.registerCapabilities(event);
            return () -> {};
        });
    }

    public static void commonSetup(FMLCommonSetupEvent event) {
        if (CCBCompatMods.SIMULATED.isLoaded()) {
            event.enqueueWork(MultiblockAssemblyCompat::register);
        }
        CCBCompatMods.JEI.executeIfInstalled(() -> {
            event.enqueueWork(JEIHook::registerMysteriousItemConversions);
            return () -> {};
        });
    }

    public static void registerClientListeners(IEventBus modEventBus) {
        if (hasFactoryGaugeApi()) {
            GasGaugeClientCompat.registerModels();
        }
        CCBCompatMods.FUNCTIONAL_STORAGE.executeIfInstalled(() -> {
            FunctionalStorageClientHook.registerListeners(modEventBus);
            return () -> {};
        });
    }

    private static final class CuriosHook {
        private static void registerCapabilities(RegisterCapabilitiesEvent event) {
            CuriosCompat.registerCapabilities(event);
        }
    }

    private static final class FunctionalStorageHook {
        private static void register() {
            FunctionalStorageCompat.register();
        }

        private static void registerCapabilities(RegisterCapabilitiesEvent event) {
            FunctionalStorageCompat.registerCapabilities(event);
        }
    }

    private static final class FunctionalStorageClientHook {
        private static void registerListeners(IEventBus modEventBus) {
            modEventBus.addListener(FunctionalStorageClientCompat::registerClientExtensions);
            modEventBus.addListener(FunctionalStorageClientCompat::registerRenderers);
        }
    }

    private static final class JEIHook {
        private static void registerMysteriousItemConversions() {
            CCBJEICompat.registerMysteriousItemConversions();
        }
    }
}
