package net.ty.createcraftedbeginning.gas.network.segment;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.StraightPipeSpans.Span;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger.LedgerPage;
import net.ty.createcraftedbeginning.gas.storage.GasTank;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipePageStorage implements LedgerPage {
    static final int MAX_CELLS = 128;
    final BlockPos origin;
    final Direction direction;
    final int length;
    private final Run[] cells;
    private @Nullable Runnable onLedgerDirty;
    private @Nullable Run upperHalf;
    private boolean junction;
    private long released;

    PipePageStorage(BlockPos origin, Direction direction, int length) {
        if (direction.getAxisDirection() != AxisDirection.POSITIVE) {
            throw new IllegalArgumentException("Pipe page direction must be positive; got '" + direction.getName() + "'.");
        }

        if (length < 1 || length > MAX_CELLS) {
            throw new IllegalArgumentException("Pipe page length must be between 1 and %d cells; got %d.".formatted(MAX_CELLS, length));
        }

        BlockPos first = origin.immutable();
        requireEncodableCell(first);
        if (length > 1) {
            requireEncodableCell(first.relative(direction, length - 1));
        }

        this.origin = first;
        this.direction = direction;
        this.length = length;
        cells = new Run[length];
    }

    static PipePageStorage load(CompoundTag tag, Provider provider) {
        return PipePageSerialization.load(tag, provider);
    }

    private static void requireEncodableCell(BlockPos pos) {
        if (LedgerPage.isUnencodableCell(pos)) {
            throw new IllegalArgumentException("Pipe page cell " + pos + " cannot be encoded as a block position.");
        }
    }

    private static long proportionalShare(long amount, int count, int size) {
        if (count == 0) {
            return 0;
        }

        return amount / size * count + Math.ceilDiv(amount % size * count, size);
    }

    @Override
    public BlockPos origin() {
        return origin;
    }

    @Override
    public Direction direction() {
        return direction;
    }

    @Override
    public int length() {
        return length;
    }

    @Override
    public void trackChanges(Runnable markDirty) {
        onLedgerDirty = markDirty;
    }

    @Override
    public CompoundTag save(CompoundTag tag, Provider provider) {
        return PipePageSerialization.save(this, tag, provider);
    }

    int index(BlockPos pos) {
        int offset = direction.getAxis().choose(pos.getX() - origin.getX(), pos.getY() - origin.getY(), pos.getZ() - origin.getZ());
        if (offset < -1 || offset > length || !origin.relative(direction, offset).equals(pos)) {
            return Integer.MIN_VALUE;
        }

        return offset;
    }

    @Nullable Run run(int index) {
        return cells[index];
    }

    boolean valve() {
        return upperHalf != null;
    }

    Run chamber(boolean upper) {
        Run run = upper ? upperHalf : cells[0];
        return Objects.requireNonNull(run, "A valve requires both chambers.");
    }

    @Nullable Run runAt(BlockPos pos, Direction face) {
        if (upperHalf != null && face == direction) {
            return upperHalf;
        }

        return cells[index(pos)];
    }

    @Nullable Run lastRun() {
        if (upperHalf != null) {
            return upperHalf;
        }

        return cells[length - 1];
    }

    void makeValve() {
        if (length != 1 || junction || valve()) {
            throw new IllegalStateException("A valve requires a single straight cell at " + origin + '.');
        }

        Run prior = cells[0];
        GasStack gas = prior == null ? GasStack.EMPTY : prior.tank.getGasStack();
        long amount = gas.getAmount();
        long lower = Math.ceilDiv(amount, 2);
        cells[0] = new Run(0, 0, createTankForVolume(LocalGasExchange.HALF_PIPE_LITERS, gas.copyWithAmount(lower)));
        upperHalf = new Run(0, 0, createTankForVolume(LocalGasExchange.HALF_PIPE_LITERS, gas.copyWithAmount(amount - lower)));
        markLedgerDirty();
    }

    PipePageStorage rotateValve(Direction target) {
        PipePageStorage rotated = new PipePageStorage(origin, target, 1);
        rotated.makeValve();
        boolean swap = false;
        for (Axis axis : Iterate.axes) {
            if (axis == direction.getAxis() || axis == target.getAxis()) {
                continue;
            }

            swap = direction.getClockWise(axis) != target;
            break;
        }

        rotated.chamber(swap).tank.tryReplaceContents(chamber(false).tank.getGasStack().copy()).requireAccepted();
        rotated.chamber(!swap).tank.tryReplaceContents(chamber(true).tank.getGasStack().copy()).requireAccepted();
        rotated.addReleased(released);
        return rotated;
    }

    Run createEmptyRun(int first, int last) {
        return replace(first, last, GasStack.EMPTY);
    }

    void restoreHeader(boolean junction, long released) {
        this.junction = junction;
        this.released = released;
    }

    boolean junction() {
        return junction;
    }

    void markJunction() {
        if (length != 1) {
            throw new IllegalArgumentException("A junction owns exactly one physical cell.");
        }

        junction = true;
        if (cells[0] == null) {
            createEmptyRun(0, 0);
        }
        markLedgerDirty();
    }

    void isolate(int index) {
        Run run = cells[index];
        if (run == null || run.first == run.last) {
            return;
        }

        GasStack gas = run.tank.getGasStack();
        int size = run.last - run.first + 1;
        long amount = gas.getAmount();
        long left = proportionalShare(amount, index - run.first, size);
        long through = proportionalShare(amount, index - run.first + 1, size);
        if (index > run.first) {
            replace(run.first, index - 1, gas.copyWithAmount(left));
        }

        replace(index, index, gas.copyWithAmount(through - left));
        if (index >= run.last) {
            return;
        }

        replace(index + 1, run.last, gas.copyWithAmount(amount - through));
    }

    void copyInto(PipePageStorage target) {
        int offset = direction.getAxis().choose(origin.getX() - target.origin.getX(), origin.getY() - target.origin.getY(), origin.getZ() - target.origin.getZ());
        for (int i = 0; i < length; i++) {
            Run run = cells[i];
            if (run == null || run.first != i || offset + run.last < 0 || offset + i >= target.length) {
                continue;
            }

            if (offset + i < 0 || offset + run.last >= target.length) {
                throw new IllegalStateException("Cannot divide a live inventory without settling its volume.");
            }

            target.replace(offset + i, offset + run.last, run.tank.getGasStack().copy());
        }
    }

    void addReleased(long amount) {
        released = Math.addExact(released, amount);
        markLedgerDirty();
    }

    long released() {
        return released;
    }

    void remove(int index) {
        if (upperHalf != null) {
            released = Math.addExact(released, upperHalf.tank.getStoredAmount());
            upperHalf = null;
        }

        Run run = cells[index];
        if (run == null) {
            return;
        }

        GasStack gas = run.tank.getGasStack();
        int size = run.last - run.first + 1;
        long amount = gas.getAmount();
        long vented = amount / size;
        long retained = amount - vented;
        long left = proportionalShare(retained, index - run.first, size - 1);
        released = Math.addExact(released, vented);
        if (run.first < index) {
            replace(run.first, index - 1, gas.copyWithAmount(left));
        }

        cells[index] = null;
        if (index < run.last) {
            replace(index + 1, run.last, gas.copyWithAmount(retained - left));
        }

        markLedgerDirty();
    }

    void reconcile(boolean[] present, boolean[] joined) {
        boolean hasExistingRun = false;
        for (int i = 0; i < length; i++) {
            if (!present[i]) {
                remove(i);
                continue;
            }

            Run run = cells[i];
            if (run == null) {
                int first = i;
                while (i + 1 < length && joined[i + 1] && present[i + 1] && cells[i + 1] == null) {
                    i++;
                }

                createEmptyRun(first, i);
                continue;
            }

            hasExistingRun = true;
            if (i == run.first || joined[i]) {
                continue;
            }

            GasStack gas = run.tank.getGasStack();
            long amount = gas.getAmount();
            long left = proportionalShare(amount, i - run.first, run.last - run.first + 1);
            replace(run.first, i - 1, gas.copyWithAmount(left));
            replace(i, run.last, gas.copyWithAmount(amount - left));
        }

        Run firstRun = cells[0];
        if (!hasExistingRun || firstRun != null && firstRun.last == length - 1) {
            return;
        }

        for (int i = 1; i < length; i++) {
            if (!joined[i]) {
                continue;
            }

            Run left = cells[i - 1];
            Run right = cells[i];
            if (left == null || right == null || left == right) {
                continue;
            }

            GasStack gas = left.tank.getGasStack();
            GasStack other = right.tank.getGasStack();
            boolean empty = gas.isEmpty();
            if (!empty && !other.isEmpty() && !GasStack.isSameGasSameComponents(gas, other)) {
                continue;
            }

            GasStack kind = empty ? other : gas;
            replace(left.first, right.last, kind.copyWithAmount(Math.addExact(gas.getAmount(), other.getAmount())));
        }
    }

    GasTank createTank(int cellCount, GasStack contents) {
        return createTankForVolume((long) cellCount * LocalGasExchange.LITERS_PER_PIPE, contents);
    }

    GasTank createTankForVolume(long volumeLiters, GasStack contents) {
        GasTank tank = new PipeTank(volumeLiters, this::markLedgerDirty);
        tank.tryReplaceContents(contents).requireAccepted();
        return tank;
    }

    private void markLedgerDirty() {
        Runnable markDirty = onLedgerDirty;
        if (markDirty == null) {
            return;
        }

        markDirty.run();
    }

    private Run replace(int first, int last, GasStack gas) {
        GasTank tank = createTank(last - first + 1, gas);
        Run run = new Run(first, last, tank);
        Arrays.fill(cells, first, last + 1, run);
        markLedgerDirty();
        return run;
    }

    static final class Run {
        private final int first;
        private final int last;
        private final GasTank tank;
        private @Nullable LocalGasNode node;

        private Run(int first, int last, GasTank tank) {
            this.first = first;
            this.last = last;
            this.tank = tank;
        }

        int first() {
            return first;
        }

        int last() {
            return last;
        }

        @Nullable Span span() {
            LocalGasNode current = node;
            if (current == null) {
                return null;
            }

            return current.span();
        }

        long pressure() {
            Span current = span();
            if (current == null) {
                return tank.getPressurePa();
            }

            return current.tank().getPressurePa();
        }

        GasTank tank() {
            return tank;
        }

        @Nullable LocalGasNode boundNode() {
            return node;
        }

        LocalGasNode node(int maxPorts) {
            LocalGasNode current = node;
            if (current != null) {
                return current;
            }

            LocalGasNode created = new LocalGasNode(tank, tank, maxPorts);
            node = created;
            return created;
        }
    }
}
