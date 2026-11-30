package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.PipePageStorage.Run;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeSpanTopologyGuard {
    private final ArrayDeque<Runnable> deferredChanges = new ArrayDeque<>();
    private @Nullable Span firstProtectedSpan;
    private @Nullable Span secondProtectedSpan;
    private @Nullable Span middleProtectedSpan;

    void protectSpans(LocalGasNode first, @Nullable LocalGasNode second, @Nullable LocalGasNode middle) {
        if (hasProtectedSpans()) {
            throw new IllegalStateException("Cannot protect shared pipe spans: a gas exchange already holds them.");
        }

        Span firstSpan = first.span();
        Span secondSpan = null;
        if (second != null) {
            secondSpan = second.span();
        }

        firstProtectedSpan = firstSpan;
        secondProtectedSpan = secondSpan;
        middleProtectedSpan = middle == null ? null : middle.span();
    }

    boolean hasProtectedSpans() {
        return firstProtectedSpan != null || secondProtectedSpan != null || middleProtectedSpan != null;
    }

    boolean hasNoDeferredChanges() {
        return deferredChanges.isEmpty();
    }

    boolean deferIfAffectsProtectedSpan(Set<PipePageRuntime> affectedPages, Runnable change) {
        for (PipePageRuntime page : affectedPages) {
            PipePageStorage storage = page.storage;
            if (isOutsideProtectedSpans(storage.run(0)) && isOutsideProtectedSpans(storage.run(storage.length - 1))) {
                continue;
            }

            deferredChanges.addLast(change);
            return true;
        }

        return false;
    }

    @Nullable Throwable releaseSpansAndReplay(@Nullable Throwable exchangeFailure, @Nullable Throwable pageFailure) {
        firstProtectedSpan = null;
        secondProtectedSpan = null;
        middleProtectedSpan = null;
        Throwable replayFailure = null;
        while (!deferredChanges.isEmpty()) {
            try {
                deferredChanges.removeFirst().run();
            }
            catch (RuntimeException | Error failure) {
                if (failure == exchangeFailure || failure == pageFailure || failure == replayFailure) {
                    continue;
                }

                if (replayFailure == null) {
                    replayFailure = failure;
                    continue;
                }

                replayFailure.addSuppressed(failure);
            }
        }

        return replayFailure;
    }

    private boolean isOutsideProtectedSpans(@Nullable Run run) {
        if (run == null) {
            return true;
        }

        Span span = run.span();
        return span == null || span != firstProtectedSpan && span != secondProtectedSpan && span != middleProtectedSpan;
    }
}
