package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.NANITE_TIERS;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing3;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing4;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.HomogenyBlocks;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLCondensates;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.HomogenyItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.ItemFieldRetrofitKit;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLUpgradeItems;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.CondensateType;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.NaniteTier;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.MaterialsElements;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;
import tectech.thing.block.BlockGodforgeGlass;
import tectech.thing.block.BlockQuantumGlass;

public final class CondensateAssemblerRecipes {

    // Nanite tiers (GT's NaniteTier.tier): 1 Carbon .. 7 Black Dwarf. Never above 7 (8+ are Universium-made).
    private static final NaniteTier N1 = NaniteTier.Carbon;
    private static final NaniteTier N2 = NaniteTier.Silver;
    private static final NaniteTier N3 = NaniteTier.Gold;
    private static final NaniteTier N4 = NaniteTier.Transcendent;
    private static final NaniteTier N5 = NaniteTier.SixPhasedCopper;
    private static final NaniteTier N6 = NaniteTier.WhiteDwarf;
    private static final NaniteTier N7 = NaniteTier.BlackDwarf;

    private CondensateAssemblerRecipes() {}

    public static void registerQuasarRecipes() {
        registerQuasarBlocks();
        registerConduitThroats();
        registerEyeCoreAndChartRecipes();
        registerLatticeNodes();
    }

    private static void registerQuasarBlocks() {
        // SL-Q02..Q05 Disc Field Coil T1-T4 x32. The quasar takes 3,354, all one tier (channel 'coil'). Per 32: 16
        // frames of the tier metal, 8 x16 UMV superconductor wire (the card's 32 wire per coil, batched), 4 Ergosphere
        // Field Coils, 4 circuits; the tier's condensate and SpaceTime. T4 (MagMatter: the 4,096 SM cap, Saturation
        // and the lattice) takes UMV wire x16 in place of the card's UXV Superconductor Wire, which no recipe makes.
        coil(1, Materials.Infinity, CondensateType.Infinity, 64, 16, N3, N2, Materials.UMV, 2_400, TierEU.RECIPE_UMV);
        coil(
            2,
            Materials.TranscendentMetal,
            CondensateType.TranscendentMetal,
            96,
            24,
            N4,
            N3,
            Materials.UMV,
            3_000,
            TierEU.RECIPE_UMV);
        coil(
            3,
            Materials.SpaceTime,
            CondensateType.SpaceTime,
            128,
            32,
            N4,
            N3,
            Materials.UMV,
            3_600,
            TierEU.RECIPE_UMV * 4);
        // T4 (MagMatter): MagMatter comes from the Godforge's magmatter mode, whose EE upgrade takes Black Dwarf Matter
        // frame boxes (SL-Q36, Eye T5-T7) with TecTech's Eye replaced; Saturation and every lattice need these coils.
        coil(
            4,
            Materials.MagMatter,
            CondensateType.MagMatter,
            160,
            64,
            N6,
            N5,
            Materials.UXV,
            4_200,
            TierEU.RECIPE_UXV);

        // SL-Q06 Eddington Wall Casing x64 (27,815 per quasar: 435 crafts). The card's 2 per 4 dense BDM plates would
        // be 55,000 dense plates; the batch keeps the neutronium body and a Black Dwarf identity at 72 L per 64.
        BTSRecipeGuard.recipe(
            "SL-Q06",
            () -> assemble(
                c2(BlockSLCasing2.EDDINGTON_WALL, 64),
                2_400 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.Infinity, 64 * INGOTS), ours(SLCondensates.entangledBlackDwarf, 72)),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 16), N1),
                s(req(OrePrefixes.plate, Materials.CosmicNeutronium, 32), N1),
                s(req(OrePrefixes.frameGt, Materials.Neutronium, 8), N2),
                s(item(ItemList.MetaMaterial_Shielding1, 2), N3)));

        // SL-Q07 Rim Gas Injector x8 (112 per quasar, 32 per Wormhole Mouth). The card was 1 per assembly line with
        // 16 UMV pumps each.
        BTSRecipeGuard.recipe(
            "SL-Q07",
            () -> assemble(
                c2(BlockSLCasing2.RIM_GAS_INJECTOR, 8),
                3_600 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 32 * INGOTS), entangled(CondensateType.Infinity, 16 * INGOTS)),
                s(item(ItemList.Electric_Pump_UMV, 8), N3),
                s(item(ItemList.FluidRegulator_UMV, 4), N3),
                s(item(ItemList.Hatch_Input_UMV, 1), N2),
                s(neutroniumPipes(8), N1),
                s(circuit(Materials.UMV, 4), N2)));

        // SL-Q08 Jet Collimator Ring x32 (596 per quasar, 297-452 per crown, 392 per Mouth, 648 per Junction).
        BTSRecipeGuard.recipe(
            "SL-Q08",
            () -> assemble(
                c2(BlockSLCasing2.JET_COLLIMATOR, 32),
                2_400 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(
                    entangled(CondensateType.SpaceTime, 16 * INGOTS),
                    ours(SLCondensates.entangledWhiteDwarf, 8 * INGOTS)),
                s(item(ItemList.Field_Generator_UMV, 2), N3),
                s(c2(BlockSLCasing2.DISC_COIL_T3, 8), N3),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.WhiteDwarfMatter, 8), N3),
                s(circuit(Materials.UMV, 4), N2)));

        // SL-Q17 Burst Thermaliser Casing x64 (404-692 per crown core, plus the petals' share).
        BTSRecipeGuard.recipe(
            "SL-Q17",
            () -> assemble(
                c2(BlockSLCasing2.BURST_THERMALISER, 64),
                2_400 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.Hypogen, 32 * INGOTS), entangled(CondensateType.Infinity, 32 * INGOTS)),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 16), N1),
                s(nn(MaterialsElements.STANDALONE.HYPOGEN.getPlate(32), "Hypogen plate"), N3),
                s(req(OrePrefixes.frameGt, Materials.Infinity, 8), N2),
                s(item(ItemList.MetaMaterial_Shielding1, 1), N3)));

        // SL-Q18 Radiator Petal x64 (643 / 1,428 / 2,803 per crown Mk I / II / III).
        BTSRecipeGuard.recipe(
            "SL-Q18",
            () -> assemble(
                c2(BlockSLCasing2.RADIATOR_PETAL, 64),
                1_800 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(
                    entangled(CondensateType.Infinity, 32 * INGOTS),
                    entangled(CondensateType.TranscendentMetal, 16 * INGOTS)),
                s(c2(BlockSLCasing2.BURST_THERMALISER, 16), N2),
                s(req(OrePrefixes.plate, Materials.Infinity, 64), N1),
                s(req(OrePrefixes.wireGt04, Materials.SuperconductorUMV, 8), N2)));
    }

    /** One Disc Field Coil tier, x32 (SL-Q02 + tier - 1). */
    private static void coil(int tier, Materials metal, CondensateType tierCondensate, int tierIngots,
        int spaceTimeIngots, NaniteTier frameNanite, NaniteTier partNanite, Materials circuitTier, int seconds,
        long eut) {
        final String id = "SL-Q0" + (tier + 1);
        BTSRecipeGuard.recipe(
            id,
            () -> assemble(
                c2(BlockSLCasing2.discCoil(tier), 32),
                seconds * SECONDS,
                eut,
                tier == 3 ? cond(entangled(CondensateType.SpaceTime, (tierIngots + spaceTimeIngots) * INGOTS))
                    : cond(
                        entangled(tierCondensate, tierIngots * INGOTS),
                        entangled(CondensateType.SpaceTime, spaceTimeIngots * INGOTS)),
                s(req(OrePrefixes.frameGt, metal, 16), frameNanite),
                s(req(OrePrefixes.wireGt16, Materials.SuperconductorUMV, tier == 4 ? 16 : 8), partNanite),
                s(SLBlocks.casing(BlockSLCasing.FIELD_COIL, 4), partNanite),
                s(circuit(circuitTier, 4), partNanite)));
    }

    private static void registerConduitThroats() {
        // SL-Q13 Conduit Throat Mk I (24 Bu/t). The card's Field Generator UXV x2 -> UMV x4 (B-72 stopgap).
        BTSRecipeGuard.recipe(
            "SL-Q13",
            () -> assemble(
                BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk1, 1),
                600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(entangled(CondensateType.SpaceTime, 28 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 16), N4),
                s(item(ItemList.Field_Generator_UMV, 4), N5),
                s(c2(BlockSLCasing2.EDDINGTON_WALL, 4), N3)));

        // SL-Q14 Conduit Throat Mk II (384 Bu/t). Built before T7: the Agent, not Ergomatter.
        BTSRecipeGuard.recipe(
            "SL-Q14",
            () -> assemble(
                BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk2, 1),
                900 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(ours(SLCondensates.entangledAgent, 32_000)),
                s(BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk1, 4), N4),
                s(item(ItemList.Field_Generator_UMV, 16), N5),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 32), N4)));
    }

    private static void registerEyeCoreAndChartRecipes() {
        // SL-Q21 Intergalactic Upgrade Core (T6 -> T7, the Magnetar Collapse). As revised: no Galactic core (D-49
        // consumed it), Throat Mk I x2 for Mk III, Magnetar Matter 4,608 L + Agent 32,000 L (halved, the Stability
        // Link carries the milestone). Q-22 FAILED (MagMatter needs Universium): SpaceTime Condensate +32,000 L
        // instead of MagMatter Condensate. Four condensates at most: the card's 64,000 L of White Dwarf Matter
        // condensate becomes 48 dense White Dwarf Matter plates (62,208 L). FG UXV x32 -> UMV x64 (B-72).
        BTSRecipeGuard.recipe(
            "SL-Q21",
            () -> assemble(
                BTSRecipeGuard.stack(SLQuasarItems.intergalacticUpgradeCore, 1),
                3_000 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLRealityFluids.entangledMagnetar, 4_608),
                    ours(SLCondensates.entangledAgent, 32_000),
                    entangled(CondensateType.SpaceTime, 1_120 * INGOTS),
                    ours(SLCondensates.entangledBlackDwarf, 448 * INGOTS)),
                s(item(ItemList.MetaMaterial_FieldManipulator2, 16), N6),
                s(item(ItemList.MetaMaterial_Shielding2, 16), N6),
                s(BTSRecipeGuard.stack(SLQuasarItems.conduitThroatMk1, 2), N4),
                s(item(ItemList.Field_Generator_UMV, 64), N5),
                s(circuit(Materials.UXV, 32), N5),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 64), N3),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.WhiteDwarfMatter, 48), N6)));

        // SL-Q22 Supermassive Seed Core (T7 -> T8, the Galactic Merger): T7's product. Ergomatter 128,000 L (halved)
        // + Magnetar Matter 2,304 L, Bastion 64, metamaterials 64.
        BTSRecipeGuard.recipe(
            "SL-Q22",
            () -> assemble(
                BTSRecipeGuard.stack(SLQuasarItems.supermassiveSeedCore, 1),
                3_600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLRealityFluids.entangledErgomatter, 128_000),
                    ours(SLRealityFluids.entangledMagnetar, 2_304)),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 64), N3),
                s(item(ItemList.MetaMaterial_ResonanceChamber3, 32), N7),
                s(item(ItemList.MetaMaterial_FieldManipulator2, 32), N6)));

        // SL-Q24 Star Chart: Triangulum (Eye T7), gated on Magnetar Matter (T6). Sensor UXV x2 -> UMV x4 (B-72).
        BTSRecipeGuard.recipe(
            "SL-Q24",
            () -> assemble(
                BTSRecipeGuard.stack(SLQuasarItems.starChartTriangulum, 1),
                600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(ours(SLRealityFluids.entangledMagnetar, 2_304), entangled(CondensateType.SpaceTime, 28 * INGOTS)),
                s(item(ItemList.Tool_DataOrb, 1), N4),
                s(item(ItemList.Sensor_UMV, 4), N5),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 1), N3)));

        // SL-Q25 Star Chart: Milky Way (Eye T8), gated on Ergomatter (T7). A Bastion Plate where Triangulum has a
        // Casimir Plate keeps the two item sets apart.
        BTSRecipeGuard.recipe(
            "SL-Q25",
            () -> assemble(
                BTSRecipeGuard.stack(SLQuasarItems.starChartMilkyWay, 1),
                600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLRealityFluids.entangledErgomatter, 4_000),
                    entangled(CondensateType.SpaceTime, 28 * INGOTS)),
                s(item(ItemList.Tool_DataOrb, 1), N4),
                s(item(ItemList.Sensor_UMV, 4), N6),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 1), N3)));
    }

    private static void registerLatticeNodes() {
        // SL-Q31 Containment Node L2 (D-51): an L1 node + 16,000 L Entangled Superdense Ergomatter + 4,608 L
        // Entangled Magnetar Matter + 4 any-MAX circuits. Condensate Assembler, MAX.
        BTSRecipeGuard.recipe(
            "SL-Q31",
            () -> assemble(
                c4(BlockSLCasing4.NODE_L2, 1),
                600 * SECONDS,
                TierEU.RECIPE_MAX,
                cond(ours(SLRealityFluids.entangledSuperdense, 16_000), ours(SLRealityFluids.entangledMagnetar, 4_608)),
                s(c4(BlockSLCasing4.NODE_L1, 1), N6),
                s(circuit(Materials.MAX, 4), N5)));

        // SL-Q32 Containment Node L3 (D-51): an L2 node + 48,000 L Entangled Superdense Ergomatter + 9,216 L each
        // of Entangled Magnetar and Black Dwarf Matter + 4 any-MAX circuits. Condensate Assembler, MAX.
        BTSRecipeGuard.recipe(
            "SL-Q32",
            () -> assemble(
                c4(BlockSLCasing4.NODE_L3, 1),
                900 * SECONDS,
                TierEU.RECIPE_MAX,
                cond(
                    ours(SLRealityFluids.entangledSuperdense, 48_000),
                    ours(SLRealityFluids.entangledMagnetar, 9_216),
                    ours(SLCondensates.entangledBlackDwarf, 9_216)),
                s(c4(BlockSLCasing4.NODE_L2, 1), N6),
                s(circuit(Materials.MAX, 4), N6)));

        // SL-Q33 Containment Node L4 (Constrained Eternity): an L3 node, 8 Eternity + 8 MagMatter plates, 144,000 L
        // Entangled Superdense Ergomatter, 18,432 L Entangled Magnetar Matter, 2,880 L Eternity condensate, 16 any-MAX
        // circuits. Condensate Assembler, MAX x4.
        BTSRecipeGuard.recipe(
            "SL-Q33",
            () -> assemble(
                c4(BlockSLCasing4.NODE_L4, 1),
                1_200 * SECONDS,
                TierEU.RECIPE_MAX * 4,
                cond(
                    ours(SLRealityFluids.entangledSuperdense, 144_000),
                    ours(SLRealityFluids.entangledMagnetar, 18_432),
                    entangled(CondensateType.Eternity, 2_880)),
                s(c4(BlockSLCasing4.NODE_L3, 1), N7),
                s(req(OrePrefixes.plate, Materials.Eternity, 8), N7),
                s(req(OrePrefixes.plate, Materials.MagMatter, 8), N7),
                s(circuit(Materials.MAX, 16), N6)));
    }

    private static Slot s(Object stacks, NaniteTier tier) {
        final Slot slot = new Slot(tier);
        final ItemStack[] parts = stacks instanceof ItemStack[] ? (ItemStack[]) stacks
            : new ItemStack[] { (ItemStack) stacks };
        for (ItemStack part : parts) {
            nn(part, "an item input");
            int left = part.stackSize;
            while (left > 0) {
                final int n = Math.min(64, left);
                slot.stacks.add(GTUtility.copyAmount(n, part));
                left -= n;
            }
        }
        return slot;
    }

    private static FluidStack[] cond(FluidStack... condensates) {
        return condensates;
    }

    /**
     * One Condensate Assembler recipe: one nanite tier per item stack, at most 16 item stacks and 4 condensates; GT
     * must keep it (an empty addTo throws, so the guard counts a skip).
     */
    private static void assemble(ItemStack output, int ticks, long eut, FluidStack[] condensates, Slot... slots) {
        added(
            condensateAssembly(output, ticks, eut, condensates, slots),
            TecTechRecipeMaps.condensateAssemblingRecipes);
    }

    /** {@link #assemble}'s builder, not yet added (SL-Q31 hides it in NEI first). */
    private static GTRecipeBuilder condensateAssembly(ItemStack output, int ticks, long eut, FluidStack[] condensates,
        Slot... slots) {
        final List<ItemStack> items = new ArrayList<>();
        final List<NaniteTier> tiers = new ArrayList<>();
        for (Slot slot : slots) {
            for (ItemStack stack : slot.stacks) {
                items.add(stack);
                tiers.add(slot.tier);
            }
        }
        if (items.size() > 16) {
            throw new IllegalStateException(
                "the Condensate Assembler takes at most 16 item stacks, got " + items.size());
        }
        if (condensates.length > 4) {
            throw new IllegalStateException("the Condensate Assembler takes at most 4 condensates");
        }
        return GTValues.RA.stdBuilder()
            .itemInputs(items.toArray(new ItemStack[0]))
            .fluidInputs(condensates)
            .itemOutputs(nn(output, "the output"))
            .metadata(NANITE_TIERS, tiers.toArray(new NaniteTier[0]))
            .duration(ticks)
            .eut(eut);
    }

    /** {@code builder.addTo(map)}, throwing if GT kept nothing (so the guard counts a skip). */
    private static Collection<GTRecipe> added(GTRecipeBuilder builder, RecipeMap<?> map) {
        final Collection<GTRecipe> recipes = builder.addTo(map);
        if (recipes == null || recipes.isEmpty()) {
            throw new IllegalStateException("GT rejected the recipe for " + map.unlocalizedName);
        }
        return recipes;
    }

    /** {@code litres} of GT's entangled {@code type}, checked against GT's half-unit rule. */
    private static FluidStack entangled(CondensateType type, int litres) {
        return nn(type.getEntangled(litres), "entangled " + type.name());
    }

    /**
     * {@code litres} of one of the addon's condensates: whatever fluid the Condensate Generator makes from the same
     * source fluid (ours, or GT's if GT condenses that source too), so the recipe asks for what a network can hold.
     * Throws (a logged skip) if no generator recipe makes it. Amounts must be multiples of half the unit (72 L for the
     * 144 L molten matter, 500 L for the 1,000 L fluids).
     */
    private static FluidStack ours(Fluid condensate, int litres) {
        final Fluid fluid = nn(condensate, "an addon condensate");
        final Fluid made = madeCondensate(fluid);
        if (made == null) {
            throw new IllegalStateException("no Condensate Generator recipe makes " + fluid.getName());
        }
        final int unit = unitOf(fluid);
        if (litres % (unit / 2) != 0) {
            throw new IllegalArgumentException(
                litres + " L of " + fluid.getName() + " is not a multiple of half its " + unit + " L unit");
        }
        return new FluidStack(made, litres);
    }

    /** 144 for the molten-matter condensates (White / Black Dwarf, Magnetar, Dark Matter), 1,000 for the rest. */
    private static int unitOf(Fluid condensate) {
        if (condensate == SLCondensates.entangledWhiteDwarf || condensate == SLCondensates.entangledBlackDwarf
            || condensate == SLRealityFluids.entangledMagnetar
            || condensate == SLRealityFluids.entangledDarkMatter) {
            return 144;
        }
        return 1_000;
    }

    /**
     * The condensate a generator makes in place of {@code ours}: {@code ours} itself if a recipe outputs it, else
     * the output of a recipe on the same source fluid (BEC's resolution), else null.
     */
    private static Fluid madeCondensate(Fluid ours) {
        for (GTRecipe recipe : TecTechRecipeMaps.condensateGeneratorRecipes.getAllRecipes()) {
            if (recipe == null || recipe.mFluidOutputs == null) continue;
            for (FluidStack out : recipe.mFluidOutputs) {
                if (out != null && out.getFluid() == ours) return ours;
            }
        }
        final Fluid source = sourceOf(ours);
        return CondensateGeneratorRecipes.condensateOf(source);
    }

    /** The source fluid of one of our condensates, for the resolution above. */
    private static Fluid sourceOf(Fluid condensate) {
        final FluidStack stack;
        if (condensate == SLCondensates.entangledWhiteDwarf) stack = Materials.WhiteDwarfMatter.getMolten(1L);
        else if (condensate == SLCondensates.entangledBlackDwarf) stack = Materials.BlackDwarfMatter.getMolten(1L);
        else if (condensate == SLCondensates.entangledStarMatter) stack = Materials.RawStarMatter.getFluid(1L);
        else if (condensate == SLCondensates.entangledExcitedPlasma) return SLFluids.excitedStellarPlasma;
        else if (condensate == SLCondensates.entangledHyperdense) return SLFluids.hyperdenseStellarMixture;
        else if (condensate == SLCondensates.entangledAgent) return SLFluids.antipolarizationAgent;
        else if (condensate == SLRealityFluids.entangledDarkMatter) return SLRealityFluids.darkMatter;
        else if (condensate == HomogenyFluids.entangledDegenerate) return HomogenyFluids.degenerateStellarMixture;
        else if (condensate == SLRealityFluids.entangledMagnetar) return SLFluids.magnetarMatter;
        else if (condensate == SLRealityFluids.entangledErgomatter) return SLQuasarFluids.ergomatter;
        else if (condensate == SLRealityFluids.entangledSuperdense) return SLQuasarFluids.superdenseErgomatter;
        else return null;
        return stack == null ? null : stack.getFluid();
    }

    /** Huge Neutronium Fluid Pipe, else Large, else 6 Neutronium plates per pipe (as SL-K03). */
    private static ItemStack[] neutroniumPipes(int count) {
        final ItemStack huge = GTOreDictUnificator.get(OrePrefixes.pipeHuge, Materials.Neutronium, count);
        if (huge != null) return new ItemStack[] { huge };
        final ItemStack large = GTOreDictUnificator.get(OrePrefixes.pipeLarge, Materials.Neutronium, count);
        if (large != null) return new ItemStack[] { large };
        return new ItemStack[] { req(OrePrefixes.plate, Materials.Neutronium, Math.min(64, count * 6)) };
    }

    private static ItemStack c2(int meta, int count) {
        return SLBlocks.casing2(meta, count);
    }

    private static ItemStack item(ItemList entry, int count) {
        return nn(entry.get(count), "ItemList." + entry.name());
    }

    private static ItemStack circuit(Materials tier, int count) {
        return req(OrePrefixes.circuit, tier, count);
    }

    private static ItemStack req(OrePrefixes prefix, Materials material, int count) {
        return BTSRecipeGuard.req(prefix, material, count);
    }

    private static <T> T nn(T value, String what) {
        return BTSRecipeGuard.nn(value, what);
    }

    private static ItemStack c4(int meta, int count) {
        return SLBlocks.casing4(meta, count);
    }

    /** One group of item inputs that all take the same nanite tier (stacks above 64 are split). */
    private static final class Slot {

        final List<ItemStack> stacks = new ArrayList<>();
        final NaniteTier tier;

        Slot(NaniteTier tier) {
            this.tier = tier;
        }
    }

    public static void registerEyeAndKerrRecipes() {
        eyeT1();
        kerrT2();
        stellar();
        remnant();
    }

    private static void eyeT1() {
        // SL-B20 Stabiliser Pylon (x6 per Eye). Replaces SL-P21; P21's Super Coolant gives way to two tier-I
        // metamaterials, its SpaceTime stays (as condensate).
        BTSRecipeGuard.recipe(
            "SL-B20",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.stabiliserPylon, 1),
                1_800 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(
                    entangled(CondensateType.SpaceTime, 256 * INGOTS),
                    entangled(CondensateType.Neutronium, 64 * INGOTS),
                    entangled(CondensateType.Space, 16 * INGOTS),
                    entangled(CondensateType.Time, 16 * INGOTS)),
                s(tectech(CustomItemList.EOH_Reinforced_Spatial_Casing, 32), N4),
                s(tectech(CustomItemList.EOH_Reinforced_Temporal_Casing, 16), N4),
                s(tectech(CustomItemList.EOH_Infinite_Energy_Casing, 16), N3),
                s(item(ItemList.Field_Generator_UMV, 8), N3),
                s(BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Neutronium, 16L), N1),
                s(circuit(Materials.UMV, 8), N2),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 16), N1),
                s(item(ItemList.MetaMaterial_FieldManipulator1, 4), N4),
                s(item(ItemList.MetaMaterial_Shielding1, 8), N2)));

        // SL-B21 Star Chart: Sol. Replaces SL-P22.
        BTSRecipeGuard.recipe(
            "SL-B21",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.starChartSol, 1),
                120 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, INGOTS)),
                s(dataOrb(), N1),
                s(circuit(Materials.UMV, 1), N2),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.Infinity, 4L), N1),
                s(item(ItemList.MetaMaterial_SensorArray1, 1), N3)));

        // SL-B22 Stellar Field Sensor Hatch (MTE 28116, 8 per Eye). Replaces SL-E07.
        BTSRecipeGuard.recipe(
            "SL-B22",
            () -> assemble(
                BTSRecipeGuard
                    .nn(GTNRItemList.BeyondStellarFieldSensor.get(1), "GTNRItemList.BeyondStellarFieldSensor.get(1)")
                    .copy(),
                60 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 4 * INGOTS)),
                s(item(ItemList.Hull_UMV, 1), N2),
                s(item(ItemList.Sensor_UMV, 2), N3),
                s(item(ItemList.MetaMaterial_SensorArray1, 1), N4),
                s(circuit(Materials.UMV, 2), N2),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.SpaceTime, 4L), N1)));
    }

    private static void kerrT2() {
        // SL-B31 Kerr Density Upgrade. Replaces SL-K04 (Q-B1: no research step). Excited DTEC (not a condensate)
        // gives way to the Field Manipulators, Valves and Space.
        BTSRecipeGuard.recipe(
            "SL-B31",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.kerrDensityUpgrade, 1),
                3_600 * SECONDS,
                TierEU.RECIPE_UMV * 4,
                cond(
                    ours(SLCondensates.entangledStarMatter, 4_000_000),
                    entangled(CondensateType.SpaceTime, 4_096 * INGOTS),
                    entangled(CondensateType.Space, 64 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 64), N1),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 64), N1),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Infinity, 64), N1),
                s(item(ItemList.Field_Generator_UMV, 32), N3),
                s(circuit(Materials.UMV, 32), N2),
                s(SLBlocks.casing(BlockSLCasing.FIELD_COIL, 32), N2),
                s(item(ItemList.Black_Hole_Opener, 32), N4),
                s(SLBlocks.casing(BlockSLCasing.INJECTOR_MK3, 16), N3),
                s(item(ItemList.MetaMaterial_FieldManipulator1, 8), N4),
                s(item(ItemList.MetaMaterial_ElectrograviticValve1, 8), N3)));

        // SL-B32 Bastion Plate x64 = 16 SL-P18 crafts' metals plus 4 Shielding I. Replaces SL-P18.
        BTSRecipeGuard.recipe(
            "SL-B32",
            () -> assemble(
                SLBlocks.casing(BlockSLCasing.BASTION, 64),
                2_400 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.Infinity, 256 * INGOTS)),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 64), N1),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 32), N1),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.TranscendentMetal, 32L), N2),
                s(BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Infinity, 16L), N2),
                s(item(ItemList.MetaMaterial_Shielding1, 4), N3)));

        // SL-B33 Casimir Plate x16. Replaces SL-P19.
        BTSRecipeGuard.recipe(
            "SL-B33",
            () -> assemble(
                SLBlocks.casing(BlockSLCasing.CASIMIR, 16),
                600 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 16 * INGOTS), entangled(CondensateType.Space, 8 * INGOTS)),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, 32L), N1),
                s(BTSRecipeGuard.req(OrePrefixes.foil, Materials.SpaceTime, 64L), N2),
                s(item(ItemList.MetaMaterial_FieldManipulator1, 2), N4),
                s(item(ItemList.MetaMaterial_Waveguide1, 2), N3)));

        // SL-B34 Harmonic Lining x64: a batch ALTERNATIVE (Q-B3). SL-P12 (x4, Assembler) stays: Kerr T1 is pre-BEC.
        BTSRecipeGuard.recipe(
            "SL-B34",
            () -> assemble(
                SLBlocks.casing2(BlockSLCasing2.LINING, 64),
                1_800 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.Infinity, 64 * INGOTS)),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, 72L), N1),
                s(BTSRecipeGuard.req(OrePrefixes.foil, Materials.Infinity, 96L), N1),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.TranscendentMetal, 12L), N2),
                s(item(ItemList.MetaMaterial_Shielding1, 2), N3)));
    }

    private static void stellar() {
        // SL-B30 Stellar Mass Core (T1 -> T2). Replaces SL-E03; the gate stays 256,000 L of Raw Star Matter.
        BTSRecipeGuard.recipe(
            "SL-B30",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.stellarMassCore, 1),
                2_400 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(
                    ours(SLCondensates.entangledStarMatter, 256_000),
                    entangled(CondensateType.SpaceTime, 256 * INGOTS),
                    entangled(CondensateType.Infinity, 512 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.BEAM_BAND, 32), N2),
                s(item(ItemList.Field_Generator_UMV, 16), N3),
                s(circuit(Materials.UMV, 32), N2),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(16), N1),
                s(item(ItemList.Emitter_UMV, 8), N3),
                s(BTSRecipeGuard.stack(SLItems.stellarIgnitionCharge, 16), N4),
                s(item(ItemList.MetaMaterial_EnergyConduit1, 4), N3)));

        // SL-B40 Beam Band Casing x32 (Eye T2 band). Replaces SL-P15.
        BTSRecipeGuard.recipe(
            "SL-B40",
            () -> assemble(
                SLBlocks.casing(BlockSLCasing.BEAM_BAND, 32),
                3_600 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 128 * INGOTS), ours(SLCondensates.entangledStarMatter, 4_000)),
                s(tectech(CustomItemList.EOH_Reinforced_Spatial_Casing, 2), N4),
                s(SLBlocks.casing(BlockSLCasing.QUADRUPOLE, 2), N3),
                s(item(ItemList.Emitter_UMV, 4), N3),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(8), N1),
                s(item(ItemList.MetaMaterial_Waveguide1, 2), N3)));

        // SL-B41 Star Chart: Sirius A. Replaces SL-P23.
        BTSRecipeGuard.recipe(
            "SL-B41",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.starChartSiriusA, 1),
                120 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(ours(SLCondensates.entangledStarMatter, 10_000), entangled(CondensateType.SpaceTime, INGOTS)),
                s(dataOrb(), N1),
                s(circuit(Materials.UMV, 1), N2),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(1), N1),
                s(item(ItemList.MetaMaterial_SensorArray1, 1), N3)));

        // SL-B50 Shell-Burning Core (T2 -> T3). Replaces SL-E04; ESPM 128,000 L stays the gate.
        BTSRecipeGuard.recipe(
            "SL-B50",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.shellBurningCore, 1),
                3_600 * SECONDS,
                TierEU.RECIPE_UMV * 2,
                cond(
                    ours(SLCondensates.entangledExcitedPlasma, 128_000),
                    entangled(CondensateType.SpaceTime, 512 * INGOTS),
                    entangled(CondensateType.TranscendentMetal, 512 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.JET_CRESCENT, 32), N2),
                s(item(ItemList.Field_Generator_UMV, 24), N3),
                s(circuit(Materials.UMV, 48), N2),
                s(SLBlocks.casing(BlockSLCasing.FIELD_COIL, 16), N2),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(24), N1),
                s(item(ItemList.Emitter_UMV, 12), N3),
                s(item(ItemList.MetaMaterial_ResonanceChamber2, 4), N5),
                s(item(ItemList.MetaMaterial_WaveFocus1, 4), N4)));

        // SL-B51 Jet Crescent Casing x32 (Eye T3 band). Replaces SL-P16; 4,000 L Raw Star Matter per block as before.
        BTSRecipeGuard.recipe(
            "SL-B51",
            () -> assemble(
                SLBlocks.casing(BlockSLCasing.JET_CRESCENT, 32),
                4_800 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(
                    ours(SLCondensates.entangledStarMatter, 128_000),
                    entangled(CondensateType.SpaceTime, 64 * INGOTS),
                    ours(SLCondensates.entangledExcitedPlasma, 1_000)),
                s(tectech(CustomItemList.EOH_Reinforced_Temporal_Casing, 2), N4),
                s(SLBlocks.casing(BlockSLCasing.FIELD_COIL, 4), N2),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Infinity, 16), N1),
                s(item(ItemList.Emitter_UMV, 4), N3),
                s(item(ItemList.MetaMaterial_WaveFocus1, 2), N3)));

        // SL-B52 Star Chart: Arcturus. Replaces SL-P24.
        BTSRecipeGuard.recipe(
            "SL-B52",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.starChartArcturus, 1),
                120 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(ours(SLCondensates.entangledExcitedPlasma, 1_000), entangled(CondensateType.SpaceTime, INGOTS)),
                s(dataOrb(), N1),
                s(circuit(Materials.UMV, 1), N2),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.TranscendentMetal, 4L), N1),
                s(item(ItemList.MetaMaterial_SensorArray1, 1), N3)));

        // SL-B60 Galactic Upgrade Core (T3 -> T4, Core Collapse). Replaces SL-E02; HSM 32,000 L stays the gate.
        BTSRecipeGuard.recipe(
            "SL-B60",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.galacticUpgradeCore, 1),
                4_800 * SECONDS,
                TierEU.RECIPE_UMV * 4,
                cond(
                    ours(SLCondensates.entangledHyperdense, 32_000),
                    entangled(CondensateType.SpaceTime, 1_024 * INGOTS),
                    entangled(CondensateType.TranscendentMetal, 1_024 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 64), N2),
                s(item(ItemList.Field_Generator_UMV, 32), N3),
                s(circuit(Materials.UMV, 64), N2),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 32), N3),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(32), N1),
                s(item(ItemList.Emitter_UMV, 16), N3),
                s(item(ItemList.MetaMaterial_ResonanceChamber2, 16), N5),
                s(item(ItemList.MetaMaterial_FieldManipulator1, 16), N4)));

        // SL-B61 Star Chart: Neutron Star. Replaces SL-P25.
        BTSRecipeGuard.recipe(
            "SL-B61",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.starChartNeutronStar, 1),
                120 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(ours(SLCondensates.entangledHyperdense, 1_000)),
                s(dataOrb(), N1),
                s(circuit(Materials.UMV, 1), N2),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 1), N2),
                s(item(ItemList.MetaMaterial_SensorArray1, 1), N3)));
    }

    private static void remnant() {
        // SL-B62 Galactic Shell Plating x64: a batch ALTERNATIVE (Q-B2). SL-P17 (HSM, the T4 gate) stays; this one
        // needs White Dwarf Matter, so it only exists once the Eye runs T4 and never gates T4.
        BTSRecipeGuard.recipe(
            "SL-B62",
            () -> assemble(
                SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 64),
                4_800 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(ours(SLCondensates.entangledHyperdense, 500), ours(SLCondensates.entangledWhiteDwarf, 4 * INGOTS)),
                s(AssemblyLineRecipes.denseQuasarPlates(Materials.Infinity, 32), N1),
                s(BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.TranscendentMetal, 8L), N2),
                s(BTSRecipeGuard.req(OrePrefixes.plate, Materials.CosmicNeutronium, 32L), N1),
                s(BTSRecipeGuard.req(OrePrefixes.ingot, Materials.TranscendentMetal, 64L), N1),
                s(item(ItemList.MetaMaterial_Shielding1, 2), N3)));

        // SL-B70 Subspace Cooling Core (T4 -> T5). Replaces SL-E05. White Dwarf nanites and metamaterials are T4
        // products: legal for the core that leaves T4. UMV parts x2, not UXV: RC-2's UXV Field Generator / Sensor /
        // Emitter need molten Universium and MHDCSM, which only Eye T10 makes with the TecTech Eye replaced (B-72).
        BTSRecipeGuard.recipe(
            "SL-B70",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.subspaceCoolingCore, 1),
                4_800 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLCondensates.entangledWhiteDwarf, 1_024 * INGOTS),
                    entangled(CondensateType.DimensionallyShiftedSuperfluid, 256_000),
                    entangled(CondensateType.SpaceTime, 1_024 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 64), N2),
                s(item(ItemList.Field_Generator_UMV, 32), N4),
                s(circuit(Materials.UXV, 16), N3),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 32), N3),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(48), N1),
                s(item(ItemList.Sensor_UMV, 16), N4),
                s(item(ItemList.MetaMaterial_SensorArray2, 4), N6),
                s(item(ItemList.MetaMaterial_FieldManipulator2, 4), N6)));

        // SL-B71 Star Chart: Sirius B. Replaces SL-P35 (1,008 L: 7 ingots, the half-unit rule).
        BTSRecipeGuard.recipe(
            "SL-B71",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.starChartSiriusB, 1),
                120 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(ours(SLCondensates.entangledWhiteDwarf, 7 * INGOTS)),
                s(dataOrb(), N1),
                s(circuit(Materials.UXV, 1), N3),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 1), N2),
                s(item(ItemList.MetaMaterial_SensorArray2, 1), N6)));

        // SL-B80 Magnetar Seed Core (T5 -> T6, the Magnetar Merger). Replaces SL-E06; adds the merger's White Dwarf
        // Matter (D-49 answer 1, Q-B14). Black Dwarf nanites and Chamber III are T5-legal. UMV parts x2 (B-72).
        BTSRecipeGuard.recipe(
            "SL-B80",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.magnetarSeedCore, 1),
                6_000 * SECONDS,
                TierEU.RECIPE_UXV * 2,
                cond(
                    ours(SLCondensates.entangledBlackDwarf, 256 * INGOTS),
                    ours(SLCondensates.entangledAgent, 64_000),
                    ours(SLCondensates.entangledWhiteDwarf, 256 * INGOTS),
                    entangled(CondensateType.SpaceTime, 2_048 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 64), N2),
                s(item(ItemList.Field_Generator_UMV, 64), N4),
                s(circuit(Materials.UXV, 32), N3),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 32), N2),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(64), N1),
                s(item(ItemList.Emitter_UMV, 32), N4),
                s(item(ItemList.MetaMaterial_ResonanceChamber3, 4), N7),
                s(item(ItemList.MetaMaterial_Shielding2, 4), N6)));

        // SL-B81 Star Chart: SGR 1806-20. Replaces SL-P37.
        BTSRecipeGuard.recipe(
            "SL-B81",
            () -> assemble(
                BTSRecipeGuard.stack(SLItems.starChartMagnetar, 1),
                120 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(ours(SLCondensates.entangledBlackDwarf, 7 * INGOTS), ours(SLCondensates.entangledAgent, 1_000)),
                s(dataOrb(), N1),
                s(circuit(Materials.UXV, 1), N3),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(1), N1),
                s(item(ItemList.MetaMaterial_SensorArray3, 1), N7)));
    }

    private static ItemStack dataOrb() {
        return item(ItemList.Tool_DataOrb, 1);
    }

    private static ItemStack tectech(CustomItemList entry, int count) {
        return BTSRecipeGuard.nn(entry.hasBeenSet() ? entry.get(count) : null, "CustomItemList." + entry.name());
    }

    public static void registerFieldGeneratorUpgrades() {
        FieldGeneratorUpgrade.register();
    }

    private static final class FieldGeneratorUpgrade {

        private static final String[] FAMILY_LIST = { "SpacetimeCompressionFieldGeneratorTier",
            "TimeAccelerationFieldGeneratorTier", "StabilisationFieldGeneratorTier" };
        private static final int COMPRESSION = 0, TIME = 1, STABILISATION = 2;
        private static final String[] FAMILY_NAMES = { "Spacetime Compression", "Time Dilation", "Stabilisation" };
        /** The casing each family's generator is built in: the old generator takes its place (and its nanite). */
        private static final CustomItemList[] SHELLS = { CustomItemList.EOH_Reinforced_Spatial_Casing,
            CustomItemList.EOH_Reinforced_Temporal_Casing, CustomItemList.EOH_Infinite_Energy_Casing };
        private static final int MAX_ITEMS = 16, MAX_CONDENSATES = 4;

        /** Every recipe registered here, for {@code /btseye bec}. */
        private static final List<GTRecipe> OURS = new ArrayList<>();

        // ================================================================================== registration

        public static void register() {
            OURS.clear();
            final Snapshot[][] gt = new Snapshot[3][9];
            for (int f = 0; f < 3; f++) {
                for (int t = 0; t < 9; t++) {
                    gt[f][t] = Snapshot.of(generator(f, t, 1));
                }
            }
            for (int t = 1; t <= ItemFieldRetrofitKit.TIERS; t++) {
                final int tier = t;
                BTSRecipeGuard.recipe(id(0, t), () -> upgrade(gt, COMPRESSION, tier));
                BTSRecipeGuard.recipe(id(1, t), () -> upgrade(gt, TIME, tier));
                BTSRecipeGuard.recipe(id(3, t), () -> kit(gt, COMPRESSION, tier));
                BTSRecipeGuard.recipe(id(4, t), () -> kit(gt, TIME, tier));
                BTSRecipeGuard.recipe(id(2, t), () -> stabilisation(gt, tier));
            }
            final int expected = 5 * ItemFieldRetrofitKit.TIERS;
            final int made = OURS.size();
            if (made == expected) {
                GTNeverReset.LOG.info(
                    "[BTS] Field-generator upgrade path: {} Condensate Assembler recipes + the Retrofit Frame (tier t-1 -> t, "
                        + "the controller stays inside), 0 skipped.",
                    OURS.size());
            } else {
                GTNeverReset.LOG.error(
                    "[BTS] Field-generator upgrade path: only {} of {} recipes registered (see the SKIPPED lines above).",
                    made,
                    expected);
            }
        }

        private static String id(int series, int t) {
            return "SL-U" + series + t;
        }

        /** SL-U0t / SL-U1t: the tier t-1 generator + GT's tier-t minus tier t-1 difference -> the tier t generator. */
        private static void upgrade(Snapshot[][] gt, int family, int t) {
            final Snapshot now = need(gt, family, t), before = need(gt, family, t - 1);
            final List<Part> parts = new ArrayList<>();
            parts.add(new Part(generator(family, t - 1, 1), now.naniteOf(shell(family))));
            parts.addAll(now.minus(before, Collections.<String>emptySet()));
            assemble(generator(family, t, 1), parts, now.condensatesMinus(before), now);
        }

        /** SL-U3t / SL-U4t: a Retrofit Frame + exactly SL-U0t's / SL-U1t's difference -> the Retrofit Kit of tier t. */
        private static void kit(Snapshot[][] gt, int family, int t) {
            final Snapshot now = need(gt, family, t), before = need(gt, family, t - 1);
            final List<Part> parts = new ArrayList<>();
            parts.add(
                new Part(stack(SLUpgradeItems.fieldRetrofitKit, ItemFieldRetrofitKit.FRAME, 1), NaniteTier.Carbon));
            parts.addAll(now.minus(before, Collections.<String>emptySet()));
            final int base = family == COMPRESSION ? ItemFieldRetrofitKit.COMPRESSION : ItemFieldRetrofitKit.TIME;
            assemble(
                ItemFieldRetrofitKit.kit(SLUpgradeItems.fieldRetrofitKit, base, t, 1),
                parts,
                now.condensatesMinus(before),
                now);
        }

        /**
         * SL-U2t: the tier t-1 Stabilisation generator + a Compression and a Time Dilation Retrofit Kit of tier t +
         * GT's
         * stabilisation difference (without the two generators, which the kits upgrade in place) -> tier t.
         */
        private static void stabilisation(Snapshot[][] gt, int t) {
            final Snapshot now = need(gt, STABILISATION, t), before = need(gt, STABILISATION, t - 1);
            final ItemStack comp = generator(COMPRESSION, t, 1), time = generator(TIME, t, 1);
            final Set<String> carried = new TreeSet<>();
            carried.add(key(comp));
            carried.add(key(time));
            final List<Part> parts = new ArrayList<>();
            parts.add(new Part(generator(STABILISATION, t - 1, 1), now.naniteOf(shell(STABILISATION))));
            parts.add(
                new Part(
                    ItemFieldRetrofitKit.kit(SLUpgradeItems.fieldRetrofitKit, ItemFieldRetrofitKit.COMPRESSION, t, 1),
                    now.naniteOf(comp)));
            parts.add(
                new Part(
                    ItemFieldRetrofitKit.kit(SLUpgradeItems.fieldRetrofitKit, ItemFieldRetrofitKit.TIME, t, 1),
                    now.naniteOf(time)));
            parts.addAll(now.minus(before, carried));
            assemble(generator(STABILISATION, t, 1), parts, now.condensatesMinus(before), now);
        }

        /** Registers one Condensate Assembler recipe (16 item stacks, 4 condensates at most; GT must keep it). */
        private static void assemble(ItemStack output, List<Part> parts, List<FluidStack> condensates, Snapshot like) {
            final List<ItemStack> items = new ArrayList<>();
            final List<NaniteTier> tiers = new ArrayList<>();
            for (Part part : parts) {
                int left = part.stack.stackSize;
                while (left > 0) {
                    final int n = Math.min(64, left);
                    items.add(GTUtility.copyAmount(n, part.stack));
                    tiers.add(part.nanite);
                    left -= n;
                }
            }
            if (items.size() > MAX_ITEMS) {
                throw new IllegalStateException(
                    "the upgrade needs " + items.size() + " item stacks; the Condensate Assembler takes " + MAX_ITEMS);
            }
            if (condensates.size() > MAX_CONDENSATES) {
                throw new IllegalStateException(
                    "the upgrade needs " + condensates.size()
                        + " condensates; the Condensate Assembler takes "
                        + MAX_CONDENSATES);
            }
            final Collection<GTRecipe> added = GTValues.RA.stdBuilder()
                .itemInputs(items.toArray(new ItemStack[0]))
                .fluidInputs(condensates.toArray(new FluidStack[0]))
                .itemOutputs(output)
                .metadata(NANITE_TIERS, tiers.toArray(new NaniteTier[0]))
                .duration(like.duration)
                .eut(like.eut)
                .addTo(TecTechRecipeMaps.condensateAssemblingRecipes);
            if (added == null || added.isEmpty()) {
                throw new IllegalStateException("GT rejected the Condensate Assembler recipe");
            }
            OURS.addAll(added);
        }

        // ===================================================================================== GT snapshot

        private static Snapshot need(Snapshot[][] gt, int family, int t) {
            final Snapshot s = gt[family][t];
            if (s == null) {
                throw new IllegalStateException(
                    "no GT Condensate Assembler recipe makes the tier-" + t
                        + " "
                        + FAMILY_NAMES[family]
                        + " generator");
            }
            return s;
        }

        private static ItemStack generator(int family, int t, int count) {
            final CustomItemList entry = CustomItemList.valueOf(FAMILY_LIST[family] + t);
            return BTSRecipeGuard.nn(entry.get(count), "CustomItemList." + entry.name());
        }

        private static ItemStack shell(int family) {
            return BTSRecipeGuard.nn(SHELLS[family].get(1), "CustomItemList." + SHELLS[family].name());
        }

        private static ItemStack stack(Item item, int meta, int count) {
            return new ItemStack(BTSRecipeGuard.nn(item, "SLUpgradeItems.fieldRetrofitKit"), count, meta);
        }

        /** Identity of a stack for the difference: item + metadata (NBT ignored, like GT's lookup). */
        private static String key(ItemStack stack) {
            return Item.getIdFromItem(stack.getItem()) + ":" + stack.getItemDamage();
        }

        /** One input: a stack (any size; split into stacks of 64 when registered) and its nanite tier. */
        private static final class Part {

            final ItemStack stack;
            final NaniteTier nanite;

            Part(ItemStack stack, NaniteTier nanite) {
                this.stack = stack;
                this.nanite = nanite;
            }
        }

        /** GT's recipe for one generator, merged by item identity, in GT's input order. */
        private static final class Snapshot {

            final Map<String, ItemStack> items = new LinkedHashMap<>();
            final Map<String, NaniteTier> nanites = new LinkedHashMap<>();
            final Map<Fluid, Integer> condensates = new LinkedHashMap<>();
            int duration;
            long eut;
            NaniteTier lowest;

            /** The GT recipe that makes {@code output} (not one of ours), or null. */
            static Snapshot of(ItemStack output) {
                GTRecipe found = null;
                for (GTRecipe recipe : TecTechRecipeMaps.condensateAssemblingRecipes.getAllRecipes()) {
                    if (recipe == null || recipe.mOutputs == null || recipe.mOutputs.length != 1) continue;
                    if (OURS.contains(recipe)) continue;
                    final ItemStack out = recipe.mOutputs[0];
                    if (out == null || out.getItem() != output.getItem()
                        || out.getItemDamage() != output.getItemDamage()) continue;
                    if (found != null) {
                        GTNeverReset.LOG.warn(
                            "[BTS] Upgrade path: more than one Condensate Assembler recipe makes {}; the first is used.",
                            output.getDisplayName());
                        break;
                    }
                    found = recipe;
                }
                if (found == null) return null;
                final Snapshot s = new Snapshot();
                final NaniteTier[] tiers = found.getMetadata(GTRecipeConstants.NANITE_TIERS);
                for (int i = 0; i < found.mInputs.length; i++) {
                    final ItemStack in = found.mInputs[i];
                    if (in == null || in.getItem() == null || in.stackSize <= 0) continue;
                    final String k = key(in);
                    final ItemStack had = s.items.get(k);
                    if (had == null) s.items.put(k, GTUtility.copyAmountUnsafe(in.stackSize, in));
                    else had.stackSize += in.stackSize;
                    final NaniteTier tier = tiers != null && i < tiers.length ? tiers[i] : null;
                    if (tier != null) {
                        final NaniteTier was = s.nanites.get(k);
                        if (was == null || tier.tier > was.tier) s.nanites.put(k, tier);
                        if (s.lowest == null || tier.tier < s.lowest.tier) s.lowest = tier;
                    }
                }
                FluidStack[] fluids = found.getMetadata(GTRecipeConstants.CONDENSATE_INPUT);
                if (fluids == null) fluids = found.mFluidInputs;
                if (fluids != null) {
                    for (FluidStack fluid : fluids) {
                        if (fluid == null || fluid.getFluid() == null) continue;
                        s.condensates.merge(fluid.getFluid(), fluid.amount, Integer::sum);
                    }
                }
                s.duration = found.mDuration;
                s.eut = found.mEUt;
                return s;
            }

            NaniteTier naniteOf(ItemStack stack) {
                final NaniteTier tier = nanites.get(key(stack));
                if (tier != null) return tier;
                return lowest != null ? lowest : NaniteTier.Carbon;
            }

            /** What this recipe takes more of than {@code before}, skipping the {@code carried} items. */
            List<Part> minus(Snapshot before, Set<String> carried) {
                final List<Part> out = new ArrayList<>();
                for (Map.Entry<String, ItemStack> e : items.entrySet()) {
                    if (carried.contains(e.getKey())) continue;
                    final ItemStack had = before.items.get(e.getKey());
                    final int more = e.getValue().stackSize - (had == null ? 0 : had.stackSize);
                    if (more <= 0) continue;
                    out.add(new Part(GTUtility.copyAmountUnsafe(more, e.getValue()), naniteOf(e.getValue())));
                }
                return out;
            }

            List<FluidStack> condensatesMinus(Snapshot before) {
                final List<FluidStack> out = new ArrayList<>();
                for (Map.Entry<Fluid, Integer> e : condensates.entrySet()) {
                    final Integer had = before.condensates.get(e.getKey());
                    final int more = e.getValue() - (had == null ? 0 : had);
                    if (more > 0) out.add(new FluidStack(e.getKey(), more));
                }
                return out;
            }
        }

        // ===================================================================================== test bench

    }

    public static void registerResonanceChamberAlternatives() {
        BTSRecipeGuard.recipe(
            "SL-G01",
            () -> addChamberAlternative(
                ItemList.MetaMaterial_ResonanceChamber2,
                Materials.WhiteDwarfMatter,
                Materials.SpaceTime,
                null));
        BTSRecipeGuard.recipe(
            "SL-G02",
            () -> addChamberAlternative(
                ItemList.MetaMaterial_ResonanceChamber3,
                Materials.BlackDwarfMatter,
                Materials.WhiteDwarfMatter,
                null));
        BTSRecipeGuard.recipe(
            "SL-G03",
            () -> addChamberAlternative(
                ItemList.MetaMaterial_ResonanceChamber4,
                Materials.MHDCSM,
                Materials.SpaceTime,
                ours(SLRealityFluids.entangledErgomatter, 1_500)));
    }

    private static void addChamberAlternative(ItemList chamber, Materials stock, Materials alternate,
        FluidStack extra) {
        ItemStack output = chamber.get(1);
        ItemStack stockFoil = req(OrePrefixes.foil, stock, 1);
        ItemStack newFoil = req(OrePrefixes.foil, alternate, 2);
        var map = TecTechRecipeMaps.condensateAssemblingRecipes;
        for (GTRecipe recipe : List.copyOf(map.getAllRecipes())) {
            if (recipe.mOutputs == null || recipe.mInputs == null
                || java.util.Arrays.stream(recipe.mOutputs)
                    .noneMatch(output::isItemEqual))
                continue;

            for (int i = 0; i < recipe.mInputs.length; i++) {
                ItemStack input = recipe.mInputs[i];
                if (input == null || !GTUtility.areStacksEqual(stockFoil, input)) continue;

                ItemStack[] items = recipe.mInputs.clone();
                items[i] = newFoil.copy();
                FluidStack[] existing = recipe.getMetadata(GTRecipeConstants.CONDENSATE_INPUT);
                if (existing == null) existing = recipe.mFluidInputs;
                if (existing == null) existing = new FluidStack[0];
                FluidStack[] fluids = existing;
                if (extra != null) {
                    if (existing.length >= 4) throw new IllegalStateException("no condensate slot for the chamber");
                    fluids = java.util.Arrays.copyOf(existing, existing.length + 1);
                    fluids[existing.length] = extra.copy();
                }
                if (!GTValues.RA.stdBuilder()
                    .itemInputs(items)
                    .itemOutputs(recipe.mOutputs)
                    .fluidInputs(fluids)
                    .metadata(NANITE_TIERS, recipe.getMetadata(NANITE_TIERS))
                    .duration(recipe.mDuration)
                    .eut(recipe.mEUt)
                    .addTo(map)
                    .isEmpty()) return;
            }
        }
        throw new IllegalStateException("no compatible resonance chamber recipe for " + chamber.name());
    }

    public static void registerAttractorParts() {
        BTSRecipeGuard.recipe(
            "SL-F04",
            () -> assemble(
                SLP5Items.barrel(1),
                600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(entangled(CondensateType.SpaceTime, 28 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 16), N4),
                s(item(ItemList.Field_Generator_UMV, 4), N5),
                s(SLBlocks.casing2(BlockSLCasing2.JET_COLLIMATOR, 4), N3)));
        BTSRecipeGuard.recipe(
            "SL-F05",
            () -> assemble(
                SLP5Items.barrel(2),
                900 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(ours(SLCondensates.entangledAgent, 32_000)),
                s(BTSRecipeGuard.stack(SLP5Items.injectorBarrelMk1, 4), N4),
                s(item(ItemList.Field_Generator_UMV, 16), N5),
                s(SLBlocks.casing(BlockSLCasing.CASIMIR, 32), N4)));
        BTSRecipeGuard.recipe(
            "SL-F07",
            () -> assemble(
                BTSRecipeGuard.stack(SLP5Items.attractorSeedCore, 1),
                3_600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLRealityFluids.entangledSuperdense, 64_000),
                    ours(SLRealityFluids.entangledErgomatter, 32_000),
                    ours(SLRealityFluids.entangledMagnetar, 2_304)),
                s(SLP5Items.pellet(3, 64), N5),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 64), N3),
                s(item(ItemList.MetaMaterial_ResonanceChamber3, 32), N7),
                s(item(ItemList.MetaMaterial_FieldManipulator2, 32), N6)));
        BTSRecipeGuard.recipe(
            "SL-F08",
            () -> assemble(
                BTSRecipeGuard.stack(SLP5Items.starChartAttractor, 1),
                600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLRealityFluids.entangledSuperdense, 4_000),
                    entangled(CondensateType.SpaceTime, 28 * INGOTS)),
                s(item(ItemList.Tool_DataOrb, 1), N4),
                s(item(ItemList.Sensor_UMV, 4), N6),
                s(SLP5Items.pellet(3, 4), N5)));
    }

    public static void registerHomogenyRecipes() {
        BTSRecipeGuard.recipe(
            "SL-H01",
            () -> assemble(
                GTNRItemList.BeyondHomogeny.get(1),
                3_600 * SECONDS,
                4 * TierEU.RECIPE_UMV,
                cond(
                    ours(SLCondensates.entangledStarMatter, 1_000_000),
                    entangled(CondensateType.SpaceTime, 4_096 * INGOTS),
                    entangled(CondensateType.Infinity, 256 * INGOTS)),
                s(HomogenyBlocks.casing3(BlockSLCasing3.STIRRING_BAND, 16), N2),
                s(HomogenyBlocks.casing3(BlockSLCasing3.VORTEX_INLET, 4), N2),
                s(item(ItemList.Field_Generator_UMV, 16), N3),
                s(item(ItemList.Electric_Pump_UMV, 32), N2),
                s(circuit(Materials.UMV, 32), N2),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 32), N1),
                s(AssemblyLineRecipes.denseQuasarSpaceTime(16), N1),
                s(item(ItemList.MetaMaterial_EnergyConduit1, 4), N3),
                s(item(ItemList.MetaMaterial_FieldManipulator1, 4), N4)));

        BTSRecipeGuard.recipe(
            "SL-H02",
            () -> assemble(
                HomogenyBlocks.casing3(BlockSLCasing3.STIRRING_BAND, 32),
                2_400 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 64 * INGOTS), ours(SLCondensates.entangledStarMatter, 8_000)),
                s(tectech(CustomItemList.EOH_Reinforced_Spatial_Casing, 2), N4),
                s(homogenyDenseInfinity(8), N1),
                s(req(OrePrefixes.frameGt, Materials.SpaceTime, 8), N1),
                s(item(ItemList.Electric_Piston_UMV, 2), N3),
                s(item(ItemList.MetaMaterial_Waveguide1, 2), N3)));

        BTSRecipeGuard.recipe(
            "SL-H03",
            () -> assemble(
                HomogenyBlocks.casing3(BlockSLCasing3.SHEAR_HELIX, 32),
                1_200 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 16 * INGOTS), entangled(CondensateType.Space, 8 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.FIELD_COIL, 4), N2),
                s(req(OrePrefixes.wireGt04, Materials.SuperconductorUMV, 8), N2),
                s(req(OrePrefixes.foil, Materials.Infinity, 32), N1),
                s(item(ItemList.Electric_Motor_UMV, 2), N3),
                s(item(ItemList.MetaMaterial_FieldManipulator1, 1), N4)));

        BTSRecipeGuard.recipe(
            "SL-H04",
            () -> assemble(
                HomogenyBlocks.casing3(BlockSLCasing3.FEED_VESSEL, 32),
                900 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 8 * INGOTS), entangled(CondensateType.Infinity, 16 * INGOTS)),
                s(req(OrePrefixes.plate, Materials.Neutronium, 32), N1),
                s(new ItemStack(nn(BlockQuantumGlass.INSTANCE, "TecTech Quantum Glass"), 8), N1),
                s(item(ItemList.Electric_Pump_UMV, 2), N2),
                s(req(OrePrefixes.frameGt, Materials.Infinity, 4), N1),
                s(item(ItemList.MetaMaterial_Shielding1, 1), N3)));

        BTSRecipeGuard.recipe(
            "SL-H05",
            () -> assemble(
                HomogenyBlocks.casing3(BlockSLCasing3.VORTEX_INLET, 8),
                600 * SECONDS,
                TierEU.RECIPE_UMV,
                cond(entangled(CondensateType.SpaceTime, 16 * INGOTS), ours(SLCondensates.entangledStarMatter, 4_000)),
                s(item(ItemList.Electric_Pump_UMV, 8), N2),
                s(neutroniumPipes(8), N1),
                s(HomogenyBlocks.casing3(BlockSLCasing3.STIRRING_BAND, 4), N2),
                s(circuit(Materials.UMV, 4), N2)));

        BTSRecipeGuard.recipe(
            "SL-H10",
            () -> assemble(
                BTSRecipeGuard.stack(HomogenyItems.homogenyTier2Core, 1),
                4_800 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLCondensates.entangledBlackDwarf, 256 * INGOTS),
                    ours(SLCondensates.entangledWhiteDwarf, 256 * INGOTS),
                    entangled(CondensateType.SpaceTime, 1_024 * INGOTS)),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 64), N2),
                s(HomogenyBlocks.casing3(BlockSLCasing3.FEED_VESSEL, 16), N2),
                s(HomogenyBlocks.casing3(BlockSLCasing3.VORTEX_INLET, 8), N2),
                s(item(ItemList.Field_Generator_UMV, 32), N5),
                s(item(ItemList.Electric_Pump_UMV, 64), N4),
                s(circuit(Materials.UXV, 32), N4),
                s(SLBlocks.casing(BlockSLCasing.BASTION, 32), N2),
                s(item(ItemList.MetaMaterial_ElectrograviticValve2, 4), N6),
                s(item(ItemList.MetaMaterial_FieldManipulator2, 4), N6)));

        BTSRecipeGuard.recipe(
            "SL-H20",
            () -> assemble(
                BTSRecipeGuard.stack(HomogenyItems.homogenyTier3Core, 1),
                6_000 * SECONDS,
                TierEU.RECIPE_MAX,
                cond(
                    ours(SLRealityFluids.entangledDarkMatter, 64 * INGOTS),
                    ours(SLRealityFluids.entangledSuperdense, 32_000),
                    ours(HomogenyFluids.entangledDegenerate, 64_000),
                    entangled(CondensateType.Eternity, 64 * INGOTS)),
                s(HomogenyBlocks.casing3(BlockSLCasing3.ETERNITY_SHELL, 64), N6),
                s(HomogenyBlocks.casing3(BlockSLCasing3.REGION_CRYSTAL, 8), N7),
                s(item(ItemList.Field_Generator_UMV, 128), N6),
                s(item(ItemList.Electric_Pump_UMV, 128), N5),
                s(circuit(Materials.UXV, 64), N5),
                s(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 64), N3),
                s(item(ItemList.MetaMaterial_ResonanceChamber3, 8), N7),
                s(item(ItemList.MetaMaterial_SensorArray3, 4), N7)));

        BTSRecipeGuard.recipe(
            "SL-R12",
            () -> assemble(
                HomogenyBlocks.casing3(BlockSLCasing3.ETERNITY_SHELL, 32),
                3_600 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(ours(HomogenyFluids.entangledDegenerate, 500), entangled(CondensateType.SpaceTime, 32 * INGOTS)),
                s(tectech(CustomItemList.EOH_Reinforced_Temporal_Casing, 2), N4),
                s(homogenyDenseInfinity(8), N1),
                s(req(OrePrefixes.plate, Materials.MagMatter, 1), N5),
                s(req(OrePrefixes.frameGt, Materials.SpaceTime, 8), N2),
                s(item(ItemList.MetaMaterial_Shielding2, 2), N6)));

        BTSRecipeGuard.recipe(
            "SL-R11",
            () -> assemble(
                HomogenyBlocks.casing3(BlockSLCasing3.REGION_CRYSTAL, 16),
                2_400 * SECONDS,
                TierEU.RECIPE_UXV,
                cond(
                    ours(SLRealityFluids.entangledErgomatter, 1_000),
                    ours(SLRealityFluids.entangledSuperdense, 500),
                    ours(HomogenyFluids.entangledDegenerate, 500),
                    entangled(CondensateType.MagMatter, INGOTS)),
                s(new ItemStack(nn(BlockGodforgeGlass.INSTANCE, "TecTech Godforge Glass"), 2), N6),
                s(req(OrePrefixes.block, Materials.Hexanite, 2), N4),
                s(item(ItemList.Emitter_UMV, 4), N5),
                s(item(ItemList.MetaMaterial_WaveFocus2, 2), N6)));
    }

    private static ItemStack[] homogenyDenseInfinity(int count) {
        if (GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 1) == null) {
            ItemStack block = GTOreDictUnificator.get(OrePrefixes.block, Materials.Infinity, count);
            if (block != null) return new ItemStack[] { block };
        }
        return AssemblyLineRecipes.denseQuasarPlates(Materials.Infinity, count);
    }
}
