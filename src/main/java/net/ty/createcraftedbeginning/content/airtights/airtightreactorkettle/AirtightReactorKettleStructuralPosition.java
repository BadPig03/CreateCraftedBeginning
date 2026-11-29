package net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle;

import net.createmod.catnip.lang.Lang;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Contract;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public enum AirtightReactorKettleStructuralPosition implements StringRepresentable {
    TOP_LEFT_UP(1, -1, 1, false, Direction.UP),
    TOP_MID_UP(0, -1, 1, true, Direction.NORTH),
    TOP_RIGHT_UP(-1, -1, 1, false, Direction.UP),
    TOP_LEFT_MID(1, -1, 0, true, Direction.WEST),
    TOP_CENTER(0, -1, 0, true, Direction.UP),
    TOP_RIGHT_MID(-1, -1, 0, true, Direction.EAST),
    TOP_LEFT_DOWN(1, -1, -1, false, Direction.UP),
    TOP_MID_DOWN(0, -1, -1, true, Direction.SOUTH),
    TOP_RIGHT_DOWN(-1, -1, -1, false, Direction.UP),
    MID_LEFT_UP(1, 0, 1, false, Direction.UP),
    MID_MID_UP(0, 0, 1, false, Direction.NORTH),
    MID_RIGHT_UP(-1, 0, 1, false, Direction.UP),
    MID_LEFT_MID(1, 0, 0, false, Direction.WEST),
    MID_RIGHT_MID(-1, 0, 0, false, Direction.EAST),
    MID_LEFT_DOWN(1, 0, -1, false, Direction.UP),
    MID_MID_DOWN(0, 0, -1, false, Direction.SOUTH),
    MID_RIGHT_DOWN(-1, 0, -1, false, Direction.UP),
    BOTTOM_LEFT_UP(1, 1, 1, false, Direction.UP),
    BOTTOM_MID_UP(0, 1, 1, false, Direction.NORTH),
    BOTTOM_RIGHT_UP(-1, 1, 1, false, Direction.UP),
    BOTTOM_LEFT_MID(1, 1, 0, false, Direction.WEST),
    BOTTOM_CENTER(0, 1, 0, false, Direction.UP),
    BOTTOM_RIGHT_MID(-1, 1, 0, false, Direction.EAST),
    BOTTOM_LEFT_DOWN(1, 1, -1, false, Direction.UP),
    BOTTOM_MID_DOWN(0, 1, -1, false, Direction.SOUTH),
    BOTTOM_RIGHT_DOWN(-1, 1, -1, false, Direction.UP);

    private final boolean isCog;
    private final Direction direction;
    private final int x;
    private final int y;
    private final int z;

    AirtightReactorKettleStructuralPosition(int x, int y, int z, boolean isCog, Direction direction) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.isCog = isCog;
        this.direction = direction;
    }

    public static AirtightReactorKettleStructuralPosition fromOffset(int x, int y, int z) {
        if (x < -1 || x > 1 || y < -1 || y > 1 || z < -1 || z > 1) {
            return TOP_CENTER;
        }

        int index = (x + 1) * 9 + (y + 1) * 3 + z + 1;
        return switch (index) {
            case 0 -> BOTTOM_LEFT_UP;
            case 1 -> BOTTOM_LEFT_MID;
            case 2 -> BOTTOM_LEFT_DOWN;
            case 3 -> MID_LEFT_UP;
            case 4 -> MID_LEFT_MID;
            case 5 -> MID_LEFT_DOWN;
            case 6 -> TOP_LEFT_UP;
            case 7 -> TOP_LEFT_MID;
            case 8 -> TOP_LEFT_DOWN;
            case 9 -> BOTTOM_MID_UP;
            case 10 -> BOTTOM_CENTER;
            case 11 -> BOTTOM_MID_DOWN;
            case 12 -> MID_MID_UP;
            case 14 -> MID_MID_DOWN;
            case 15 -> TOP_MID_UP;
            case 17 -> TOP_MID_DOWN;
            case 18 -> BOTTOM_RIGHT_UP;
            case 19 -> BOTTOM_RIGHT_MID;
            case 20 -> BOTTOM_RIGHT_DOWN;
            case 21 -> MID_RIGHT_UP;
            case 22 -> MID_RIGHT_MID;
            case 23 -> MID_RIGHT_DOWN;
            case 24 -> TOP_RIGHT_UP;
            case 25 -> TOP_RIGHT_MID;
            case 26 -> TOP_RIGHT_DOWN;
            default -> TOP_CENTER;
        };
    }

    @Contract(pure = true)
    @Override
    public String getSerializedName() {
        return Lang.asId(name());
    }

    public boolean isCog() {
        return isCog;
    }

    AirtightReactorKettleStructuralPosition transform(Mirror mirror, Rotation rotation) {
        BlockPos offset = StructureTemplate.transform(new BlockPos(-x, -y, -z), mirror, rotation, BlockPos.ZERO);
        return fromOffset(offset.getX(), offset.getY(), offset.getZ());
    }

    boolean canStore() {
        return y == 1;
    }

    boolean isWindow(int y) {
        return this.y == y && direction != Direction.UP;
    }

    boolean isFilter() {
        return y == 1 && direction != Direction.UP;
    }

    Direction getDirection() {
        return direction;
    }

    @Contract(value = " -> new", pure = true)
    Vec3i getPosition() {
        return new Vec3i(x, y, z);
    }
}
