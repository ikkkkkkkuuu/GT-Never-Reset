package com.xyp.gtneverreset.common.item.items.beyondthestars;

import net.minecraft.item.Item;

import com.xyp.gtneverreset.client.GTNRCreativeTabs;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * SINGULARITY LADDER items (singularity-ladder-build.md §1.3). Owned by the Foundation unit;
 * called from {@code CommonProxy.preInit} right after item registration.
 * <p>
 * Every field is a plain {@link Item} from The item factory: registry name,
 * unlocalized name ({@code item.beyondthestars.<name>}) and texture ({@code gtneverreset:beyond_the_stars/<name>})
 * all derive from the one string, so they cannot drift. The field names ARE the registry names, so
 * they are frozen once shipped. The Eye's D-49 items use {@link #defineWithTooltip(String)}, the same
 * rule plus a lang-file tooltip.
 */
public final class SLItems {

    /** Kerr controller component (x8). */
    public static Item superradiantMirrorSegment;
    /** Eye controller component (x6). */
    public static Item stabiliserPylon;
    /** Consumed by the Kerr controller on install: Kerr T2. */
    public static Item kerrDensityUpgrade;
    /** Consumed by the Eye controller on install: unlocks Eye T4. */
    public static Item galacticUpgradeCore;

    /** Eye T1 star target (not consumed). */
    public static Item starChartSol;
    /** Eye T2 star target. */
    public static Item starChartSiriusA;
    /** Eye T3 star target. */
    public static Item starChartArcturus;
    /** Eye T4 star target. */
    public static Item starChartSiriusB;
    /**
     * Obsolete since D-49 (the interim Eye T4 Black Dwarf Matter target, Q-3). Stays registered so saved
     * worlds keep their charts; SL-P36 crafts it back into Star Chart: Sirius B.
     */
    public static Item starChartSiriusBCooled;

    // ---- D-49 star lifecycle (d49-build-plan.md §9). Field names are registry names: frozen once shipped.
    /** Lights a dark T1-T3 star (one per ignition), taken from a plinth input bus. */
    public static Item stellarIgnitionCharge;
    /** Escrowed core for the T1 -> T2 Mass Infusion. */
    public static Item stellarMassCore;
    /** Escrowed core for the T2 -> T3 Shell Ignition. */
    public static Item shellBurningCore;
    /** Escrowed core for the T4 -> T5 First Cooling. */
    public static Item subspaceCoolingCore;
    /** Escrowed core for the T5 -> T6 Magnetar Merger. */
    public static Item magnetarSeedCore;
    /** Eye T4 target: the neutron star left by Arcturus' Core Collapse. */
    public static Item starChartNeutronStar;
    /** Eye T6 target: SGR 1806-20. */
    public static Item starChartMagnetar;

    private SLItems() {}

    public static void register() {
        // #tr item.gtneverreset.beyond_the_stars.superradiantMirrorSegment.name
        // # Superradiant Mirror Segment
        superradiantMirrorSegment = defineWithTooltip("superradiantMirrorSegment");
        // BEC expansion: these five are Condensate Assembler parts now, so they carry a tooltip saying so (rule 14).
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.stabiliserPylon.name
        // # Stabiliser Pylon
        // #tr item.gtneverreset.beyond_the_stars.stabiliserPylon.tooltip
        // # Six go into the §fEye of Harmony§7 controller.\n§8Condensate Assembler, from TecTech Eye casings\n§8and tier-I metamaterials.
        // @formatter:on
        stabiliserPylon = defineWithTooltip("stabiliserPylon");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.kerrDensityUpgrade.name
        // # Kerr Density Upgrade
        // #tr item.gtneverreset.beyond_the_stars.kerrDensityUpgrade.tooltip
        // # Upgrades a §fKerr Ergosphere Engine§7 from T1 to T2.\nRight-click the controller with it. §4Irreversible.§7\n§8Condensate Assembler, with Entangled Raw Star Matter:\n§8the Eye of Harmony must be running T1 first.
        // @formatter:on
        kerrDensityUpgrade = defineWithTooltip("kerrDensityUpgrade");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.galacticUpgradeCore.name
        // # Galactic Upgrade Core
        // #tr item.gtneverreset.beyond_the_stars.galacticUpgradeCore.tooltip
        // # §fEye of Harmony§7 T3 to T4 (Arcturus collapses).\nRight-click the controller to put it in escrow.\nConsumed only when the Core Collapse settles\ninto a neutron star.\n§8Condensate Assembler, with Entangled Hyperdense Stellar Mixture.
        // @formatter:on
        galacticUpgradeCore = defineWithTooltip("galacticUpgradeCore");

        // #tr item.gtneverreset.beyond_the_stars.starChartSol.name
        // # Star Chart: Sol
        // #tr item.gtneverreset.beyond_the_stars.starChartSol.tooltip
        // # §fEye of Harmony§7 T1 target: Sol.\n§8Condensate Assembler.
        starChartSol = defineWithTooltip("starChartSol").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusA.name
        // # Star Chart: Sirius A
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusA.tooltip
        // # §fEye of Harmony§7 T2 target: Sirius A.\nAlso Raw Star Matter: §f100,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Raw Star Matter.
        // @formatter:on
        starChartSiriusA = defineWithTooltip("starChartSiriusA").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartArcturus.name
        // # Star Chart: Arcturus
        // #tr item.gtneverreset.beyond_the_stars.starChartArcturus.tooltip
        // # §fEye of Harmony§7 T3 target: Arcturus.\nAlso Raw Star Matter: §f150,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Excited Stellar Plasma.
        // @formatter:on
        starChartArcturus = defineWithTooltip("starChartArcturus").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusB.name
        // # Star Chart: Sirius B
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusB.tooltip
        // # §fEye of Harmony§7 T5 target: Sirius B.\nCooling batches turn White Dwarf into Black Dwarf Matter.\nAlso Raw Star Matter: §f250,000 L§7 every Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled White Dwarf Matter.
        // @formatter:on
        starChartSiriusB = defineWithTooltip("starChartSiriusB").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusBCooled.name
        // # Star Chart: Sirius B, Cooled
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusBCooled.tooltip
        // # §cObsolete:§7 craft it back into §fStar Chart: Sirius B§7\n(Assembler, programmed circuit §f3§7).
        // @formatter:on
        starChartSiriusBCooled = defineWithTooltip("starChartSiriusBCooled").setMaxStackSize(1);

        // D-49 (d49-build-plan.md §9): appended, never reordered.
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.stellarIgnitionCharge.name
        // # Stellar Ignition Charge
        // #tr item.gtneverreset.beyond_the_stars.stellarIgnitionCharge.tooltip
        // # Lights a dark §fEye of Harmony§7 star (T1-T3).\nOne charge per ignition; a failed star needs a new one.\nPut it in an input bus on the plinth's gas sockets.
        // @formatter:on
        stellarIgnitionCharge = defineWithTooltip("stellarIgnitionCharge").setMaxStackSize(16);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.stellarMassCore.name
        // # Stellar Mass Core
        // #tr item.gtneverreset.beyond_the_stars.stellarMassCore.tooltip
        // # §fEye of Harmony§7 T1 to T2 (Sol becomes Sirius A).\nRight-click the controller to put it in escrow.\nConsumed only when the Mass Infusion succeeds.\n§8Condensate Assembler, with Entangled Raw Star Matter.
        // @formatter:on
        stellarMassCore = defineWithTooltip("stellarMassCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.shellBurningCore.name
        // # Shell-Burning Core
        // #tr item.gtneverreset.beyond_the_stars.shellBurningCore.tooltip
        // # §fEye of Harmony§7 T2 to T3 (Sirius A becomes Arcturus).\nRight-click the controller to put it in escrow.\nConsumed only when the Shell Ignition succeeds.\n§8Condensate Assembler, with Entangled Excited Stellar Plasma.
        // @formatter:on
        shellBurningCore = defineWithTooltip("shellBurningCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.subspaceCoolingCore.name
        // # Subspace Cooling Core
        // #tr item.gtneverreset.beyond_the_stars.subspaceCoolingCore.tooltip
        // # §fEye of Harmony§7 T4 to T5 (the First Cooling).\nRight-click the controller to put it in escrow.\nConsumed only when the First Cooling batch ends at\nmean yield §f0.9§7 or better.\n§8Condensate Assembler, with Entangled White Dwarf Matter;\n§8needs White Dwarf nanites.
        // @formatter:on
        subspaceCoolingCore = defineWithTooltip("subspaceCoolingCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.magnetarSeedCore.name
        // # Magnetar Seed Core
        // #tr item.gtneverreset.beyond_the_stars.magnetarSeedCore.tooltip
        // # §fEye of Harmony§7 T5 to T6 (the Magnetar Merger).\nRight-click the controller to put it in escrow.\nConsumed only when the Magnetar Merger succeeds.\nHold Π at §f+60..+70§7 for §f120 s§7, then bring it inside §f±40§7.\n§cAbove +70 the field is Critical.§7\nDose Antipolarization Agent at §f100 L§7 a second.\n§8Condensate Assembler, with Entangled Black and White Dwarf\n§8Matter and Antipolarization Agent; Black Dwarf nanites.
        // @formatter:on
        magnetarSeedCore = defineWithTooltip("magnetarSeedCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartNeutronStar.name
        // # Star Chart: Neutron Star (Arcturus Remnant)
        // #tr item.gtneverreset.beyond_the_stars.starChartNeutronStar.tooltip
        // # §fEye of Harmony§7 T4 target: a neutron star.\nInsert it while Arcturus burns to start the Core Collapse.\nFeeds on Hyperdense Stellar Mixture; makes White Dwarf Matter.\nAlso Raw Star Matter: §f200,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Hyperdense Stellar Mixture.
        // @formatter:on
        starChartNeutronStar = defineWithTooltip("starChartNeutronStar").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartMagnetar.name
        // # Star Chart: SGR 1806-20 (Magnetar)
        // #tr item.gtneverreset.beyond_the_stars.starChartMagnetar.tooltip
        // # §fEye of Harmony§7 T6 target: a magnetar.\nSpawned by a White and Black Dwarf Matter merger.\nAntipolarization Agent is its feed and charges its shield.\nMakes Magnetar Matter.\nAlso Raw Star Matter: §f300,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Black Dwarf Matter\n§8and Entangled Antipolarization Agent.
        // @formatter:on
        starChartMagnetar = defineWithTooltip("starChartMagnetar").setMaxStackSize(1);
    }

    /**
     * The item factory with a tooltip: the same registry name, unlocalized name and
     * texture from the one string, plus the lines of {@code item.beyondthestars.<name>.tooltip} (split
     * on a literal backslash-n, shown in grey) when the lang file has that key. The item class is not part of a
     * saved world, so an existing item may switch to this one.
     */
    static Item defineWithTooltip(String name) {
        final Item item = new BTSTooltipItem().setUnlocalizedName("gtneverreset.beyond_the_stars." + name)
            .setTextureName("gtneverreset:beyond_the_stars/" + name)
            .setCreativeTab(GTNRCreativeTabs.ITEMS);
        GameRegistry.registerItem(item, "bts_" + name);
        return item;
    }
}
