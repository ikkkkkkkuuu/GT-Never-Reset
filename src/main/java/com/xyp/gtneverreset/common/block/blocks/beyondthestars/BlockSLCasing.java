package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.block.material.Material;

/**
 * SINGULARITY LADDER: {@code slCasing}, the Kerr and Eye-band structure casings
 * (singularity-ladder-build.md §1.2, Contract additions FC-1/FC-2).
 * <p>
 * Metas 0 (Containment Deck Plating) and 9 (Eye Shell Casing) are HOLES: I ruled
 * (2026-10-12) that the existing Eye of Harmony and Black Hole Compressor blocks play every role
 * they can, and the deck and the shell are such roles. The numbers stay reserved.
 */
public class BlockSLCasing extends BlockSLMeta {

    /** Retired: the Eye plinth is TecTech's Reinforced Temporal Structure Casing. */
    public static final int DECK_HOLE = 0;
    public static final int MIRROR = 1;
    public static final int MIRROR_BACKING = 2;
    public static final int INJECTOR_MK1 = 3;
    public static final int INJECTOR_MK2 = 4;
    public static final int INJECTOR_MK3 = 5;
    public static final int FIELD_COIL = 6;
    public static final int QUADRUPOLE = 7;
    public static final int BEAM_DUMP = 8;
    /** Retired: the Eye shell is TecTech's Reinforced Spatial Structure Casing. */
    public static final int EYE_SHELL_HOLE = 9;
    public static final int BEAM_BAND = 10;
    public static final int JET_CRESCENT = 11;
    public static final int GALACTIC_SHELL = 12;
    public static final int BASTION = 13;
    public static final int CASIMIR = 14;
    public static final int EXTRACTION = 15;

    static final String[] TEXTURES = { null, // 0 hole (deck)
        "sl_mirror", // 1
        "sl_mirrorback", // 2
        "sl_injector_mk1", // 3
        "sl_injector_mk2", // 4
        "sl_injector_mk3", // 5
        "sl_coil", // 6
        "sl_quad", // 7
        "sl_dump", // 8
        null, // 9 hole (eye shell)
        "sl_ring2", // 10
        "sl_ring3", // 11
        "sl_galactic", // 12
        "sl_bastion", // 13
        "sl_casimir", // 14
        "sl_extraction", // 15
    };

    public BlockSLCasing() {
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.1.name
        // # Superradiant Mirror Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.1.tooltip
        // # Mirror wall of the §fKerr Ergosphere Engine§7 (inner and outer)\nand the face of the §fConduit Mirror§7.\n§8Assembler, 2 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.2.name
        // # Mirror Backing Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.2.tooltip
        // # Backs every mirror wall of the §fKerr Ergosphere Engine§7.\n§8Assembler, 2 a craft. Superradiant Mirrors are made from it.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.3.name
        // # Bolt Injector Rail (Mk I)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.3.tooltip
        // # One of the §fKerr Ergosphere Engine§7's §f8§7 bolt injector rails.\nThe lowest rail in the cage caps the bolt feed:\nMk I §f4§7, Mk II §f8§7, Mk III §f16§7 bolts a tick.\n§8Assembler.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.4.name
        // # Bolt Injector Rail (Mk II)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.4.tooltip
        // # One of the §fKerr Ergosphere Engine§7's §f8§7 bolt injector rails.\nThe lowest rail in the cage caps the bolt feed:\nMk I §f4§7, Mk II §f8§7, Mk III §f16§7 bolts a tick.\n§8Assembler, from a Mk I rail.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.5.name
        // # Bolt Injector Rail (Mk III)
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.5.tooltip
        // # One of the §fKerr Ergosphere Engine§7's §f8§7 bolt injector rails.\nThe lowest rail in the cage caps the bolt feed:\nMk I §f4§7, Mk II §f8§7, Mk III §f16§7 bolts a tick.\n§8Assembler, from a Mk II rail.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.6.name
        // # Ergosphere Field Coil
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.6.tooltip
        // # Dome coils of the §fKerr Ergosphere Engine§7.\nAlso part of the §fBeam Focusing Quadrupole§7 and\nthe §fJet Crescent Casing§7.\n§8Assembler.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.7.name
        // # Beam Focusing Quadrupole
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.7.tooltip
        // # Rings round the §fKerr Ergosphere Engine§7's injector rails\nand its beamline.\n§8Assembler, 4 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.8.name
        // # Beam Dump
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.8.tooltip
        // # Where the §fKerr Ergosphere Engine§7's spent beam ends\n(the dump arc).\n§8Assembler.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.10.name
        // # Beam Band Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.10.tooltip
        // # §fEye of Harmony§7 T2 beam band (projector stack §f2§7).\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.11.name
        // # Jet Crescent Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.11.tooltip
        // # §fEye of Harmony§7 T3 jet crescent (projector stack §f3§7).\n§8Condensate Assembler, 32 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.12.name
        // # Galactic Shell Plating
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.12.tooltip
        // # §fEye of Harmony§7: T4 spiral arms, T5 second arms, T6 rim.\nAlso the §fHomogeny§7 T2 stirring ring.\n§8Assembler, 16 a craft (with Hyperdense Stellar Mixture),\n§8or Condensate Assembler, 64 a craft, with White Dwarf Matter.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.13.name
        // # Bastion Plate
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.13.tooltip
        // # §fKerr Ergosphere Engine§7 T2 reinforcement: hoops, band, struts.\nAlso the §fEye of Harmony§7's T7 rail and T8 shard halo,\nand the §fHomogeny§7's body at every tier.\n§8Condensate Assembler, 64 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.14.name
        // # Casimir Plate
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.14.tooltip
        // # Spacetime-flat plating that lines every burst path.\nKerr T2, the Eye's T7 rail trim, the Homogeny T3 ring,\nQuasar Engine jet ports, every conduit throat lining.\n§8Condensate Assembler, 16 a craft.
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.15.name
        // # Ergosphere Extraction Casing
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.15.tooltip
        // # Shell of the §fKerr Extractor Module§7.\nIts item bus sockets fall back to it.\n§8Assembler, 2 a craft.
        // @formatter:on
        super(Material.iron, "slCasing", TEXTURES);
    }
}
