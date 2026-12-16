package net.ty.createcraftedbeginning.registry;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries.Keys;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBAttachmentTypes {
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(Keys.ATTACHMENT_TYPES, CCBAPI.MOD_ID);
    public static final Supplier<AttachmentType<Boolean>> CHESTPLATE_EXHAUST = TYPES.register("chestplate_exhaust", () -> AttachmentType.builder(() -> true).sync(ByteBufCodecs.BOOL).build());
    public static final Supplier<AttachmentType<Boolean>> COLLECTOR_DAYLIGHT = TYPES.register("collector_daylight", () -> AttachmentType.builder(() -> false).build());

    private CCBAttachmentTypes() {
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }
}
