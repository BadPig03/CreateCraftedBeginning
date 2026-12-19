package net.ty.createcraftedbeginning.registry;

import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressInteractionPoint.ForgingPressType;
import net.ty.createcraftedbeginning.content.airtights.airtighthatch.AirtightHatchInteractionPoint.AirtightHatchType;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleInteractionPoint.ReactorKettleType;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.GasPackagerInteractionPoint.GasPackagerType;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberInteractionPoint.BreezeChamberType;
import net.ty.createcraftedbeginning.content.breezes.breezecooler.BreezeCoolerInteractionPoint.BreezeCoolerType;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerInteractionPoint.MagmaCubeBurnerType;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageInteractionPointType;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBArmInteractionPointTypes {
    private static final DeferredRegister<ArmInteractionPointType> TYPES = DeferredRegister.create(CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE, CCBAPI.MOD_ID);

    static {
        register("magma_cube_burner", new MagmaCubeBurnerType());
        register("breeze_cooler", new BreezeCoolerType());
        register("breeze_chamber", new BreezeChamberType());
        register("airtight_reactor_kettle", new ReactorKettleType());
        register("airtight_forging_press", new ForgingPressType());
        register("airtight_hatch", new AirtightHatchType());
        register("gas_packager", new GasPackagerType());
        register("amethyst_capture_cage", new AmethystCaptureCageInteractionPointType());
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    private static void register(String key, ArmInteractionPointType type) {
        TYPES.register(key, () -> type);
    }
}
