package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.oredict.OreDictionary;

import com.cleanroommc.modularui.api.RecipeViewerSettings;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiFactory;
import com.cleanroommc.modularui.factory.inventory.InventoryTypes;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.ModularSyncManager;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.glodblock.github.common.item.ItemFluidDrop;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardExpansion;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardMaterials;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardRecipeTemplate;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.PrefixFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.PropertyFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.StringFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.SubTagFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.FluidIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.gui.widget.ScrollingDropdown;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.relauncher.Side;
import gregtech.api.enums.FluidState;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.Material;
import gtPlusPlus.core.material.state.MaterialState;
import io.netty.buffer.Unpooled;

@Mod(
    modid = "wildcardserverqa",
    name = "Wildcard dedicated server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WildcardServerChecks {

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        Path result = Path.of(System.getProperty("gtnr.wildcard.server.result"));
        try {
            require(
                FMLCommonHandler.instance()
                    .getSide() == Side.SERVER,
                "physical dedicated server");
            FakePlayer player = FakePlayerFactory.getMinecraft(
                MinecraftServer.getServer()
                    .worldServerForDimension(0));
            long start = System.nanoTime();
            List<String> initial = WildcardMaterials.expandableMaterialNames();
            long initialNanos = System.nanoTime() - start;
            require(initial.equals(referenceNames()), "complete ordered material list before late registrations");
            checkPanel(player, null);
            checkPanel(player, "Iron");
            checkPanel(player, "WildcardQaMissingMaterial");
            String gtpp = Material.mMaterialsByName.values()
                .stream()
                .map(Material::getInternalName)
                .filter(name -> WildcardMaterials.findOreMaterial(name) instanceof Material)
                .findFirst()
                .orElseThrow(() -> new AssertionError("GT++ material required"));
            checkPanel(player, gtpp);
            checkExtruderRods(player);
            checkExpansionCounts(player);
            checkImportMaterials();
            checkFixedIngredients(player);
            checkSolidifierImport(player);
            checkLateOreNames(initial, initialNanos);
            Files.writeString(result, "PASS\n");
        } catch (Throwable error) {
            Files.writeString(result, "FAIL " + error + "\n");
            throw new AssertionError("wildcard dedicated-server regression", error);
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private static void checkLateOreNames(List<String> initial, long initialNanos) {
        List<String> original = List.copyOf(initial);
        OreDictionary.getOreID("Unknown");
        OreDictionary.getOreID("dustTinyQaOverlappingPrefix");
        OreDictionary.getOreID("dustqaoverlappingprefix");
        OreDictionary.getOreID("plateDoubleQaSecond");
        OreDictionary.getOreID("notAnOrePrefixQaIgnored");
        var names = WildcardMaterials.expandableMaterialNames();
        require(names.contains("QaOverlappingPrefix") && names.contains("QaSecond"), "longest registered prefix");
        require(!names.contains("qaoverlappingprefix"), "first case-insensitive occurrence wins");
        require(names.equals(referenceNames()), "late names keep order, aliases and empty forms");
        long[] elapsed = new long[15];
        for (int i = 0; i < elapsed.length; i++) {
            String material = "QaAppended" + i;
            OreDictionary.getOreID("dust" + material);
            long start = System.nanoTime();
            names = WildcardMaterials.expandableMaterialNames();
            elapsed[i] = System.nanoTime() - start;
            require(
                names.get(names.size() - 1)
                    .equals(material),
                "visible after ore ID allocation " + i);
            require(names == WildcardMaterials.expandableMaterialNames(), "unchanged result snapshot");
        }
        require(names.equals(referenceNames()), "all incremental names match a fresh scan");
        require(initial.equals(original), "previous snapshots must remain unchanged");
        Arrays.sort(elapsed);
        System.out.printf(
            Locale.ROOT,
            "[wildcard-server-qa] names=%d prefixes=%d materials=%d first=%.3f ms appendMedian=%.3f ms%n",
            OreDictionary.getOreNames().length,
            OrePrefixes.VALUES.length,
            names.size(),
            initialNanos / 1e6,
            elapsed[elapsed.length / 2] / 1e6);
    }

    private static List<String> referenceNames() {
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, Materials> nativeNames = new LinkedHashMap<>();
        for (Materials material : Materials.getAll()) {
            if (!WildcardMaterials.isRealMaterial(material)) continue;
            String key = material.mName.toLowerCase(Locale.ROOT);
            nativeNames.putIfAbsent(key, material);
            if (WildcardMaterials.isExpandableMaterial(material)) names.put(key, material.mName);
        }
        for (String ore : OreDictionary.getOreNames()) {
            int longest = 0;
            for (OrePrefixes prefix : OrePrefixes.VALUES) {
                String key = prefix.name();
                if (key.length() > longest && key.length() < ore.length() && ore.startsWith(key))
                    longest = key.length();
            }
            if (longest == 0) continue;
            String name = ore.substring(longest);
            String key = name.toLowerCase(Locale.ROOT);
            if (!nativeNames.containsKey(key)) names.putIfAbsent(key, name);
        }
        return List.copyOf(names.values());
    }

    private static void checkExtruderRods(FakePlayer player) {
        ItemStack mold = ItemList.Shape_Extruder_Rod.get(0);
        ItemStack pattern = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(pattern);
        PatternRecipeMap.write(pattern, RecipeMaps.extruderRecipes.unlocalizedName);
        List<String> materials = List.of("BlackMetal", "BloodSteel", "Hypogen", "Iron");
        WildcardModelState
            .setFilters(pattern, List.of(new StringFilterComponent("^(" + String.join("|", materials) + ")$", true)));
        for (int ingots : new int[] { 1, 32, 33, 64, 128 }) {
            WildcardModelState.setInputs(
                pattern,
                List.of(new PrefixIOComponent(OrePrefixes.ingot, ingots), new SimpleIOComponent(mold, 1)));
            WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.stick, ingots * 2)));
            List<String> checked = new ArrayList<>();
            for (var details : WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)) {
                String name = WildcardMaterials.parseItem(details.getOutputs()[0].getItemStack()).materialName;
                var runtime = CircuitPatternCodec.runtime(details.getPattern(), player.worldObj);
                require(
                    runtime != null && runtime.getAEInputs().length == 1
                        && runtime.getInputs()[0].getStackSize() == ingots
                        && runtime.getOutputs()[0].getStackSize() == ingots * 2L,
                    "AE requests only " + ingots + " ingots for " + name + " rods");
                ItemStack[] molds = CircuitPatternCodec.molds(runtime);
                require(
                    molds.length == 1 && molds[0].stackSize == 0 && GTUtility.areStacksEqual(mold, molds[0]),
                    "non-consumable rod die for " + name);
                checked.add(name);
            }
            require(
                checked.size() == materials.size() && checked.containsAll(materials),
                "extruder materials: " + checked);
            System.out
                .println("[wildcard-server-qa] PASS " + ingots + " ingots -> " + ingots * 2 + " rods: " + checked);
        }
        WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.stick, 128)));
        checkCount(player, pattern, 0);
        PatternRecipeMap.write(pattern, null);
        checkCount(player, pattern, materials.size());
        for (var details : WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)) {
            require(CircuitPatternCodec.molds(details).length == 0, "invalid rod yield must not grant a virtual die");
        }
        WildcardModelState.setFilters(pattern, List.of(new StringFilterComponent("^(Iron|IronMagnetic)$", true)));
        WildcardModelState
            .setInputs(pattern, List.of(new SimpleIOComponent(mold, 1), new PrefixIOComponent(OrePrefixes.ingot, 64)));
        checkCount(player, pattern, 2);
        PatternRecipeMap.write(pattern, RecipeMaps.extruderRecipes.unlocalizedName);
        checkCount(player, pattern, 1);
        WildcardModelState.setInputs(
            pattern,
            List.of(
                SimpleIOComponent.empty(),
                new SimpleIOComponent(mold, 1),
                PrefixIOComponent.empty(),
                new PrefixIOComponent(OrePrefixes.ingot, 64)));
        WildcardModelState
            .setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.stick, 128), SimpleIOComponent.empty()));
        checkCount(player, pattern, 1);
        WildcardModelState.setInputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.ingot, 64)));
        checkCount(player, pattern, 2);
    }

    private static void checkExpansionCounts(FakePlayer player) {
        ItemStack pattern = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(pattern);
        WildcardModelState.setFilters(pattern, List.of(new StringFilterComponent("^(Tin|Lead)$", true)));
        WildcardModelState.setInputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.wireGt01, 1)));
        checkCount(player, pattern, 0);
        WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.cableGt01, 1)));
        checkCount(player, pattern, 2);
        WildcardModelState.setInputs(pattern, List.of(PrefixIOComponent.empty()));
        checkCount(player, pattern, 0);
        WildcardModelState.setInputs(pattern, List.of(new SimpleIOComponent(new ItemStack(Items.clay_ball), 1)));
        WildcardModelState.setOutputs(pattern, List.of(new SimpleIOComponent(new ItemStack(Items.brick), 1)));
        checkCount(player, pattern, 1);
        WildcardModelState.setFilters(pattern, List.of(new StringFilterComponent("NonexistentQaMaterial", true)));
        checkCount(player, pattern, 0);

        var wire = new PrefixFilterComponent(OrePrefixes.wireGt01, true);
        require(wire.test("Tin") && wire.test(Materials.Tin), "registered tin wires pass prefix filters");
        var exclude = StringFilterComponent.exactBlacklist("Iron");
        exclude.setPattern("Iron");
        require(!exclude.test("Iron") && exclude.test("WroughtIron"), "unchanged exclusion stays exact");
        exclude.setPattern("*Iron*");
        require(!exclude.test("Iron") && !exclude.test("WroughtIron"), "edited exclusion accepts wildcards");
        System.out.println("[wildcard-server-qa] PASS preview, tooltip, AE counts and filters");
    }

    private static void checkCount(FakePlayer player, ItemStack pattern, int expected) {
        var expanded = WildcardExpansion.expand(
            WildcardModelState.getInputs(pattern),
            WildcardModelState.getOutputs(pattern),
            WildcardModelState.getFilters(pattern),
            PatternRecipeMap.name(pattern));
        require(
            expanded.size() == expected && WildcardPatternGenerator.countActualPatternsAfterExclude(pattern) == expected
                && WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)
                    .size() == expected,
            "expected " + expected + " matching preview, tooltip and AE entries");
    }

    private static void checkImportMaterials() {
        ItemStack wire = Materials.Tin.getPart(OrePrefixes.wireGt01, 1);
        ItemStack cable = Materials.Tin.getPart(OrePrefixes.cableGt01, 1);
        ItemStack rubber = Materials.Rubber.getPlates(1);
        ItemStack molten = ItemFluidDrop.newStack(Materials.Rubber.getMolten(144));
        for (ItemStack insulation : List.of(rubber, molten)) {
            var template = WildcardRecipeTemplate.create(List.of(wire, insulation), List.of(cable));
            for (Materials metal : List.of(Materials.Tin, Materials.Lead)) {
                require(
                    ItemStack.areItemStacksEqual(
                        template.getInputs()
                            .get(0)
                            .apply(metal),
                        metal.getPart(OrePrefixes.wireGt01, 1))
                        && ItemStack.areItemStacksEqual(
                            template.getInputs()
                                .get(1)
                                .apply(metal),
                            insulation)
                        && ItemStack.areItemStacksEqual(
                            template.getOutputs()
                                .get(0)
                                .apply(metal),
                            metal.getPart(OrePrefixes.cableGt01, 1)),
                    "cable insulation remains fixed for " + metal.mName);
            }
        }
        for (Materials metal : List.of(Materials.SuperconductorUVBase, Materials.SuperconductorUHVBase)) {
            ItemStack rod = metal.getPart(OrePrefixes.stick, 2);
            var template = WildcardRecipeTemplate
                .create(List.of(metal.getIngots(1), ItemList.Shape_Extruder_Rod.get(0)), List.of(rod));
            require(
                template.getOutputs()
                    .get(0) instanceof PrefixIOComponent component && component.getPrefix() == OrePrefixes.stick,
                "material names beginning with Long do not turn rods into long rods");
        }
        for (ItemStack cell : OreDictionary.getOres("cellNeon", false)) {
            var template = WildcardRecipeTemplate.create(List.of(cell), List.of(new ItemStack(Items.apple)));
            require(
                GTUtility.areStacksEqual(
                    cell,
                    template.getInputs()
                        .get(0)
                        .apply("Neon")),
                "preserve distinct neon cells");
        }
        System.out.println("[wildcard-server-qa] PASS cable insulation, superconductor rods and cell identities");
    }

    private static void checkFixedIngredients(FakePlayer player) {
        var drop = new SimpleIOComponent(ItemFluidDrop.newStack(Materials.Water.getFluid(1000)), 1000);
        drop = SimpleIOComponent.readData(drop.writeData());
        require(drop.getDisplayStack().stackSize == 1000, "display count survives byte-sized item NBT");
        drop.setAmount(1_500_000_000L);
        ItemStack pattern = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(pattern);
        WildcardModelState.setFilters(pattern, List.of(new StringFilterComponent("Iron", true, true)));
        WildcardModelState.setInputs(pattern, List.of(drop, drop));
        WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.plate, 1), drop, drop));
        var fluids = WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)
            .get(0);
        require(
            fluids.getCondensedAEInputs()[0].getStackSize() == 3_000_000_000L
                && fluids.getCondensedAEOutputs()[1].getStackSize() == 3_000_000_000L
                && fluids.getAEInputs()[0].getStackSize() == drop.getAmount(),
            "AE combines identical fluid channels without truncation or changing individual amounts");

        ItemStack book = new ItemStack(Items.book);
        book.setStackDisplayName("Aa");
        WildcardModelState.setInputs(pattern, List.of(new SimpleIOComponent(book, 1)));
        var first = WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)
            .get(0);
        book.setStackDisplayName("BB");
        WildcardModelState.setInputs(pattern, List.of(new SimpleIOComponent(book, 1)));
        var second = WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)
            .get(0);
        require(!first.equals(second), "fixed item NBT with identical hash codes remains distinct");
        System.out.println("[wildcard-server-qa] PASS fixed ingredients, NBT identity and long fluid totals");
    }

    private static void checkSolidifierImport(FakePlayer player) {
        ItemStack mold = ItemList.Shape_Mold_Plate.get(0);
        Map<String, GTRecipe> recipes = new LinkedHashMap<>();
        for (GTRecipe recipe : RecipeMaps.fluidSolidifierRecipes.getAllRecipes()) {
            if (recipe.mInputs.length != 1 || recipe.mInputs[0] == null
                || recipe.mInputs[0].stackSize != 0
                || !GTUtility.areStacksEqual(mold, recipe.mInputs[0])
                || recipe.mFluidInputs.length != 1
                || recipe.mFluidInputs[0] == null
                || recipe.mFluidInputs[0].amount != 144
                || recipe.mOutputs.length != 1
                || recipe.mOutputs[0] == null
                || recipe.mOutputs[0].stackSize != 1) continue;
            var material = WildcardMaterials.parseItem(recipe.mOutputs[0]);
            if (material.prefix == OrePrefixes.plate
                && WildcardMaterials.Property.GTPlusPlus.test(material.materialName)
                && WildcardMaterials.findOreMaterial(material.materialName) instanceof Material nativeMaterial
                && (nativeMaterial.getState() == MaterialState.SOLID || nativeMaterial.getState() == MaterialState.ORE)
                && !WildcardMaterials.isRealMaterial(WildcardMaterials.findByName(material.materialName)))
                recipes.put(material.materialName, recipe);
        }
        require(recipes.size() > 1, "multiple real GT++ plate solidifier recipes available");
        var source = recipes.entrySet()
            .iterator()
            .next();
        ItemStack fluid = ItemFluidDrop.newStack(source.getValue().mFluidInputs[0].copy());
        var template = WildcardRecipeTemplate.create(List.of(mold, fluid), List.of(source.getValue().mOutputs[0]));
        require(
            template.getInputs()
                .get(0) instanceof SimpleIOComponent,
            "plate mold stays fixed");
        require(
            template.getInputs()
                .get(1) instanceof FluidIOComponent component && component.getState() == FluidState.MOLTEN
                && component.getAmount() == 144,
            "imported GT++ molten fluid becomes a material variable");
        require(
            template.getOutputs()
                .get(0) instanceof PrefixIOComponent,
            "plate output becomes a material variable");
        var filters = List.of(new PropertyFilterComponent(WildcardMaterials.Property.GTPlusPlus, null, true));
        ItemStack pattern = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(pattern);
        WildcardModelState.setInputs(pattern, template.getInputs());
        WildcardModelState.setOutputs(pattern, template.getOutputs());
        WildcardModelState.setFilters(pattern, new ArrayList<>(filters));
        PatternRecipeMap.write(pattern, RecipeMaps.fluidSolidifierRecipes.unlocalizedName);
        var expanded = WildcardExpansion.expand(
            WildcardModelState.getInputs(pattern),
            WildcardModelState.getOutputs(pattern),
            WildcardModelState.getFilters(pattern));
        int checked = 0;
        for (var entry : expanded) {
            require(WildcardMaterials.Property.GTPlusPlus.test(entry.materialName), "GT++ whitelist retained");
            GTRecipe recipe = recipes.get(entry.materialName);
            if (recipe == null) continue;
            require(GTUtility.areStacksEqual(mold, entry.inputs.get(0)), "same plate mold: " + entry.materialName);
            var actualFluid = ItemFluidDrop.getFluidStack(entry.inputs.get(1));
            require(
                actualFluid != null && actualFluid.isFluidEqual(recipe.mFluidInputs[0])
                    && actualFluid.amount == recipe.mFluidInputs[0].amount,
                "matching molten fluid: " + entry.materialName);
            require(
                GTUtility.areStacksEqual(recipe.mOutputs[0], entry.outputs.get(0)),
                "matching plate output: " + entry.materialName);
            checked++;
        }
        require(
            checked == recipes.size(),
            "all real GT++ plate recipes expand, including other materials; source=" + source.getKey()
                + "; missing="
                + recipes.keySet()
                    .stream()
                    .filter(
                        name -> expanded.stream()
                            .noneMatch(entry -> name.equals(entry.materialName)))
                    .toList());
        int virtualMolds = 0;
        for (var details : WildcardPatternGenerator.generateAllDetails(pattern, player.worldObj)) {
            String name = WildcardMaterials.parseItem(details.getOutputs()[0].getItemStack()).materialName;
            if (!recipes.containsKey(name)) continue;
            ItemStack[] molds = CircuitPatternCodec.molds(details);
            require(
                molds.length == 1 && molds[0].stackSize == 0 && GTUtility.areStacksEqual(mold, molds[0]),
                "non-consumable mold resolved for " + name);
            require(
                RecipeMaps.fluidSolidifierRecipes.unlocalizedName.equals(PatternRecipeMap.name(details.getPattern())),
                "generated pattern retains solidifier recipe map");
            var runtime = CircuitPatternCodec.runtime(details.getPattern(), player.worldObj, details, molds);
            require(runtime != null && runtime.getAEInputs().length == 1, "runtime requests only fluid: " + name);
            virtualMolds++;
        }
        require(virtualMolds == recipes.size(), "molds resolve for every real GT++ plate recipe");
        ItemStack tagged = fluid.copy();
        tagged.getTagCompound()
            .setTag("FluidTag", new NBTTagCompound());
        var taggedTemplate = WildcardRecipeTemplate
            .create(List.of(mold, tagged), List.of(source.getValue().mOutputs[0]));
        require(
            taggedTemplate.getInputs()
                .get(1) instanceof SimpleIOComponent,
            "tagged fluid stays exact");
        var ironTemplate = WildcardRecipeTemplate.create(
            List.of(mold, ItemFluidDrop.newStack(Materials.Iron.getMolten(144))),
            List.of(Materials.Iron.getPlates(1)));
        require(
            ironTemplate.getInputs()
                .get(1) instanceof FluidIOComponent,
            "GT molten import still expands");
        System.out.println(
            "[wildcard-server-qa] PASS GT++ solidifier import, expansion and virtual molds: " + checked
                + " materials, source="
                + source.getKey());
    }

    private static void checkPanel(FakePlayer player, String example) throws Exception {
        PropertyFilterComponent property = PropertyFilterComponent.empty();
        SubTagFilterComponent tag = SubTagFilterComponent.empty();
        property.setExampleName(example);
        tag.setExampleName(example);
        ItemStack stack = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(stack);
        WildcardModelState.setFilters(stack, List.of(property, tag));
        player.inventory.setInventorySlotContents(0, stack);
        NBTTagCompound before = (NBTTagCompound) stack.getTagCompound()
            .copy();
        for (int attempt = 0; attempt < 2; attempt++) {
            PlayerInventoryGuiData data = new PlayerInventoryGuiData(player, InventoryTypes.PLAYER, 0);
            ModularSyncManager manager = new ModularSyncManager(false);
            PanelSyncManager sync = new PanelSyncManager(manager, true);
            UISettings settings = new UISettings(RecipeViewerSettings.DUMMY);
            PlayerInventoryGuiFactory factory = PlayerInventoryGuiFactory.INSTANCE;
            settings.defaultCanInteractWith(factory, data);
            ModularPanel panel = factory.createPanel(data, sync, settings);
            List<ScrollingDropdown> selectors = new ArrayList<>();
            collect(panel, selectors);
            require(selectors.size() == 2, "both filter selectors built: " + example);
            if (example != null && WildcardMaterials.propertiesOf(example)
                .isEmpty()) {
                require(
                    selectors.get(0)
                        .getCandidates()
                        .contains(StatCollector.translateToLocal("gtnr.gui.wildcardpattern.no_property")),
                    "no-property fallback");
            }
            if (example != null && WildcardMaterials.subTagsOf(example)
                .isEmpty()) {
                require(
                    selectors.get(1)
                        .getCandidates()
                        .equals(List.of(StatCollector.translateToLocal("gtnr.gui.wildcardpattern.no_flag"))),
                    "no-tag fallback");
            }
            require(
                selectors.get(0)
                    .getCandidates()
                    .contains(WildcardMaterials.Property.GTPlusPlus.displayName()),
                "GT++ option retained");
            WidgetTree.collectSyncValues(sync, panel);
            ModularContainer container = factory.createContainer();
            container.construct(player, manager, settings, panel.getName(), data);
            require(before.equals(stack.getTagCompound()), "opening preserves stored filters: " + example);
            if (example == null && attempt == 1) checkSaveAfterRightClick(player, sync, stack);
            container.onContainerClosed(player);
        }
        System.out.println("[wildcard-server-qa] PASS build, sync, container and reopen: " + example);
    }

    private static void checkSaveAfterRightClick(FakePlayer player, PanelSyncManager sync, ItemStack opened)
        throws Exception {
        var handler = sync.findSyncHandlerNullable("wildcardConfig", 0);
        ItemStack draft = opened.copy();
        WildcardModelState.setFilters(draft, List.of(new StringFilterComponent("Iron", true, true)));
        for (int amount : new int[] { 1, 64 }) {
            // Vanilla replaces the stack after the GUI has captured it. The next save must follow the live stack.
            ItemStack current = player.inventory.getStackInSlot(0)
                .copy();
            player.inventory.setInventorySlotContents(0, current);
            WildcardModelState.setInputs(draft, List.of(new PrefixIOComponent(OrePrefixes.ingot, amount)));
            WildcardModelState.setOutputs(draft, List.of(new PrefixIOComponent(OrePrefixes.stick, amount * 2)));
            NBTTagCompound config = WildcardModelState.exportConfig(draft);
            config.setString(PatternRecipeMap.KEY, RecipeMaps.extruderRecipes.unlocalizedName);
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            try {
                buffer.writeNBTTagCompoundToBuffer(config);
                handler.readOnServer(0, buffer);
                require(
                    WildcardModelState.getExpandedCount(current) == 1
                        && ((PrefixIOComponent) WildcardModelState.getOutputs(current)
                            .get(0)).getAmount() == amount * 2
                        && RecipeMaps.extruderRecipes.unlocalizedName.equals(PatternRecipeMap.name(current)),
                    "save reaches the current slot for batch " + amount);
                ItemStack replacement = opened.copy();
                replacement.setStackDisplayName("Other pattern");
                player.inventory.setInventorySlotContents(0, replacement);
                ItemStack unchanged = replacement.copy();
                buffer.readerIndex(0);
                handler.readOnServer(0, buffer);
                require(
                    ItemStack.areItemStacksEqual(replacement, unchanged),
                    "stale save cannot overwrite a different pattern");
                player.inventory.setInventorySlotContents(0, current);
            } finally {
                buffer.release();
            }
        }
        System.out.println("[wildcard-server-qa] PASS copied stack, repeated saves and replacement protection");
    }

    private static void collect(IWidget widget, List<ScrollingDropdown> selectors) {
        if (widget instanceof ScrollingDropdown dropdown) selectors.add(dropdown);
        for (IWidget child : widget.getChildren()) collect(child, selectors);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
