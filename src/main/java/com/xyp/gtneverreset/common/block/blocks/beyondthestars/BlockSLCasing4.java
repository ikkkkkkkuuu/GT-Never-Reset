package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;

/**
 * SMBH v1: {@code slCasing4}, the Supermassive Lattice and the Event Horizon Crown (design repo
 * {@code designs/docs/smbh-v1.md} §1.1, §3.4, §8.1). In the quasar's Kerr / BHC family, each with its tier's colour.
 * <p>
 * The metas are the shape chars' blocks in {@code structures/manifest.json} (legend {@code quasar} chars {@code L} and
 * {@code N}, legend {@code crown} char {@code X}); the numbers are frozen once shipped.
 * <p>
 */
public class BlockSLCasing4 extends BlockSLMeta {

    /** Lattice Frame Casing: the lattice's band, rings, struts and ribs (quasar char {@code L}, 8,436 a lattice). */
    public static final int LATTICE_FRAME = 0;
    /** Containment Node L1 (Superdense Ergomatter): safe 16,384 SM, top 65,536. Channel {@code lattice} 1. */
    public static final int NODE_L1 = 1;
    /** Containment Node L2 (Attractor Dark Matter, P5): safe 65,536 SM, top 262,144. Channel {@code lattice} 2. */
    public static final int NODE_L2 = 2;
    /** Containment Node L3 (Universium): safe 262,144 SM, top 4,194,304; Overdrive. Channel {@code lattice} 3. */
    public static final int NODE_L3 = 3;
    /** Containment Node L4 (Constrained Eternity): safe 4,194,304 SM, top 67,108,864; Unbind. Channel 4. */
    public static final int NODE_L4 = 4;
    /** Event Horizon Thermaliser Casing: the Mk IV crown's core (crown char {@code X}). */
    public static final int HORIZON_THERMALISER = 5;
    public static final int DARK_MATTER_FRAME = 9;
    /** The nodes glow in their tier colour (smbh-v1.md §7). */
    private static final int NODE_LIGHT = 7;

    static final String[] TEXTURES = { "sl_latframe", // 0
        "sl_node_l1", // 1
        "sl_node_l2", // 2
        "sl_node_l3", // 3
        "sl_node_l4", // 4
        "sl_ehthermaliser", // 5
        null, null, null, "sl_dmframe", // 9
    };

    public BlockSLCasing4() {
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.0.name
        // # Lattice Frame Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.0.tooltip
        // # Frame of the §fSupermassive Lattice§7 round a §fQuasar Engine§7:\nband, latitude rings, struts, ribs (§f8,436§7 a lattice).\nUnlocks at Saturation: §f4,096 SM§7 on MagMatter coils,\nStable, for §f1§7 hour.\n§8Assembler (§4§l§nUXV§8), 4 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.1.name
        // # Containment Node (L1, Superdense Ergomatter)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.1.tooltip
        // # §f48§7 per Supermassive Lattice, all one tier.\nL1: holds the hole up to §f16,384 SM§7 alone, and up to\n§f65,536 SM§7 with hold-up gas (the Supermassive Link).\nPower past 4,096 SM: §fx2§7 at 16,384 SM, §fx4§7 at 65,536\n(about §e3.9e17 EU/t§7).\n§8Assembly Line, with 8,000 L Superdense Ergomatter.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.2.name
        // # Containment Node (L2)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.2.tooltip
        // # §f48§7 per Supermassive Lattice, all one tier.\nL2: safe limit §f65,536 SM§7, top §f262,144 SM§7\n(held by gas above the safe limit).\n§8Condensate Assembler, from an L1 node, with Entangled\n§8Superdense Ergomatter and Magnetar Matter.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.3.name
        // # Containment Node (L3)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.3.tooltip
        // # §f48§7 per Supermassive Lattice, all one tier.\nL3: safe limit §f262,144 SM§7, top §f4,194,304 SM§7.\nOverdrive: up to §fx100§7 (about §e9.8e18 EU/t§7) for a while,\nburning stellar mixtures.\n§8Condensate Assembler, from an L2 node, with Entangled\n§8Superdense Ergomatter, Magnetar and Black Dwarf Matter.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.4.name
        // # Containment Node (L4, Constrained Eternity)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.4.tooltip
        // # §f48§7 per Supermassive Lattice, all one tier.\nL4: safe limit §f4,194,304 SM§7, top §f67,108,864 SM§7.\nUnbind: past the top, every doubling halves the Overdrive\nupkeep, for a Primordial Matter anchor. Nothing is destroyed.\n§8Condensate Assembler, from an L3 node: Eternity and MagMatter\n§8plates, Entangled Superdense Ergomatter, Entangled\n§8Magnetar Matter and Eternity condensate.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.5.name
        // # Event Horizon Thermaliser Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.5.tooltip
        // # Core of the Mk IV §fBurst Thermaliser Crown§7 (§f852§7 a crown).\nCap §e524,288 Bu/t§7 (§e5.2e18 EU/t§7).\n§8Assembler (§4§l§nUXV§8), 4 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.9.name
        // # Attractor Dark Matter Frame Box
        // # zh_CN 巨引源暗物质框架
        // #tr tile.gtneverreset.beyond_the_stars.slCasing4.9.tooltip
        // # Two Attractor Dark Matter Plates (288 L) as a frame.
        // # zh_CN 用两块巨引源暗物质板（288 L）制成。
        // @formatter:on
        super(Material.iron, "slCasing4", TEXTURES);
    }

    /** The Containment Node meta of lattice tier 1-4, or -1. */
    public static int node(int tier) {
        return tier >= 1 && tier <= 4 ? NODE_L1 + tier - 1 : -1;
    }

    /** The lattice tier (1-4) of a meta, or 0. */
    public static int nodeTier(int meta) {
        return meta >= NODE_L1 && meta <= NODE_L4 ? meta - NODE_L1 + 1 : 0;
    }

    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return world.getBlock(x, y, z) == this && nodeTier(world.getBlockMetadata(x, y, z)) > 0 ? NODE_LIGHT
            : super.getLightValue(world, x, y, z);
    }
}
