package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.IdentityHashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SegmentGasNetworkContext {
    final PipeSpanTopologyGuard topologyGuard = new PipeSpanTopologyGuard();
    final StraightPipeSpans spans = new StraightPipeSpans();
    final PipeTopologyForest topology = new PipeTopologyForest();
    final DimensionGasWorkQueue workQueue = new DimensionGasWorkQueue();
    final StraightPipeInflow straightInflow = new StraightPipeInflow();
    final Map<PipePageRuntime, PipePageBinding> bindings = new IdentityHashMap<>();
}
