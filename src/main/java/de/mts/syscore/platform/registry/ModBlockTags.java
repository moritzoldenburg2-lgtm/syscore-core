package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * SysCore block tags for tool-tier scaling (see {@code docs/TOOL_TIERS_SPEC.md}).
 */
public final class ModBlockTags {

    /** Reserved for future endgame blocks that only Osmium tools may harvest (currently empty). */
    public static final TagKey<Block> NEEDS_OSMIUM_TOOL = create("needs_osmium_tool");

    /** Blocks Osmium tools cannot harvest correctly (empty: Osmium harvests every vanilla & mod block). */
    public static final TagKey<Block> INCORRECT_FOR_OSMIUM_TOOL = create("incorrect_for_osmium_tool");

    /** Combined pickaxe + axe mineable tag for Paxes. */
    public static final TagKey<Block> MINEABLE_WITH_PAXE = create("mineable/paxe");

    private ModBlockTags() {
    }

    private static TagKey<Block> create(String path) {
        return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, path));
    }
}
