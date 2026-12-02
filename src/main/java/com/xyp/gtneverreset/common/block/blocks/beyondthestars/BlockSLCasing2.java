package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.block.material.Material;

/**
 * SINGULARITY LADDER: {@code slCasing2}, the (retired) Kerr module core blocks and the Kerr's lining
 * (singularity-ladder-build.md §1.2, Contract additions FC-1/FC-2). Before the Kerr redesign one core
 * sat in each optional module arc; the modules are separate machines now (docs/kerr-redesign.md).
 * <p>
 * Meta 2 (Harmonic Lining) was a hole while the Kerr's lining role was played by the Black Hole
 * Compressor's Background Radiation Absorbent Casing. I ruled (2026-10-12, round 4) that the
 * Kerr gets ONE new white lining block in the BHC visual family (the mockup's bright inner face), so
 * the reserved lining meta is live again, for the same role it was reserved for. The Eye keeps
 * TecTech's Infinite Spacetime Energy Boundary Casing as its lining.
 * <p>
 * Metas 3-11 are P4's new structure blocks (the quasar, its crowns and the conduit), in the Kerr / BHC family: the
 * quasar's cage is the BHC's. §6.2's "Casimir-lined conduit casing" is not a block: the existing Casimir Plate
 * ({@code slCasing:14}) plays it (P4-08).
 */
public class BlockSLCasing2 extends BlockSLMeta {

    public static final int COMPRESSOR_MODULE = 0;
    public static final int EXTRACTOR_MODULE = 1;
    /** Harmonic Lining: the white inner face of every Kerr arc and band (Kerr shape char {@code J}). */
    public static final int LINING = 2;

    // ---- P4 (quasar-p4.md §6.2; P4-05 / P4-08). Frozen once shipped. The quasar's chars in manifest.json.
    /** Disc Field Coil T1 (Infinity): b <= 1, hole cap 256 SM. Quasar char {@code H}, channel {@code coil} 1. */
    public static final int DISC_COIL_T1 = 3;
    /** Disc Field Coil T2 (Transcendent Metal): b <= 2, cap 1,024 SM. Channel {@code coil} 2. */
    public static final int DISC_COIL_T2 = 4;
    /** Disc Field Coil T3 (SpaceTime): b <= 3, cap 2,048 SM. Channel {@code coil} 3. */
    public static final int DISC_COIL_T3 = 5;
    /** Disc Field Coil T4 (MagMatter): b <= 4, cap 4,096 SM. Channel {@code coil} 4. */
    public static final int DISC_COIL_T4 = 6;
    /** Eddington Wall Casing: the quasar's walls and collars (char {@code E}, 27,815 per quasar). */
    public static final int EDDINGTON_WALL = 7;
    /** Rim Gas Injector: the quasar's disc rim (char {@code I}) and the Wormhole Mouth's fuel ring. */
    public static final int RIM_GAS_INJECTOR = 8;
    /** Jet Collimator Ring: the quasar's jet towers (char {@code C}), the crowns' and every conduit element's rings. */
    public static final int JET_COLLIMATOR = 9;
    /** Burst Thermaliser Casing: the crowns' core (crown char {@code F}). */
    public static final int BURST_THERMALISER = 10;
    /** Radiator Petal: the crowns' petals (crown char {@code R}). */
    public static final int RADIATOR_PETAL = 11;

    static final String[] TEXTURES = { "sl_module_compressor", // 0
        "sl_module_extractor", // 1
        "sl_lining", // 2
        "sl_disccoil_t1", // 3
        "sl_disccoil_t2", // 4
        "sl_disccoil_t3", // 5
        "sl_disccoil_t4", // 6
        "sl_eddington", // 7
        "sl_rimgas", // 8
        "sl_collimator", // 9
        "sl_thermaliser", // 10
        "sl_petal", // 11
    };

    /** The Disc Field Coil meta of tier 1-4 (the quasar's {@code coil} channel), or -1. */
    public static int discCoil(int tier) {
        return tier >= 1 && tier <= 4 ? DISC_COIL_T1 + tier - 1 : -1;
    }

    /** The Disc Field Coil tier (1-4) of a meta, or 0. */
    public static int discCoilTier(int meta) {
        return meta >= DISC_COIL_T1 && meta <= DISC_COIL_T4 ? meta - DISC_COIL_T1 + 1 : 0;
    }

    public BlockSLCasing2() {
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.0.name
        // # Kerr Compressor Module Core (legacy: craft into the module controller)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.0.tooltip
        // # §cRetired:§7 the Kerr compressor module is its own machine\nnow; no structure uses this block.\nCraft it (shapeless) into a §fKerr Compressor Module§7.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.1.name
        // # Kerr Extractor Module Core (legacy: craft into the module controller)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.1.tooltip
        // # §cRetired:§7 the Kerr extractor module is its own machine\nnow; no structure uses this block.\nCraft it (shapeless) into a §fKerr Extractor Module§7.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.2.name
        // # Harmonic Lining
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.2.tooltip
        // # White inner face of the §fKerr Ergosphere Engine§7\n(every arc and band, most of it in the T2 reinforcement).\nAlso both Kerr modules, the §fHomogeny§7 and both Reality machines.\n§8Assembler, 4 a craft; Condensate Assembler, 64 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.3.name
        // # Disc Field Coil (Tier I)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.3.tooltip
        // # Disc coil of the §fQuasar Engine§7, tier I (Infinity).\nEvery coil in one quasar is the same tier.\nField setting b at most §f1§7; the hole grows to §f256 SM§7.\nCoil power: §b2 A §4§l§nUXV§7 x b squared.\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.4.name
        // # Disc Field Coil (Tier II)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.4.tooltip
        // # Disc coil of the §fQuasar Engine§7, tier II (Transcendent Metal).\nEvery coil in one quasar is the same tier.\nField setting b at most §f2§7; the hole grows to §f1,024 SM§7.\nCoil power: §b2 A §4§l§nUXV§7 x b squared.\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.5.name
        // # Disc Field Coil (Tier III)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.5.tooltip
        // # Disc coil of the §fQuasar Engine§7, tier III (SpaceTime).\nEvery coil in one quasar is the same tier.\nField setting b at most §f3§7; the hole grows to §f2,048 SM§7.\nCoil power: §b2 A §4§l§nUXV§7 x b squared.\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.6.name
        // # Disc Field Coil (Tier IV)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.6.tooltip
        // # Disc coil of the §fQuasar Engine§7, tier IV (MagMatter).\nEvery coil in one quasar is the same tier.\nField setting b at most §f4§7; the hole grows to §f4,096 SM§7.\nSaturation and the Supermassive Lattice need these.\nCoil power: §b2 A §4§l§nUXV§7 x b squared.\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.7.name
        // # Eddington Wall Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.7.tooltip
        // # Walls and collars of the §fQuasar Engine§7: they hold\nthe disc at its Eddington limit.\nAlso in the conduit throats, the §fGRB Receptor Port§7\nand the Quasar Engine controller.\n§8Condensate Assembler, 64 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.8.name
        // # Rim Gas Injector
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.8.tooltip
        // # Disc rim of the §fQuasar Engine§7: gas comes in through\nthe Input Hatches beside them.\nAlso the §fWormhole Mouth§7's fuel ring.\n§8Condensate Assembler, 8 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.9.name
        // # Jet Collimator Ring
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.9.tooltip
        // # Holds a gamma-ray burst stream on axis.\n§fQuasar Engine§7 jet towers, §fBurst Thermaliser Crowns§7,\nand every conduit element.\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.10.name
        // # Burst Thermaliser Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.10.tooltip
        // # Core of the §fBurst Thermaliser Crown§7: turns bursts\ninto heat, then EU to your wireless network.\n§e1 Bu/t§7 (§e1.0e13 EU/t§7)\nA well-run 4,096 SM quasar: §e9,796 Bu/t§7 (§e9.8e16 EU/t§7).\nA lattice quasar makes more.\n§8Condensate Assembler, 64 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.11.name
        // # Radiator Petal
        // #tr tile.gtneverreset.beyond_the_stars.slCasing2.11.tooltip
        // # Petals of the §fBurst Thermaliser Crown§7.\nPetals per crown, and its cap:\nMk I §f643§7: §e32 Bu/t§7 (§e3.2e14 EU/t§7)\nMk II §f1,428§7: §e512 Bu/t§7 (§e5.1e15 EU/t§7)\nMk III §f2,803§7: §e8,192 Bu/t§7 (§e8.2e16 EU/t§7)\nMk IV §f4,599§7: §e524,288 Bu/t§7 (§e5.2e18 EU/t§7)\n§8Condensate Assembler, 64 a craft.
        // @formatter:on
        super(Material.iron, "slCasing2", TEXTURES);
    }

    /**
     * KERR REDESIGN: the two module CORE blocks are retired (the modules are machines with their own
     * controllers now). The metas stay registered, because a live block must never lose a meta, but
     * they are hidden from NEI and the creative tab; a shapeless recipe turns one into its module
     * controller, and the KEE converts placed ones (KerrMigration).
     */
    @Override
    protected boolean listed(int meta) {
        return meta != COMPRESSOR_MODULE && meta != EXTRACTOR_MODULE;
    }
}
