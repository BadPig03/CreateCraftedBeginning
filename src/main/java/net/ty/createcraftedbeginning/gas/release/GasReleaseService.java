package net.ty.createcraftedbeginning.gas.release;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseContext;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandler;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandlers;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.flow.GasFlowForces;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasReleaseService {
    private static final int CONTINUOUS_SOUND_PERIOD_TICKS = 20;
    private static final int CONTINUOUS_SOUND_PHASE_TICKS = 10;
    public static final long EFFECT_INTERVAL = 1000;

    private GasReleaseService() {
    }

    public static GasReleaseResult release(Level level, GasReleaseRequest request) {
        return release(level, request, false);
    }

    public static GasReleaseResult release(Level level, GasReleaseRequest request, boolean knockbackHandled) {
        GasStack gas = request.gas();
        GasReleaseContext context = createContext(level, request, gas);
        if (gas.isEmpty()) {
            return new GasReleaseResult(context, false, false);
        }

        if (!knockbackHandled) {
            GasFlowForces.release(context, false);
        }

        GasReleaseHandler releaseHandler = GasReleaseHandlers.resolve(gas, context.sourcePressurePa().orElse(GasPressure.REFERENCE_PRESSURE_PA));
        if (releaseHandler.shouldShowOutline()) {
            GasFlowForces.outline(context, false);
        }

        GasReleaseFeedback feedback = GasReleaseFeedback.of(context);
        boolean effectDue = gas.getAmount() >= releaseHandler.getEffectInterval(gas);
        applyFeedback(context, feedback, false);
        if (effectDue) {
            releaseHandler.apply(context);
        }

        return new GasReleaseResult(context, true, effectDue);
    }

    public static GasReleaseResult release(Level level, GasReleaseRequest request, GasReleaseState state) {
        return release(level, request, state, true);
    }

    public static GasReleaseResult release(Level level, GasReleaseRequest request, GasReleaseState state, boolean showAreaOutline) {
        if (!showAreaOutline) {
            return release(level, request, state, null);
        }

        return release(level, request, state, context -> GasFlowForces.outline(context, true));
    }

    public static GasReleaseResult release(Level level, GasReleaseRequest request, GasReleaseState state, @Nullable Consumer<GasReleaseContext> outline) {
        GasStack gas = request.gas();
        GasReleaseContext context = createContext(level, request, gas);
        if (gas.isEmpty()) {
            return new GasReleaseResult(context, false, false);
        }

        GasFlowForces.release(context, true);

        long gameTime = level.getGameTime();
        long sourcePressurePa = context.sourcePressurePa().orElse(GasPressure.REFERENCE_PRESSURE_PA);
        boolean feedbackDue = state.recordFeedback(gameTime);
        GasReleaseHandler releaseHandler = GasReleaseHandlers.resolve(gas, sourcePressurePa);
        boolean effectDue;
        try {
            effectDue = state.recordEffect(gas, sourcePressurePa, gas.getAmount(), gameTime, releaseHandler.getEffectInterval(gas), releaseHandler.getEffectCooldown(gas));
            if (feedbackDue) {
                applyFeedback(context, GasReleaseFeedback.of(context), true);
            }

            if (effectDue) {
                releaseHandler.apply(context);
            }
        }
        catch (RuntimeException | Error failure) {
            try {
                showContinuousOutline(releaseHandler, context, outline);
            }
            catch (RuntimeException | Error outlineFailure) {
                if (outlineFailure != failure) {
                    failure.addSuppressed(outlineFailure);
                }
            }

            throw failure;
        }

        showContinuousOutline(releaseHandler, context, outline);
        return new GasReleaseResult(context, feedbackDue, effectDue);
    }

    public static void releaseAll(Level level, List<GasReleaseRequest> releases) {
        releaseAll(level, releases, false);
    }

    public static void releaseAll(Level level, List<GasReleaseRequest> releases, boolean ruptureBlast) {
        Throwable first = null;
        for (GasReleaseRequest release : releases) {
            try {
                release(level, release, ruptureBlast && release.cause() == GasReleaseCause.RUPTURE);
            }
            catch (RuntimeException | Error failure) {
                if (first == null) {
                    first = failure;
                    continue;
                }

                if (first == failure) {
                    continue;
                }

                first.addSuppressed(failure);
            }
        }
        if (first instanceof RuntimeException failure) {
            throw failure;
        }
        if (first instanceof Error failure) {
            throw failure;
        }
    }

    @Internal
    public static GasReleaseContext createContext(Level level, GasReleaseRequest request) {
        return createContext(level, request, request.gas());
    }

    private static GasReleaseContext createContext(Level level, GasReleaseRequest request, GasStack gas) {
        BlockPos effectPos = request.effectPos();
        return new GasReleaseContext(level, gas, request.sourcePos(), effectPos, request.direction(), request.cause(), request.mode(), request.sourcePressurePa(), AtmosphereStateResolver.resolve(level, effectPos).pressurePa());
    }

    private static void showContinuousOutline(GasReleaseHandler handler, GasReleaseContext context, @Nullable Consumer<GasReleaseContext> outline) {
        if (outline == null || !handler.shouldShowOutline()) {
            return;
        }

        outline.accept(context);
    }

    private static void applyFeedback(GasReleaseContext context, GasReleaseFeedback feedback, boolean continuous) {
        Level level = context.level();
        if (continuous && level.getGameTime() % CONTINUOUS_SOUND_PERIOD_TICKS != CONTINUOUS_SOUND_PHASE_TICKS) {
            return;
        }

        CCBSoundEvents.GAS_DRAINAGE.playOnServer(level, context.sourcePos(), feedback.soundVolume(), feedback.soundPitch());
    }
}
