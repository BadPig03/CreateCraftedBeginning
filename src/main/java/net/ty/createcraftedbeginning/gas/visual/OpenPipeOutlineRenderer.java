package net.ty.createcraftedbeginning.gas.visual;

import com.simibubi.create.AllSpecialTextures;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseArea;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.flow.GasIntakeArea;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.visual.GasAreaOutline.Slot;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class OpenPipeOutlineRenderer {
    private static final int HOLD_TICKS = 6;
    private static final int FADE_TICKS = 4;
    private static final float FADE_END_BASE = 0.5F;
    private static final int INTAKE_COLOR = 0x78D8E8;
    private static final Vec3 HALF_BLOCK = new Vec3(0.5, 0.5, 0.5);
    private static final LinkedHashMap<Face, Sample> RECENT = new LinkedHashMap<>();
    private static final Map<Face, Display> DISPLAYED = new HashMap<>();
    private static long tick;

    private OpenPipeOutlineRenderer() {
    }

    @SubscribeEvent
    public static void onTick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }

        tick++;
        while (!RECENT.isEmpty() && RECENT.firstEntry().getValue().expires <= tick) {
            RECENT.pollFirstEntry();
        }

        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        boolean wearingGoggles = player != null && GogglesItem.isWearingGoggles(player);
        BlockPos selected = wearingGoggles ? selectedPos(minecraft) : null;
        if (selected != null && level != null && !RECENT.isEmpty()) {
            for (Direction direction : Iterate.directions) {
                trackSelected(level, new Face(selected, direction));
            }
            trackSelected(level, new Face(selected, null));
        }

        DISPLAYED.entrySet().removeIf(entry -> {
            Face face = entry.getKey();
            Display display = entry.getValue();
            Sample sample = RECENT.get(face);
            if (wearingGoggles && level == display.slot.level() && sample != null && sample.transport == display.transport && sample.exhaust == display.exhaust && sample.visible(level, face) && display.show(level, face, sample, face.pos.equals(selected))) {
                return false;
            }

            Outliner.getInstance().remove(display.slot);
            return true;
        });
    }

    @SubscribeEvent
    public static void onUnload(Unload event) {
        if (!(event.getLevel() instanceof ClientLevel)) {
            return;
        }

        DISPLAYED.clear();
        RECENT.clear();
    }

    static void receive(LocalPlayer player, OpenPipeOutlinePacket packet) {
        ClientLevel level = (ClientLevel) player.level();
        BlockPos pos = packet.pos();
        if (packet.amount() <= 0 || !level.dimension().location().equals(packet.dimension()) || isChunkUnloaded(level, pos)) {
            return;
        }

        GasTransportBehaviour transport = GasConnectionResolver.getTransportBehaviour(level, pos);
        Direction direction = packet.face();
        Optional<Integer> releaseColor = packet.releaseColor();
        if (transport == null || direction == null && (releaseColor.isEmpty() || !(level.getBlockEntity(pos) instanceof AirtightRegulatorPumpBlockEntity))) {
            return;
        }

        Vec3 normal = direction == null ? Vec3.ZERO : Vec3.atLowerCornerOf(direction.getNormal());
        boolean exhaust = releaseColor.isPresent();
        AABB bounds = exhaust ? GasReleaseArea.fromPressure(OptionalLong.of(packet.pressurePa())).bounds(Vec3.ZERO, HALF_BLOCK, normal) : GasIntakeArea.bounds(HALF_BLOCK, normal);
        RECENT.putLast(new Face(pos, direction), new Sample(transport, exhaust, releaseColor.orElse(INTAKE_COLOR), bounds, tick + HOLD_TICKS));
    }

    private static void trackSelected(ClientLevel level, Face face) {
        Sample sample = RECENT.get(face);
        if (sample == null) {
            return;
        }

        Display previous = DISPLAYED.get(face);
        if (previous != null && previous.transport == sample.transport && previous.exhaust == sample.exhaust) {
            return;
        }

        LerpedFloat fadeBase = LerpedFloat.linear().chase(FADE_END_BASE, (1 - FADE_END_BASE) / FADE_TICKS, Chaser.LINEAR);
        Slot slot = new Slot(level, face.pos, Optional.ofNullable(face.direction), true);
        DISPLAYED.put(face, new Display(slot, sample.transport, sample.exhaust, fadeBase));
    }

    private static boolean isChunkUnloaded(ClientLevel level, BlockPos pos) {
        return !level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private static boolean matchesCurrentFlowDirection(Face face, Sample sample) {
        Sample current = RECENT.get(face);
        return current != null && current.transport == sample.transport && current.exhaust == sample.exhaust;
    }

    private static @Nullable BlockPos selectedPos(Minecraft minecraft) {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != Type.BLOCK) {
            return null;
        }

        return hit.getBlockPos();
    }

    private record Face(BlockPos pos, @Nullable Direction direction) {}

    private record Display(Slot slot, GasTransportBehaviour transport, boolean exhaust, LerpedFloat fadeBase) {
        private boolean show(ClientLevel level, Face face, Sample sample, boolean selected) {
            if (selected) {
                fadeBase.startWithValue(1);
            }
            else {
                fadeBase.updateChaseTarget(FADE_END_BASE);
                fadeBase.tickChaser();
                if (fadeBase.settled()) {
                    return false;
                }
            }

            GasAreaOutline.show(slot, sample.bounds, sample.color, exhaust ? AllSpecialTextures.CHECKERED : AllSpecialTextures.THIN_CHECKERED, !exhaust, () -> sample.visible(level, face) && matchesCurrentFlowDirection(face, sample), fadeBase);
            return true;
        }
    }

    private record Sample(GasTransportBehaviour transport, boolean exhaust, int color, AABB bounds, long expires) {
        private boolean visible(ClientLevel level, Face face) {
            if (expires <= tick || transport.getWorld() != level || isChunkUnloaded(level, face.pos) || face.direction != null && isChunkUnloaded(level, face.pos.relative(face.direction))) {
                return false;
            }

            BlockEntity pipe = level.getBlockEntity(face.pos);
            if (exhaust) {
                if (!CCBConfig.client().outlines.showGasReleaseAreas.get()) {
                    return false;
                }
            }
            else if (!CCBConfig.client().outlines.showGasIntakeAreas.get()) {
                return false;
            }

            return pipe != null && !pipe.isRemoved() && GasConnectionResolver.getTransportBehaviour(level, face.pos) == transport && (face.direction == null || transport.isConnectionFaceEnabled(pipe.getBlockState(), face.direction));
        }
    }
}
