package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class LaserPlayback {
    private static final Map<BlockPos, Baseline> BASES = new HashMap<>();
    private static final Map<BlockPos, LaserFrame> FAST = new HashMap<>();
    private static @Nullable ClientLevel world;
    private static long session;
    private static long completed;

    private LaserPlayback() {
    }

    static void receive(ClientLevel level, LaserUpdatePacket packet) {
        if (world != level || packet.session() > session) {
            reset();
            world = level;
            session = packet.session();
        }
        if (packet.session() != session || packet.sequence() <= completed) {
            return;
        }

        BlockPos pos = packet.source();
        Baseline old = BASES.get(pos);
        if (old == null || packet.sequence() > old.sequence) {
            apply(level, pos, packet, old);
        }
        if (packet.last()) {
            completed = packet.sequence();
            PacketDistributor.sendToServer(new LaserReceiptPacket(session, completed, null));
        }
    }

    static void retireFast(ClientLevel level, BlockPos pos) {
        LaserFrame previous = FAST.remove(pos);
        if (previous != null) {
            remove(level, previous, LaserFrame.EMPTY);
        }
    }

    static void reload() {
        ClientLevel level = world;
        if (level == null || FAST.isEmpty()) {
            return;
        }

        Map<BlockPos, LaserFrame> previous = Map.copyOf(FAST);
        previous.keySet().forEach(pos -> retireFast(level, pos));
        previous.forEach((pos, frame) -> {
            Baseline base = BASES.get(pos);
            if (base != null && frame == base.frame) {
                publish(level, pos, frame, base.brightness);
            }
        });
    }

    private static void apply(ClientLevel level, BlockPos pos, LaserUpdatePacket packet, @Nullable Baseline old) {
        LaserPatch patch = packet.patch();
        if (patch == null) {
            BASES.remove(pos);
            AxialLaserDisplay.remove(level, pos);
            retireFast(level, pos);
            return;
        }

        long base = packet.base();
        if (base != 0 && (old == null || base != old.sequence || packet.instance() != old.instance)) {
            PacketDistributor.sendToServer(new LaserReceiptPacket(session, packet.sequence(), pos));
            return;
        }

        LaserFrame frame = patch.apply(base == 0 ? LaserFrame.EMPTY : old.frame);
        if (old != null && packet.instance() != old.instance) {
            AxialLaserDisplay.remove(level, pos);
            retireFast(level, pos);
        }
        BASES.put(pos, new Baseline(packet.sequence(), packet.instance(), frame, packet.brightness()));
        if (frame.optical() != null || !frame.pieces().isEmpty() && frame.pieces().values().iterator().next() instanceof AxialLaserPacket) {
            AxialLaserDisplay.replace(level, pos, frame, packet.brightness(), packet.pose());
            return;
        }

        AxialLaserDisplay.remove(level, pos);
        publish(level, pos, frame, packet.brightness());
    }

    private static void publish(ClientLevel level, BlockPos pos, LaserFrame frame, short brightness) {
        LaserFrame previous = FAST.put(pos, frame);
        if (previous != null) {
            remove(level, previous, frame);
        }
        for (Entry<Long, LaserPiece> entry : frame.pieces().entrySet()) {
            LaserPiece piece = entry.getValue();
            if (previous == null || !piece.equals(previous.pieces().get(entry.getKey()))) {
                switch (piece) {
                    case StraightLaserSpanPacket straight -> StraightLaserRenderer.receive(level, straight);
                    case MirrorLaserPacket mirror -> MirrorLaserRenderer.receive(level, mirror);
                    case LensLaserPacket lens -> LensAndFoldedBeamDisplay.receive(level, lens);
                    case FoldedLaserPacket folded -> LensAndFoldedBeamDisplay.receive(level, folded);
                    default -> throw new IllegalArgumentException("Unexpected laser piece: " + piece);
                }
            }

            long column = entry.getKey();
            StraightLaserRenderer.tint(level, pos, column, brightness);
            MirrorLaserRenderer.tint(level, pos, column, brightness);
            LensAndFoldedBeamDisplay.tint(level, pos, column, brightness);
        }
        ImpactPacket impact = frame.impact();
        if (impact != null) {
            ImpactPacket tinted = new ImpactPacket(impact.dimension(), pos, impact.column(), impact.site(), brightness);
            ImpactSparks.receive(level, tinted);
            WallSpots.receive(level, tinted);
        }
    }

    private static void remove(ClientLevel level, LaserFrame previous, LaserFrame next) {
        for (Entry<Long, LaserPiece> entry : previous.pieces().entrySet()) {
            LaserPiece replacement = next.pieces().get(entry.getKey());
            LaserPiece old = entry.getValue();
            if (replacement != null && old.getClass() == replacement.getClass()) {
                continue;
            }

            switch (old) {
                case StraightLaserSpanPacket p -> StraightLaserRenderer.receive(level, new StraightLaserSpanPacket(p.dimension(), p.source(), p.facing(), p.start(), (short) 0, new BeamBoundary(BeamTip.NONE)));
                case MirrorLaserPacket p -> MirrorLaserRenderer.receive(level, new MirrorLaserPacket(p.dimension(), p.source(), p.column(), List.of(), p.mountedDirect()));
                case LensLaserPacket p -> LensAndFoldedBeamDisplay.receive(level, new LensLaserPacket(p.dimension(), p.source(), p.column(), p.facing(), List.of()));
                case FoldedLaserPacket p -> LensAndFoldedBeamDisplay.receive(level, new FoldedLaserPacket(p.dimension(), p.source(), p.column(), List.of(), p.anchor(), null, List.of()));
                default -> throw new IllegalArgumentException("Unexpected laser piece: " + old);
            }
        }
        ImpactPacket impact = previous.impact();
        if (impact != null && !impact.equals(next.impact())) {
            ImpactPacket remove = new ImpactPacket(impact.dimension(), impact.source(), impact.column(), null, ImpactPacket.REMOVE);
            ImpactSparks.receive(level, remove);
            WallSpots.receive(level, remove);
        }
    }

    @SubscribeEvent
    private static void onUnload(Unload event) {
        if (event.getLevel() == world) {
            reset();
        }
    }

    private static void reset() {
        if (world != null) {
            BASES.keySet().forEach(pos -> AxialLaserDisplay.remove(world, pos));
            FAST.values().forEach(frame -> remove(world, frame, LaserFrame.EMPTY));
        }
        BASES.clear();
        FAST.clear();
        world = null;
        session = 0;
        completed = 0;
    }

    private record Baseline(long sequence, long instance, LaserFrame frame, short brightness) {
    }
}
