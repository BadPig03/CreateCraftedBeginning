package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystMirrorAimControls {
    private static final int PREVIEW_INTERVAL = 5;
    private static final int REVALIDATION_INTERVAL = 20;
    private static final int RESPONSE_TIMEOUT = 60;
    private static final int INSTRUCTION_DURATION_TICKS = 40;
    private static final double SAME_TARGET_TOLERANCE_SQUARED = 1.0E-16;

    private static @Nullable AmethystMirrorBlockEntity selectedMirror;
    private static @Nullable BlockHitResult target;
    private static @Nullable BlockHitResult rawTarget;
    private static @Nullable BlockHitResult requestedTarget;
    private static AmethystMirrorAimStatus status = AmethystMirrorAimStatus.NO_TARGET;
    private static @Nullable AmethystMirrorAimResult preview;
    private static int requestId;
    private static int cooldown;
    private static int refreshTicks;
    private static int waitingTicks;
    private static int instructionTicks;
    private static boolean waiting;
    private static boolean applying;

    private AmethystMirrorAimControls() {
    }

    static boolean isSelecting() {
        return selectedMirror != null;
    }

    static boolean click(Minecraft minecraft, LocalPlayer player) {
        ClientLevel level = minecraft.level;
        if (level == null) {
            return false;
        }

        boolean sneaking = player.isShiftKeyDown();
        AmethystMirrorBlockEntity mirror = selectedMirror;
        if (mirror == null) {
            if (sneaking || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != Type.BLOCK) {
                return false;
            }

            BlockPos pos = hit.getBlockPos();
            if (!player.canInteractWithBlock(pos, 1) || !(level.getBlockEntity(pos) instanceof AmethystMirrorBlockEntity found) || SubLevelBridge.resolve(level, pos).inSubLevel()) {
                return false;
            }

            AmethystMirrorControls.beginAim(found);
            selectedMirror = found;
            CatnipServices.NETWORK.sendToServer(new AmethystMirrorSelectionPacket(level.dimension().location(), pos, hit.getLocation()));
            instructionTicks = INSTRUCTION_DURATION_TICKS;
            updateTarget(level, player);
            return true;
        }

        if (sneaking) {
            clear();
            player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(AmethystMirrorAimStatus.CANCELLED, false), true);
            return true;
        }

        if (applying) {
            return true;
        }

        updateTarget(level, player);
        if (selectedMirror == null || AmethystMirrorTargeting.getStatus(level, mirror.getBlockPos(), target) != AmethystMirrorAimStatus.READY) {
            return true;
        }

        request(level, true);
        player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(status, instructionTicks > 0), true);
        return true;
    }

    static void tick(ClientLevel level, LocalPlayer player) {
        refreshTicks++;
        if (instructionTicks > 0) {
            instructionTicks--;
        }
        if (cooldown > 0) {
            cooldown--;
        }
        if (waiting && ++waitingTicks >= RESPONSE_TIMEOUT) {
            if (applying) {
                clear();
                player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(AmethystMirrorAimStatus.CONFIRM_TIMEOUT, false), true);
                return;
            }

            waiting = false;
            requestId++;
            preview = null;
            status = AmethystMirrorAimStatus.CHECKING;
        }
        updateTarget(level, player);
        AmethystMirrorBlockEntity mirror = selectedMirror;
        if (mirror == null) {
            return;
        }

        if (!applying && !waiting && cooldown == 0 && (preview == null || refreshTicks >= REVALIDATION_INTERVAL) && AmethystMirrorTargeting.getStatus(level, mirror.getBlockPos(), target) == AmethystMirrorAimStatus.READY) {
            request(level, false);
        }
        AmethystMirrorAimOutlineRenderer.tick(preview);
    }

    static void accept(AmethystMirrorAimReplyPacket reply, LocalPlayer player) {
        AmethystMirrorBlockEntity mirror = selectedMirror;
        Level level = player.level();
        if (mirror == null || mirror.isRemoved() || mirror.getLevel() != level || !level.dimension().location().equals(reply.dimension()) || !mirror.getBlockPos().equals(reply.pos()) || requestId != reply.requestId() || !waiting) {
            return;
        }

        waiting = false;
        applying = false;
        preview = reply.result();
        status = preview.status();
        Quaternionf rotation = preview.rotation();
        if (reply.applied() && rotation != null) {
            selectedMirror = null;
            clear();
            AmethystMirrorControls.previewRotation(mirror, rotation);
            player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(AmethystMirrorAimStatus.SUBMITTED, false), true);
            return;
        }

        player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(status, instructionTicks > 0), true);
    }

    static void render(ClientLevel level, float partialTick) {
        AmethystMirrorBlockEntity mirror = selectedMirror;
        if (mirror == null) {
            return;
        }

        AmethystMirrorAimOutlineRenderer.render(level, partialTick, mirror.getBlockPos(), target, status == AmethystMirrorAimStatus.READY);
    }

    static void clear() {
        AmethystMirrorBlockEntity mirror = selectedMirror;
        if (mirror != null) {
            Minecraft minecraft = Minecraft.getInstance();
            ClientLevel level = minecraft.level;
            if (level != null && mirror.getLevel() == level && minecraft.getConnection() != null) {
                CatnipServices.NETWORK.sendToServer(new AmethystMirrorSelectionPacket(level.dimension().location(), mirror.getBlockPos(), null));
            }
        }
        selectedMirror = null;
        target = null;
        rawTarget = null;
        requestedTarget = null;
        status = AmethystMirrorAimStatus.NO_TARGET;
        preview = null;
        requestId++;
        cooldown = 0;
        refreshTicks = 0;
        waitingTicks = 0;
        instructionTicks = 0;
        waiting = false;
        applying = false;
        AmethystMirrorAimOutlineRenderer.clear();
    }

    private static void updateTarget(ClientLevel level, LocalPlayer player) {
        AmethystMirrorBlockEntity mirror = selectedMirror;
        if (mirror == null) {
            return;
        }

        BlockPos pos = mirror.getBlockPos();
        if (mirror.isRemoved() || mirror.getLevel() != level || !AmethystMirrorTargeting.isWithinAimRange(player, pos)) {
            clear();
            return;
        }

        if (applying) {
            player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(status, instructionTicks > 0), true);
            return;
        }

        BlockHitResult next = AmethystMirrorTargeting.findTarget(level, player, pos);
        rawTarget = next;
        updatePreviewTarget(level, pos, AmethystMirrorTargeting.snap(level, player, next));
        player.displayClientMessage(AmethystMirrorDisplay.getAimStatus(status, instructionTicks > 0), true);
    }

    private static void updatePreviewTarget(ClientLevel level, BlockPos pos, @Nullable BlockHitResult next) {
        AmethystMirrorAimStatus basicStatus = AmethystMirrorTargeting.getStatus(level, pos, next);
        BlockHitResult previous = requestedTarget;
        boolean sameTarget = next != null && previous != null && next.getType() == previous.getType() && next.getBlockPos().equals(previous.getBlockPos()) && next.getDirection() == previous.getDirection() && next.isInside() == previous.isInside() && next.getLocation().distanceToSqr(previous.getLocation()) < SAME_TARGET_TOLERANCE_SQUARED;
        target = next;
        if (sameTarget && basicStatus == AmethystMirrorAimStatus.READY) {
            return;
        }

        preview = null;
        waiting = false;
        requestId++;
        status = basicStatus;
        if (basicStatus != AmethystMirrorAimStatus.READY) {
            requestedTarget = null;
            return;
        }

        status = AmethystMirrorAimStatus.CHECKING;
    }

    private static void request(ClientLevel level, boolean apply) {
        AmethystMirrorAimPacket packet = prepareRequest(level, apply);
        if (packet == null) {
            return;
        }

        CatnipServices.NETWORK.sendToServer(packet);
    }

    private static @Nullable AmethystMirrorAimPacket prepareRequest(ClientLevel level, boolean apply) {
        AmethystMirrorBlockEntity mirror = selectedMirror;
        BlockHitResult hit = target;
        if (mirror == null || hit == null || rawTarget == null) {
            return null;
        }

        BlockPos pos = mirror.getBlockPos();
        if (AmethystMirrorTargeting.getStatus(level, pos, hit) != AmethystMirrorAimStatus.READY) {
            return null;
        }

        Vec3 point = rawTarget.getLocation();
        waiting = true;
        applying = apply;
        if (apply) {
            instructionTicks = 0;
        }
        waitingTicks = 0;
        refreshTicks = 0;
        requestedTarget = hit;
        cooldown = PREVIEW_INTERVAL;
        requestId++;
        if (apply || preview == null) {
            status = AmethystMirrorAimStatus.CHECKING;
        }
        return new AmethystMirrorAimPacket(level.dimension().location(), pos, hit.getBlockPos(), point.x, point.y, point.z, hit.getLocation(), requestId, apply);
    }
}
