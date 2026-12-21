package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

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
        return clip(polygon, inside, null, 0);
    }

    static List<Vec3> clip(List<Vec3> polygon, ToDoubleFunction<Vec3> inside, @Nullable Axis axis, double coordinate) {
        if (polygon.isEmpty()) {
            return polygon;
        }

        List<Vec3> result = null;
        Vec3 previous = polygon.getLast();
        double previousValue = inside.applyAsDouble(previous);
        int count = polygon.size();
        for (int i = 0; i < count; i++) {
            Vec3 current = polygon.get(i);
            double currentValue = inside.applyAsDouble(current);
            if (previousValue >= 0 != currentValue >= 0) {
                if (result == null) {
                    result = new ArrayList<>(count + 1);
                    if (previousValue >= 0) {
                        for (int j = 0; j < i; j++) {
                            result.add(polygon.get(j));
                        }
                    }
                }
                if (previousValue < 0 && currentValue > 0 || previousValue > 0 && currentValue < 0) {
                    Vec3 crossing = previous.lerp(current, previousValue / (previousValue - currentValue));
                    if (axis != null) {
                        crossing = crossing.with(axis, coordinate);
                    }
                    result.add(crossing);
                }
            }
            if (result != null && currentValue >= 0) {
                result.add(current);
            }
            previous = current;
            previousValue = currentValue;
        }
        if (result == null) {
            return previousValue >= 0 ? polygon : List.of();
        }

        return result;
    }
}
