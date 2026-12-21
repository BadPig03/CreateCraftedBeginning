package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.andesite.bellows.BellowsProcessingSerialization.ClientUpdate;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import net.ty.createcraftedbeginning.registry.CCBSoundEvents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

import static com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult.HOLD;
import static com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult.PASS;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BellowsProcessing extends BeltProcessingBehaviour {
    private static final int HALF_CYCLE = PressingBehaviour.CYCLE / 2;
    private static final int PRESS_SPEED_RANGE_RPM = 512;
    private static final int MAX_PRESS_STEP = 60;
    private static final float CENTERED_ITEM_RANGE = 0.51f;

    private final BellowsBlockEntity bellows;
    private final BellowsStroke stroke = new BellowsStroke();
    private ItemStack input = ItemStack.EMPTY;
    private @Nullable TransportedItemStack workpiece;
    private int progress;
    private int animationStep;
    private double previousClientPosition;
    private long lastContact = Long.MIN_VALUE;
    private boolean clientWorking;

    BellowsProcessing(BellowsBlockEntity bellows) {
        super(bellows);
        this.bellows = bellows;
        whenItemEnters(this::receive);
        whileItemHeld(this::advance);
    }

    private static int nextProgress(int ticks, int step) {
        if (ticks < HALF_CYCLE) {
            return Math.min(HALF_CYCLE, ticks + step);
        }

        return ticks + step;
    }

    private static int progressStep(float speed) {
        return (int) Mth.lerp(Mth.clamp(Math.abs(speed) / PRESS_SPEED_RANGE_RPM, 0, 1), 1, MAX_PRESS_STEP);
    }

    private static int remainingTicks(int progress, int step) {
        if (progress < HALF_CYCLE) {
            return Math.ceilDiv(HALF_CYCLE - progress, step) + Math.ceilDiv(PressingBehaviour.CYCLE - HALF_CYCLE, step);
        }

        return Math.ceilDiv(Math.max(0, PressingBehaviour.CYCLE - progress), step);
    }

    private static boolean canProcess(FanProcessingType type, ItemStack stack, Level level) {
        return FilterMeshItem.isFilter(stack) || type.canProcess(stack, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (animationStep == 0) {
            return;
        }

        Level level = getWorld();
        if (level.isClientSide) {
            advanceClientStroke(level);
            return;
        }

        boolean lostContact = lastContact < level.getGameTime() - 1;
        if (!lostContact && bellows.getSpeed() != 0) {
            return;
        }

        if (lostContact && !hasHeldInput()) {
            resetJob();
            return;
        }

        animationStep = 0;
        bellows.sendData();
    }

    @Override
    public void lazyTick() {
        Level level = getWorld();
        if (input.isEmpty() || level.isClientSide || lastContact >= level.getGameTime() - 1 || hasHeldInput()) {
            return;
        }

        resetJob();
    }

    @Override
    public void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (clientPacket) {
            BellowsProcessingSerialization.writeClientUpdate(compoundTag, !input.isEmpty(), progress, animationStep, stroke);
            return;
        }

        BellowsProcessingSerialization.writeSavedJob(compoundTag, provider, input, progress, stroke);
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (!clientPacket) {
            int savedProgress = BellowsProcessingSerialization.readProgress(compoundTag);
            stroke.read(compoundTag, savedProgress);
            animationStep = 0;
            workpiece = null;
            lastContact = Long.MIN_VALUE;
            input = BellowsProcessingSerialization.readSavedInput(compoundTag, provider);
            progress = savedProgress;
            return;
        }

        ClientUpdate update = BellowsProcessingSerialization.readClientUpdate(compoundTag);
        int syncedProgress = update.progress();
        boolean working = update.working();
        int nextStep = update.animationStep();
        if (!clientWorking || !working || progress == 0 || syncedProgress == 0) {
            stroke.read(compoundTag, syncedProgress);
            previousClientPosition = stroke.position();
        }
        else if (nextStep == 0 || bellows.getSpeed() == 0) {
            stroke.syncPause(compoundTag, syncedProgress);
            previousClientPosition = stroke.position();
        }
        else {
            stroke.syncEnd(compoundTag);
            if (syncedProgress >= PressingBehaviour.CYCLE) {
                previousClientPosition = stroke.position();
                stroke.advance(1, false);
            }
            else if (animationStep == 0) {
                previousClientPosition = stroke.position();
            }
        }
        clientWorking = working;
        animationStep = nextStep;
        progress = syncedProgress;
    }

    float getRenderedCycle(float partialTick) {
        double position = stroke.position();
        if (animationStep != 0 && bellows.getSpeed() != 0) {
            position = Mth.lerp(partialTick, previousClientPosition, position);
        }
        return (float) (position - Mth.floor(position));
    }

    boolean isWorking() {
        Level level = bellows.getLevel();
        if (level == null || level.isClientSide) {
            return clientWorking;
        }

        return !input.isEmpty() && hasHeldInput();
    }

    void setPreview(boolean working) {
        stroke.reset();
        previousClientPosition = 0;
        clientWorking = working;
        progress = 0;
        animationStep = 0;
        if (!working) {
            return;
        }

        animationStep = progressStep(bellows.getSpeed());
        stroke.advance(remainingTicks(0, animationStep), true);
        progress = nextProgress(0, animationStep);
    }

    void resetJob() {
        workpiece = null;
        input = ItemStack.EMPTY;
        progress = 0;
        animationStep = 0;
        stroke.reset();
        lastContact = Long.MIN_VALUE;
        bellows.notifyUpdate();
    }

    private void advanceClientStroke(Level level) {
        previousClientPosition = stroke.position();
        if (!clientWorking || bellows.getSpeed() == 0 || progress >= PressingBehaviour.CYCLE) {
            return;
        }

        stroke.advance(remainingTicks(progress, animationStep), false);
        progress = Math.min(PressingBehaviour.CYCLE, nextProgress(progress, animationStep));
        FanProcessingType type = bellows.findProcessingType();
        if (type == null) {
            return;
        }

        BellowsAirflow.emit(level, getPos(), type, previousClientPosition, stroke.position());
    }

    private boolean hasHeldInput() {
        TransportedItemStackHandlerBehaviour handler = get(getWorld(), getPos().below(2), TransportedItemStackHandlerBehaviour.TYPE);
        if (handler == null) {
            return false;
        }

        boolean[] found = {false};
        handler.handleCenteredProcessingOnAllItems(CENTERED_ITEM_RANGE, candidate -> {
            if (candidate.locked && matches(candidate)) {
                found[0] = true;
            }
            return TransportedResult.doNothing();
        });
        return found[0];
    }

    private boolean matches(TransportedItemStack item) {
        return (workpiece == null || workpiece == item) && ItemStack.matches(input, item.stack);
    }

    private ProcessingResult receive(TransportedItemStack item, TransportedItemStackHandlerBehaviour handler) {
        Level level = bellows.getLevel();
        if (level == null || level.isClientSide || handler.blockEntity.isVirtual()) {
            return PASS;
        }

        FanProcessingType type = bellows.findProcessingType();
        if (type == null || item.processedBy == type && item.processingTime == -1 || !canProcess(type, item.stack, level)) {
            return PASS;
        }

        if (bellows.getSpeed() == 0 || isWorking()) {
            return HOLD;
        }

        input = item.stack.copy();
        workpiece = item;
        stroke.reset();
        progress = 0;
        animationStep = 0;
        lastContact = level.getGameTime();
        bellows.notifyUpdate();
        return HOLD;
    }

    private ProcessingResult advance(TransportedItemStack item, TransportedItemStackHandlerBehaviour handler) {
        Level level = bellows.getLevel();
        if (level == null || level.isClientSide || handler.blockEntity.isVirtual()) {
            return PASS;
        }

        if (input.isEmpty() || !matches(item)) {
            return receive(item, handler);
        }

        workpiece = item;
        lastContact = level.getGameTime();
        float speed = bellows.getSpeed();
        if (speed == 0) {
            return HOLD;
        }

        if (progress <= PressingBehaviour.CYCLE) {
            int step = progressStep(speed);
            double before = stroke.position();
            stroke.advance(remainingTicks(progress, step), animationStep != step);
            if (stroke.startedExhalingSince(before)) {
                CCBSoundEvents.BELLOWS_EXHALE.playOnServer(level, getPos().below(), 0.35f, 1.2f);
            }
            progress = nextProgress(progress, step);
            if (animationStep != step || progress == HALF_CYCLE) {
                animationStep = step;
                bellows.sendData();
            }
            bellows.setChanged();
            return HOLD;
        }

        FanProcessingType type = bellows.findProcessingType();
        resetJob();
        if (type == null || !canProcess(type, item.stack, level)) {
            return PASS;
        }

        ItemStack stack = item.stack;
        List<ItemStack> outputs = FilterMeshItem.isFilter(stack) ? List.of(FilterMeshItem.create(stack, type)) : type.process(stack.copy(), level);
        if (outputs == null) {
            return PASS;
        }

        item.processedBy = type;
        item.processingTime = -1;
        List<TransportedItemStack> converted = new ArrayList<>(outputs.size());
        for (ItemStack result : outputs) {
            if (result.isEmpty()) {
                continue;
            }

            TransportedItemStack output = item.getSimilar();
            output.stack = result.copy();
            converted.add(output);
        }
        handler.handleProcessingOnItem(item, TransportedResult.convertTo(converted));
        if (handler.blockEntity instanceof BeltBlockEntity) {
            return HOLD;
        }

        return PASS;
    }
}
