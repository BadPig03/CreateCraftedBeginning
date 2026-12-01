package net.ty.createcraftedbeginning.mixin.common.accessor;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConfigurationPacket;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import net.minecraft.MethodsReturnNonnullByDefault;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Mixin(value = FactoryPanelConfigurationPacket.class, remap = false)
public interface FactoryPanelConfigurationPacketAccessor {
    @Accessor("position")
    FactoryPanelPosition ccb$getPosition();
}
