package net.ty.createcraftedbeginning.gas.network.segment.scheduling;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.gas.network.segment.scheduling.PipeTopologyForest.TopologyNode;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PipeTour implements TopologyNode {
    private final boolean vertex;
    private final @Nullable PipeTour left;
    private final @Nullable PipeTour right;
    private final int leafCount;
    private final int height;
    private @Nullable PipeTour parent;
    private int nonTreeVertexCount;
    private int unresolvedLinks;
    private int rotationBlockers;
    private int passiveReliefs;
    private int pumps;

    PipeTour(boolean vertex) {
        this.vertex = vertex;
        left = null;
        right = null;
        leafCount = 1;
        height = 1;
    }

    private PipeTour(PipeTour left, PipeTour right) {
        vertex = false;
        this.left = left;
        this.right = right;
        left.parent = this;
        right.parent = this;
        leafCount = left.leafCount + right.leafCount;
        height = Math.max(left.height, right.height) + 1;
        unresolvedLinks = left.unresolvedLinks + right.unresolvedLinks;
        rotationBlockers = left.rotationBlockers + right.rotationBlockers;
        passiveReliefs = left.passiveReliefs + right.passiveReliefs;
        pumps = left.pumps + right.pumps;
        refresh();
    }

    static void link(PipeTour first, PipeTour second, PipeTour forward, PipeTour back) {
        join(join(rotateToStart(first), forward), join(rotateToStart(second), back));
    }

    static CutRoots cut(PipeTour forward, PipeTour back) {
        PipeTour rotated = rotateToStart(forward);
        SplitParts sides = split(rotated, back.leafIndex());
        PipeTour forwardSide = Objects.requireNonNull(sides.before, "A pipe tour cut must include the forward arc.");
        PipeTour backSide = Objects.requireNonNull(sides.after, "A pipe tour cut must include the return arc.");
        PipeTour first = Objects.requireNonNull(split(forwardSide, 1).after, "The forward side of a pipe tour cut must contain an exchange.");
        PipeTour second = Objects.requireNonNull(split(backSide, 1).after, "The return side of a pipe tour cut must contain an exchange.");
        return new CutRoots(first, second);
    }

    private static PipeTour balance(PipeTour first, PipeTour second) {
        if (first.height > second.height + 1) {
            PipeTour left = first.requireLeft();
            PipeTour right = first.requireRight();
            if (left.height >= right.height) {
                return new PipeTour(left, new PipeTour(right, second));
            }

            return new PipeTour(new PipeTour(left, right.requireLeft()), new PipeTour(right.requireRight(), second));
        }

        if (second.height > first.height + 1) {
            PipeTour left = second.requireLeft();
            PipeTour right = second.requireRight();
            if (right.height >= left.height) {
                return new PipeTour(new PipeTour(first, left), right);
            }

            return new PipeTour(new PipeTour(first, left.requireLeft()), new PipeTour(left.requireRight(), right));
        }

        return new PipeTour(first, second);
    }

    private static PipeTour join(@Nullable PipeTour first, @Nullable PipeTour second) {
        if (first == null) {
            PipeTour root = Objects.requireNonNull(second, "Joining pipe tours requires at least one non-empty side.");
            root.parent = null;
            return root;
        }

        if (second == null) {
            first.parent = null;
            return first;
        }

        if (first.height > second.height + 1) {
            return balance(first.requireLeft(), join(first.requireRight(), second));
        }

        if (second.height > first.height + 1) {
            return balance(join(first, second.requireLeft()), second.requireRight());
        }

        return new PipeTour(first, second);
    }

    private static SplitParts split(PipeTour root, int at) {
        if (at == 0 || at == root.leafCount) {
            root.parent = null;
            if (at == 0) {
                return new SplitParts(null, root);
            }

            return new SplitParts(root, null);
        }

        PipeTour left = root.requireLeft();
        PipeTour right = root.requireRight();
        int leftCount = left.leafCount;
        if (at < leftCount) {
            SplitParts parts = split(left, at);
            return new SplitParts(parts.before, join(parts.after, right));
        }

        SplitParts parts = split(right, at - leftCount);
        return new SplitParts(join(left, parts.before), parts.after);
    }

    private static PipeTour rotateToStart(PipeTour first) {
        SplitParts parts = split(first.root(), first.leafIndex());
        return join(parts.after, parts.before);
    }

    @Override
    public boolean allowsRotation() {
        return rotationBlockers == 0;
    }

    @Override
    public void updateRotationBlockers(boolean added) {
        int delta = added ? 1 : -1;
        for (PipeTour node = this; node != null; node = node.parent) {
            node.rotationBlockers += delta;
        }
    }

    @Override
    public boolean allowsPassiveSharing() {
        return rotationBlockers == passiveReliefs;
    }

    @Override
    public void updatePassiveReliefs(boolean added) {
        int delta = added ? 1 : -1;
        for (PipeTour node = this; node != null; node = node.parent) {
            node.passiveReliefs += delta;
        }
    }

    @Override
    public boolean containsPump() {
        return pumps > 0;
    }

    @Override
    public void updatePumps(boolean added) {
        int delta = added ? 1 : -1;
        for (PipeTour node = this; node != null; node = node.parent) {
            node.pumps += delta;
        }
    }

    PipeTour root() {
        PipeTour root = this;
        for (PipeTour ancestor = root.parent; ancestor != null; ancestor = ancestor.parent) {
            root = ancestor;
        }

        return root;
    }

    int nonTreeVertexCount() {
        return nonTreeVertexCount;
    }

    int unresolvedLinks() {
        return unresolvedLinks;
    }

    void changeUnresolvedLinks(int delta) {
        for (PipeTour node = this; node != null; node = node.parent) {
            node.unresolvedLinks += delta;
        }
    }

    void updateNonTreeMembership(boolean indexed) {
        nonTreeVertexCount = indexed ? 1 : 0;
        for (PipeTour node = parent; node != null; node = node.parent) {
            node.refresh();
        }
    }

    PipeTour selectNonTreeVertex(int rank) {
        Objects.checkIndex(rank, nonTreeVertexCount);
        PipeTour node = this;
        for (PipeTour child = node.left; child != null; child = node.left) {
            int leftCount = child.nonTreeVertexCount;
            if (rank < leftCount) {
                node = child;
                continue;
            }

            rank -= leftCount;
            node = node.requireRight();
        }

        if (!node.vertex) {
            throw new IllegalStateException("An indexed non-tree leaf must be a page vertex.");
        }

        return node;
    }

    private void refresh() {
        PipeTour leftChild = left;
        if (leftChild == null) {
            return;
        }

        PipeTour rightChild = requireRight();
        nonTreeVertexCount = leftChild.nonTreeVertexCount + rightChild.nonTreeVertexCount;
    }

    private int leafIndex() {
        int index = 0;
        PipeTour node = this;
        for (PipeTour ancestor = node.parent; ancestor != null; ancestor = ancestor.parent) {
            if (node == ancestor.right) {
                index += ancestor.requireLeft().leafCount;
            }

            node = ancestor;
        }

        return index;
    }

    private PipeTour requireLeft() {
        return Objects.requireNonNull(left, "A pipe tour branch must have a left child.");
    }

    private PipeTour requireRight() {
        return Objects.requireNonNull(right, "A pipe tour branch must have a right child.");
    }

    record CutRoots(PipeTour first, PipeTour second) {
    }

    private record SplitParts(@Nullable PipeTour before, @Nullable PipeTour after) {
    }
}
