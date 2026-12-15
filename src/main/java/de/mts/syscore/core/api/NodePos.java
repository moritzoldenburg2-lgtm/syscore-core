package de.mts.syscore.core.api;

import java.util.Objects;

/**
 * Pure-Java 3D integer grid position decoupled from Minecraft's BlockPos.
 */
public record NodePos(int x, int y, int z) {

    public NodePos offset(DirectionAxis dir) {
        Objects.requireNonNull(dir, "dir");
        return new NodePos(x + dir.dx(), y + dir.dy(), z + dir.dz());
    }

    public int manhattanDistance(NodePos other) {
        Objects.requireNonNull(other, "other");
        return Math.abs(x - other.x) + Math.abs(y - other.y) + Math.abs(z - other.z);
    }
}
