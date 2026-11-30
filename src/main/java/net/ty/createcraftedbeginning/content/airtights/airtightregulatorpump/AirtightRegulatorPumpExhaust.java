package net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.flow.GasFlowForces;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightRegulatorPumpExhaust {
    private final AirtightRegulatorPumpBlockEntity pump;
    private GasReleaseState releaseState = new GasReleaseState();

    AirtightRegulatorPumpExhaust(AirtightRegulatorPumpBlockEntity pump) {
        this.pump = pump;
    }

    void release(ServerLevel level, GasStack gas, long sourcePressurePa) {
        BlockPos pos = pump.getBlockPos();
        long exhaustPressurePa = Math.max(sourcePressurePa, AtmosphereStateResolver.resolve(level, pos).pressurePa());
        GasReleaseRequest request = GasReleaseRequest.radial(gas, pos, GasReleaseCause.ATMOSPHERIC_OUTLET, exhaustPressurePa);
        GasReleaseService.release(level, request, releaseState, GasFlowForces::reliefOutline);
        pump.setChanged();
    }

    void read(CompoundTag tag, Provider provider) {
        releaseState = GasReleaseState.read(tag, provider);
    }

    CompoundTag write(Provider provider) {
        return releaseState.write(provider);
    }
}
