package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public record BeamWidthProfile(double signedWidth, double slope) {
    public static final int PIXELS_PER_BLOCK = 16;
    public static final double OUTER_SCALE = 4;
    static final double PIXEL = 1.0 / PIXELS_PER_BLOCK;
    private static final double MIN_WIDTH = PIXEL / 2;

    public static final BeamWidthProfile ONE_PIXEL = new BeamWidthProfile(PIXEL, 0);

    public BeamWidthProfile {
        if (!Double.isFinite(signedWidth) || !Double.isFinite(slope)) {
            throw new IllegalArgumentException("Expected a finite signed beam width and width slope, got " + signedWidth + " and " + slope + '.');
        }
    }

    public static double crossingReach(double width, double slope, double depthPerWidth) {
        double minimumReach = depthPerWidth * MIN_WIDTH;
        double widthAtMinimumReach = width + slope * minimumReach;
        if (Math.abs(widthAtMinimumReach) < MIN_WIDTH) {
            return minimumReach;
        }

        double sign = Math.copySign(1, widthAtMinimumReach);
        double separation = 1 - sign * depthPerWidth * slope;
        if (separation <= 0) {
            return Double.POSITIVE_INFINITY;
        }

        return Math.max(minimumReach, sign * depthPerWidth * width / separation);
    }

    public double widthAt(double distance) {
        return Math.max(MIN_WIDTH, Math.abs(signedWidthAt(distance)));
    }

    public double visualWidthAt(double distance) {
        if (slope == 0) {
            return widthAt(0);
        }

        if (distance == -signedWidth / slope) {
            return 0;
        }

        return Math.abs(signedWidthAt(distance));
    }

    public List<Span> spans(double range) {
        return spans(range, MIN_WIDTH);
    }

    public List<Span> visualSpans(double range) {
        return spans(range, 0);
    }

    boolean expandsFromStart() {
        return signedWidth * slope >= 0;
    }

    double envelopeWidth(double distance) {
        if (!expandsFromStart()) {
            return widthAt(distance);
        }

        return Math.max(widthAt(distance), OUTER_SCALE * visualWidthAt(distance));
    }

    BeamWidthProfile scaled(double scale) {
        double width = slope == 0 ? Math.copySign(widthAt(0), signedWidth) : signedWidth;
        return new BeamWidthProfile(width * scale, slope * scale);
    }

    double signedWidthAt(double distance) {
        return signedWidth + slope * distance;
    }

    private List<Span> spans(double range, double minimumWidth) {
        if (slope == 0) {
            return List.of(new Span(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, widthAt(0), 0));
        }

        double sign = Math.copySign(1, slope);
        double minimumStart = (-sign * minimumWidth - signedWidth) / slope;
        double minimumEnd = (sign * minimumWidth - signedWidth) / slope;
        List<Span> spans = new ArrayList<>(3);
        if (minimumStart >= 0) {
            spans.add(new Span(Double.NEGATIVE_INFINITY, minimumStart, -sign * signedWidth, -sign * slope));
        }
        if (minimumWidth > 0 && minimumEnd >= 0 && minimumStart <= range) {
            spans.add(new Span(minimumStart, minimumEnd, minimumWidth, 0));
        }
        if (minimumEnd <= range) {
            spans.add(new Span(minimumEnd, Double.POSITIVE_INFINITY, sign * signedWidth, sign * slope));
        }
        return List.copyOf(spans);
    }

    public record Span(double from, double to, double intercept, double slope) {
    }
}
