package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.laser.exposure.OpticalExposure;
import net.ty.createcraftedbeginning.content.opticalpower.laser.exposure.OpticalIllumination;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record ChamberIllumination(List<OpticalExposure> inputs, int portMask, int targetProgress, double fluxLm) {
    static final ChamberIllumination DARK = new ChamberIllumination(List.of(), 0, 0, 0);

    ChamberIllumination {
        inputs = List.copyOf(inputs);
    }

    static ChamberIllumination measure(List<OpticalExposure> inputs) {
        if (inputs.isEmpty()) {
            return DARK;
        }

        OpticalIllumination illumination = new OpticalIllumination();
        List<PhotothermalChamberPort> ports = PhotothermalChamberPort.getPorts();
        VoxelShape laserShape = PhotothermalChamberPort.getLaserShape();
        for (OpticalExposure exposure : inputs) {
            for (PhotothermalChamberPort port : ports) {
                illumination.add(exposure, port.ordinal(), port.getReceivingShape(), laserShape);
            }
        }
        int mask = 0;
        for (PhotothermalChamberPort port : ports) {
            if (illumination.getQualifiedArea(port.ordinal(), 0) <= 0) {
                continue;
            }

            mask |= port.getMask();
        }
        return new ChamberIllumination(inputs, mask, PhotothermalHeatState.resolveTargetHeatProgress(illumination), illumination.getFluxLm());
    }

    boolean matches(List<OpticalExposure> current) {
        int count = inputs.size();
        if (count != current.size()) {
            return false;
        }

        for (int index = 0; index < count; index++) {
            OpticalExposure cached = inputs.get(index);
            OpticalExposure incoming = current.get(index);
            if (cached.absorbedFluxLm() != incoming.absorbedFluxLm() || !cached.incident().equals(incoming.incident()) || !cached.localFrame().equals(incoming.localFrame()) || cached.hit().localHit().getDirection() != incoming.hit().localHit().getDirection() || !cached.contactPatches().equals(incoming.contactPatches()) || !Objects.equals(cached.terminal(), incoming.terminal())) {
                return false;
            }
        }
        return true;
    }
}
