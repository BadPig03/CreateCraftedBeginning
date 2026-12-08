package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class BeamPolygon {
    private BeamPolygon() {
    }

    public static List<Vec3> clip(List<Vec3> polygon, ToDoubleFunction<Vec3> inside) {
        if (polygon.isEmpty()) {
            return polygon;
        }

        List<Vec3> result = new ArrayList<>();
        Vec3 previous = polygon.getLast();
        double previousValue = inside.applyAsDouble(previous);
        for (Vec3 current : polygon) {
            double currentValue = inside.applyAsDouble(current);
            if (previousValue < 0 && currentValue > 0 || previousValue > 0 && currentValue < 0) {
                result.add(previous.lerp(current, previousValue / (previousValue - currentValue)));
            }
            if (currentValue >= 0) {
                result.add(current);
            }
            previous = current;
            previousValue = currentValue;
        }
        return result;
    }
}
