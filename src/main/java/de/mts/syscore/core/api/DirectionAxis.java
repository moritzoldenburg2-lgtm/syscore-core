package de.mts.syscore.core.api;

/**
 * Pure-Java 6-way cardinal direction axis.
 */
public enum DirectionAxis {
    NORTH(0, 0, -1),
    SOUTH(0, 0, 1),
    WEST(-1, 0, 0),
    EAST(1, 0, 0),
    DOWN(0, -1, 0),
    UP(0, 1, 0);

    private final int dx;
    private final int dy;
    private final int dz;

    DirectionAxis(int dx, int dy, int dz) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    public int dx() {
        return dx;
    }

    public int dy() {
        return dy;
    }

    public int dz() {
        return dz;
    }

    public DirectionAxis opposite() {
        return switch (this) {
            case NORTH -> SOUTH;
            case SOUTH -> NORTH;
            case WEST -> EAST;
            case EAST -> WEST;
            case DOWN -> UP;
            case UP -> DOWN;
        };
    }
}
