package net.ty.createcraftedbeginning.content.end.endwarpgate.trains;

import com.simibubi.create.content.contraptions.render.ClientContraption;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import net.minecraft.MethodsReturnNonnullByDefault;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface GateCarriageAccess {
    ClientContraption ccb$createCarriageView(CarriageContraption contraption, boolean spawnedAtEndGate);
}
