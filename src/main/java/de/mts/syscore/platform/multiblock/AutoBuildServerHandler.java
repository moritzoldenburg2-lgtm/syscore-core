package de.mts.syscore.platform.multiblock;

import de.mts.syscore.api.DirectionAxis;
import de.mts.syscore.api.NodePos;
import de.mts.syscore.api.multiblock.MultiblockPattern;
import de.mts.syscore.api.multiblock.MultiblockBlueprintRegistry;
import de.mts.syscore.api.multiblock.MultiblockValidationResult;
import de.mts.syscore.api.multiblock.StructureIndex;
import de.mts.syscore.platform.item.ArGogglesItem;
import de.mts.syscore.platform.network.AutoBuildStepPayload;
import de.mts.syscore.platform.registry.ModSounds;
import de.mts.syscore.platform.vfx.VfxDispatcher;
import de.mts.syscore.platform.vfx.VfxEventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Map;
import java.util.Optional;

/**
 * Server-authoritative AR Auto-Build handler placing missing multiblock blocks bottom-to-top.
 */
public final class AutoBuildServerHandler {

    private AutoBuildServerHandler() {
    }

    public static void handleAutoBuildStep(AutoBuildStepPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!ArGogglesItem.isWearingArGoggles(player)) {
                return;
            }
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }

            Optional<MultiblockPattern> patternOpt = MultiblockBlueprintRegistry.instance().get(payload.patternId()).map(bp -> bp.pattern());
            if (patternOpt.isEmpty()) {
                return;
            }

            BlockPos controllerBp = payload.controllerPos();
            NodePos controllerPos = new NodePos(controllerBp.getX(), controllerBp.getY(), controllerBp.getZ());

            StructureIndex index = new StructureIndex();
            index.registerStructure(controllerPos, patternOpt.get(), DirectionAxis.NORTH);
            MultiblockValidationResult validation = index.validate(controllerPos, pos -> {
                BlockPos bp = new BlockPos(pos.x(), pos.y(), pos.z());
                BlockState state = level.getBlockState(bp);
                return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            });

            Optional<Map.Entry<NodePos, String>> nextOpt = index.nextAutoBuildTarget(validation);
            if (nextOpt.isEmpty()) {
                return;
            }

            NodePos targetNode = nextOpt.get().getKey();
            String targetBlockId = nextOpt.get().getValue();
            Identifier blockKey = Identifier.tryParse(targetBlockId);
            if (blockKey == null) {
                return;
            }
            Block targetBlock = BuiltInRegistries.BLOCK.getValue(blockKey);
            if (targetBlock == null) {
                return;
            }

            BlockPos targetBp = new BlockPos(targetNode.x(), targetNode.y(), targetNode.z());
            if (!level.getBlockState(targetBp).canBeReplaced()) {
                return;
            }

            if (!player.isCreative()) {
                if (!consumeBlockItemFromInventory(player.getInventory(), targetBlock)) {
                    return;
                }
            }

            level.setBlock(targetBp, targetBlock.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, targetBp, ModSounds.AR_BUILD_PLACE.get(), SoundSource.BLOCKS, 0.75f, 1.2f);
            VfxDispatcher.dispatch(level, targetBp, VfxEventType.AR_SCAN_HIGHLIGHT, 0.8f);
        });
    }

    private static boolean consumeBlockItemFromInventory(Inventory inventory, Block targetBlock) {
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem bi && bi.getBlock() == targetBlock) {
                stack.shrink(1);
                inventory.setChanged();
                return true;
            }
        }
        return false;
    }
}
