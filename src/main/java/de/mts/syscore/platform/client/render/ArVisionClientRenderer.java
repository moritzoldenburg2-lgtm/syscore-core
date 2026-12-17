package de.mts.syscore.platform.client.render;

import de.mts.syscore.api.DirectionAxis;
import de.mts.syscore.api.MachineState;
import de.mts.syscore.api.NodePos;
import de.mts.syscore.api.multiblock.ArGhostBlock;
import de.mts.syscore.api.multiblock.ArGhostState;
import de.mts.syscore.api.multiblock.IMultiblockBlueprint;
import de.mts.syscore.api.multiblock.MultiblockPattern;
import java.util.List;
import de.mts.syscore.api.multiblock.MultiblockBlueprintRegistry;
import de.mts.syscore.api.multiblock.MultiblockValidationResult;
import de.mts.syscore.api.multiblock.StructureIndex;
import de.mts.syscore.platform.client.ui.SysCoreUiTheme;
import de.mts.syscore.platform.item.ArGogglesItem;
import de.mts.syscore.platform.network.AutoBuildStepPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;
import java.util.Optional;

/**
 * Client-side AR Vision helper evaluating multiblock overlays using Industrial Slate semantic tokens
 * (Green=matched, Signal-Blau=missing, Red=wrong) and rendering the Industrial Slate AR HUD panel.
 */
public final class ArVisionClientRenderer {

    public static final int COLOR_MATCHED_GREEN = 0x8036B34E;
    public static final int COLOR_MISSING_BLUE = 0x803B8DF8;
    public static final int COLOR_WRONG_RED = 0x80E54845;

    private static int autoBuildCooldownTicks = 0;
    private static MultiblockValidationResult lastValidationResult = null;
    private static BlockPos lastControllerPos = null;
    private static String lastPatternId = null;
    private static List<ArGhostBlock> lastGhosts = List.of();

    public static List<ArGhostBlock> getLastGhosts() {
        return lastGhosts;
    }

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
            clearState();
            return;
        }

        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            clearState();
            return;
        }

        BlockPos targetPos = blockHit.getBlockPos();
        String hitBlockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(targetPos).getBlock()).toString();

        IMultiblockBlueprint blueprint = MultiblockBlueprintRegistry.instance().findByController(hitBlockId).orElse(null);
        if (blueprint == null) {
            clearState();
            return;
        }
        MultiblockPattern matchedPattern = blueprint.pattern();

        NodePos controllerNode = new NodePos(targetPos.getX(), targetPos.getY(), targetPos.getZ());
        StructureIndex index = new StructureIndex();
        index.registerStructure(controllerNode, matchedPattern, DirectionAxis.NORTH);
        lastValidationResult = index.validate(controllerNode, pos -> {
            BlockPos bp = new BlockPos(pos.x(), pos.y(), pos.z());
            return BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp).getBlock()).toString();
        });
        lastControllerPos = targetPos;
        lastPatternId = blueprint.id().toString();
        lastGhosts = blueprint.arBuildProvider().ghostBlocks(blueprint, controllerNode, DirectionAxis.NORTH, pos -> {
            BlockPos bp = new BlockPos(pos.x(), pos.y(), pos.z());
            return BuiltInRegistries.BLOCK.getKey(level.getBlockState(bp).getBlock()).toString();
        });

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
        lastGhosts = List.of();
    }

    /** HUD line {@code Ebene X/Y | Fehlend: ...} for the first wrong (else missing) layer, or null when complete. */
    private static String layerHint() {
        ArGhostBlock first = null;
        for (ArGhostBlock g : lastGhosts) {
            if (g.state() == ArGhostState.WRONG && (first == null || g.layer() < first.layer())) {
                first = g;
            }
        }
        if (first == null) {
            for (ArGhostBlock g : lastGhosts) {
                if (g.state() == ArGhostState.MISSING && (first == null || g.layer() < first.layer())) {
                    first = g;
                }
            }
        }
        if (first == null) {
            return null;
        }
        final int layer = first.layer();
        java.util.Set<String> missing = new java.util.LinkedHashSet<>();
        for (ArGhostBlock g : lastGhosts) {
            if (g.layer() == layer && g.state() != ArGhostState.CORRECT) {
                String id = g.expectedBlockId();
                missing.add(id.contains(":") ? id.substring(id.indexOf(':') + 1) : id);
            }
        }
        return "Ebene " + (layer + 1) + "/" + first.layerCount() + " | Fehlend: " + String.join(", ", missing);
    }

    /**
     * Renders an Industrial Slate AR HUD panel with 1px micro-chamfer, 18px SURFACE_ELEVATED header,
     * and 4x4px semantic status LED while wearing AR Goggles and aiming at a Multiblock Controller.
     */
    public static void renderHudOverlay(GuiGraphicsExtractor gui) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || lastValidationResult == null || lastPatternId == null) {
            return;
        }
        if (!ArGogglesItem.isWearingArGoggles(mc.player)) {
            return;
        }
        var font = mc.font;
        String header = "AR // " + lastPatternId;
        String statusText = lastValidationResult.valid()
                ? "STATUS: STRUCTURE VALID"
                : String.format(
                        Locale.ROOT,
                        "OK: %d | MISS: %d | ERR: %d",
                        lastValidationResult.matchedPositions().size(),
                        lastValidationResult.missingPositions().size(),
                        lastValidationResult.wrongBlockPositions().size()
                );
        Component hint = Component.translatable("ui.syscore.ar.autobuild_hint");

        int maxTextW = Math.max(font.width(header) + 18, font.width(statusText));
        if (!lastValidationResult.valid()) {
            maxTextW = Math.max(maxTextW, font.width(hint));
        }

        int x = 10;
        int y = 10;
        int w = Math.max(196, maxTextW + 18);
        String layerHint = lastValidationResult.valid() ? null : layerHint();
        if (layerHint != null) {
            maxTextW = Math.max(maxTextW, font.width(layerHint));
            w = Math.max(w, maxTextW + 18);
        }
        int h = lastValidationResult.valid() ? 38 : (layerHint != null ? 64 : 52);

        MachineState hudLedState = lastValidationResult.valid()
                ? MachineState.RUNNING
                : (!lastValidationResult.wrongBlockPositions().isEmpty() ? MachineState.LOCKOUT : MachineState.IDLE);

        SysCoreUiTheme.drawIndustrialFrame(gui, x, y, w, h);
        SysCoreUiTheme.drawHeaderTitle(gui, font, header, x, y);
        SysCoreUiTheme.drawHeaderStatusLed(gui, x, y, w, hudLedState);

        int statusColor = lastValidationResult.valid()
                ? SysCoreUiTheme.STATUS_OK_HI
                : (!lastValidationResult.wrongBlockPositions().isEmpty()
                        ? SysCoreUiTheme.STATUS_CRIT_HI
                        : SysCoreUiTheme.STATUS_WARN_HI);
        gui.text(font, statusText, x + 8, y + 23, statusColor, false);

        if (!lastValidationResult.valid()) {
            gui.text(font, hint, x + 8, y + 36, SysCoreUiTheme.TEXT_SECONDARY, false);
            if (layerHint != null) {
                gui.text(font, layerHint, x + 8, y + 48, SysCoreUiTheme.ACCENT_GLOW, false);
            }
        }
    }
}
