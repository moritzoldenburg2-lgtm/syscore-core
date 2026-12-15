package de.mts.syscore.core.multiblock;

import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.api.NodePos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Rotatable multiblock structure definition supporting 1x2 cabinets up to 24x24x24 industrial plants.
 */
public class MultiblockPattern {

    public static final int MAX_DIMENSION = 24;

    private final String patternId;
    private final int widthX;
    private final int heightY;
    private final int depthZ;
    private final List<PatternRequirement> requirements;

    public MultiblockPattern(String patternId, int widthX, int heightY, int depthZ, List<PatternRequirement> requirements) {
        this.patternId = Objects.requireNonNull(patternId, "patternId");
        Objects.requireNonNull(requirements, "requirements");
        if (widthX < 1 || widthX > MAX_DIMENSION
                || heightY < 1 || heightY > MAX_DIMENSION
                || depthZ < 1 || depthZ > MAX_DIMENSION) {
            throw new IllegalArgumentException(
                    "Multiblock dimensions must be between 1 and " + MAX_DIMENSION
                            + ", got: " + widthX + "x" + heightY + "x" + depthZ
            );
        }
        this.widthX = widthX;
        this.heightY = heightY;
        this.depthZ = depthZ;
        this.requirements = Collections.unmodifiableList(new ArrayList<>(requirements));
    }

    public String getPatternId() {
        return patternId;
    }

    public int getWidthX() {
        return widthX;
    }

    public int getHeightY() {
        return heightY;
    }

    public int getDepthZ() {
        return depthZ;
    }

    public List<PatternRequirement> getRequirements() {
        return requirements;
    }

    /**
     * Resolves every pattern requirement to absolute world coordinates rotated by horizontal facing.
     * Local coordinates assume NORTH as the canonical orientation.
     */
    public Map<NodePos, PatternRequirement> resolveWorldPositions(NodePos controllerPos, DirectionAxis facing) {
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(facing, "facing");

        Map<NodePos, PatternRequirement> resolved = new LinkedHashMap<>(requirements.size() * 2);
        for (PatternRequirement req : requirements) {
            NodePos offset = rotateOffset(req.relativeOffset(), facing);
            NodePos worldPos = new NodePos(
                    controllerPos.x() + offset.x(),
                    controllerPos.y() + offset.y(),
                    controllerPos.z() + offset.z()
            );
            resolved.put(worldPos, req);
        }
        return Collections.unmodifiableMap(resolved);
    }

    public static NodePos rotateOffset(NodePos offset, DirectionAxis facing) {
        int x = offset.x();
        int y = offset.y();
        int z = offset.z();
        return switch (facing) {
            case NORTH, UP, DOWN -> new NodePos(x, y, z);
            case EAST -> new NodePos(-z, y, x);
            case SOUTH -> new NodePos(-x, y, -z);
            case WEST -> new NodePos(z, y, -x);
        };
    }
}
