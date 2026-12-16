package de.mts.syscore.platform.client.render;

import de.mts.syscore.core.api.DirectionAxis;
import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.multiblock.MultiblockPattern;
import de.mts.syscore.core.multiblock.MultiblockRegistry;
import de.mts.syscore.core.multiblock.MultiblockValidationResult;
import de.mts.syscore.core.multiblock.StructureIndex;
import de.mts.syscore.platform.item.ArGogglesItem;
import de.mts.syscore.platform.network.AutoBuildStepPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Optional;

/**
 * Client-side AR Vision helper evaluating multiblock overlays (Green=matched, Blue=missing, Red=wrong)
 * and dispatching AutoBuildStepPayload while right-click is held with AR Goggles equipped.
 */
public final class ArVisionClientRenderer {

    public static final int COLOR_MATCHED_GREEN = 0x802ECC71;
    public static final int COLOR_MISSING_BLUE = 0x802B7FD9;
    public static final int COLOR_WRONG_RED = 0x80E74C3C;

    private static int autoBuildCooldownTicks = 0;
    private static MultiblockValidationResult lastValidationResult = null;
    private static BlockPos lastControllerPos = null;
    private static String lastPatternId = null;

    private ArVisionClientRenderer() {
    }

    public static Optional<MultiblockValidationResult> getLastValidationResult() {
        return Optional.ofNullable(lastValidationResult);
    }

    public static Optional<BlockPos> getLastControllerPos() {
        return Optional.ofNullable(lastControllerPos);
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || !ArGogglesItem.isWearingArGoggles(player)) {
            lastValidationResult = null;
            lastControllerPos = null;
            lastPatternId = null;
            return;
        }

        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            clearState();
            return;
        }

        BlockPos targetPos = blockHit.getBlockPos();
        String hitBlockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(targetPos).getBlock()).toString();

        MultiblockPattern matchedPattern = findPatternForController(hitBlockId);
        if (matchedPattern == null) {
            clearState();
            return;
        }

        NodePos controllerNode = new NodePos(targetPos.getX(), targetPos.getY(), targetPos.getZ());
        StructureIndex index = new StructureIndex();
        index.registerStructure(controllerNode, matchedPattern, DirectionAxis.NORTH);
        lastValidationResult = index.validate(controllerNode, pos -> {
            BlockPos bp = new BlockPos(pos.x(), pos.y(), pos.z());
            return BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp).getBlock()).toString();
        });
        lastControllerPos = targetPos;
        lastPatternId = matchedPattern.getPatternId();

        if (autoBuildCooldownTicks > 0) {
            autoBuildCooldownTicks--;
        }

        if (mc.options.keyUse.isDown()
                && autoBuildCooldownTicks == 0
                && !lastValidationResult.valid()
                && !lastValidationResult.missingPositions().isEmpty()) {
            ClientPacketDistributor.sendToServer(new AutoBuildStepPayload(targetPos, lastPatternId));
            autoBuildCooldownTicks = 4;
        }
    }

    private static void clearState() {
        lastValidationResult = null;
        lastControllerPos = null;
        lastPatternId = null;
    }

    /**
     * Renders a compact SysCore CI AR HUD panel while wearing AR Goggles and aiming at a Multiblock Controller.
     */
    public static void renderHudOverlay(net.minecraft.client.gui.GuiGraphicsExtractor gui) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || lastValidationResult == null || lastPatternId == null) {
            return;
        }
        if (!ArGogglesItem.isWearingArGoggles(mc.player)) {
            return;
        }
        var font = mc.font;
        String header = "AR VISION // " + lastPatternId;
        String statusText = lastValidationResult.valid()
                ? "STATUS: STRUCTURE VALID"
                : String.format(
                        java.util.Locale.ROOT,
                        "OK: %d | MISS: %d | ERR: %d",
                        lastValidationResult.matchedPositions().size(),
                        lastValidationResult.missingPositions().size(),
                        lastValidationResult.wrongBlockPositions().size()
                );
        net.minecraft.network.chat.Component hint = net.minecraft.network.chat.Component.translatable("ui.syscore.ar.autobuild_hint");

        int maxTextW = Math.max(font.width(header), font.width(statusText));
        if (!lastValidationResult.valid()) {
            maxTextW = Math.max(maxTextW, font.width(hint));
        }

        int x = 10;
        int y = 10;
        int w = Math.max(196, maxTextW + 18);
        int h = lastValidationResult.valid() ? 42 : 56;

        de.mts.syscore.platform.client.ui.SysCoreUiTheme.drawIndustrialFrame(gui, x, y, w, h);
        gui.text(font, header, x + 8, y + 8, de.mts.syscore.platform.client.ui.SysCoreUiTheme.ACCENT_CYAN, false);

        int statusColor = lastValidationResult.valid()
                ? de.mts.syscore.platform.client.ui.SysCoreUiTheme.LED_OK
                : (!lastValidationResult.wrongBlockPositions().isEmpty()
                        ? de.mts.syscore.platform.client.ui.SysCoreUiTheme.LED_LOCKOUT
                        : de.mts.syscore.platform.client.ui.SysCoreUiTheme.LED_WARN);
        gui.text(font, statusText, x + 8, y + 22, statusColor, false);

        if (!lastValidationResult.valid()) {
            gui.text(
                    font,
                    hint,
                    x + 8,
                    y + 36,
                    de.mts.syscore.platform.client.ui.SysCoreUiTheme.TEXT_MUTED,
                    false
            );
        }
    }

    private static MultiblockPattern findPatternForController(String blockId) {
        for (MultiblockPattern pattern : MultiblockRegistry.getInstance().getAllPatterns()) {
            boolean matches = pattern.getRequirements().stream()
                    .anyMatch(req -> req.isController() && req.matchesBlock(blockId));
            if (matches) {
                return pattern;
            }
        }
        return null;
    }
}

