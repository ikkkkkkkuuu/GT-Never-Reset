package com.xyp.gtneverreset.qa;

import static com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps.colliderAccelerationRecipes;
import static com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps.colliderBeamRecipes;
import static com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps.colliderCondensateRecipes;
import static com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps.colliderTargetRecipes;
import static gregtech.api.util.GTRecipeConstants.CONDENSATE_INPUT;
import static gregtech.api.util.GTRecipeConstants.NANITE_TIERS;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.ThreeRingCollider;
import com.xyp.gtneverreset.common.machine.multiblock.ThreeRingCollider.RingPiece;
import com.xyp.gtneverreset.common.me.PatternRecipeRouting;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLimits;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.CondensateType;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gtPlusPlus.core.material.MaterialsElements;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.item.MaskList;
import gtnhlanth.common.register.LanthItemList;
import gtnhlanth.common.register.WerkstoffMaterialPool;
import tectech.recipe.TecTechRecipeMaps;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/three-ring-collider-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/ThreeRingColliderServerChecks.java --no-configuration-cache
@Mod(
    modid = "three_ring_collider_qa",
    name = "Three-ring collider QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ThreeRingColliderServerChecks {

    private static final int Y = 128;
    private static final Map<Character, Casings> MAIN_RING_CASINGS = Map.of(
        'P',
        Casings.ElectromagneticallyIsolatedCasing,
        'Q',
        Casings.PeaceEnforcementCasing,
        'S',
        Casings.CoherencePreservingPlasmaConduit,
        'U',
        Casings.ConflictInducementCasing,
        'W',
        Casings.FineStructureConstantManipulator);
    private final EnumMap<Casings, ChunkCoordinates> casingSamples = new EnumMap<>(Casings.class);
    private final Set<ChunkCoordIntPair> chunks = new LinkedHashSet<>();
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private final EnumMap<RingPiece, ChunkCoordinates> samples = new EnumMap<>(RingPiece.class);
    private final StringBuilder report = new StringBuilder();
    private final MTEHatchNanite[] tools = new MTEHatchNanite[3];
    private ThreeRingCollider machine;
    private BaseMetaTileEntity controller, input, output, energy;
    private MTEHatchInput tank;
    private Block brokenBlock;
    private int brokenMeta;
    private ChunkCoordinates brokenAt;
    private Stage stage = Stage.BUILD;
    private int waitTicks;
    private ItemStack product;
    private int parkedProgress;
    private long parkedEnergy;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        ItemStack item = GTNRItemList.ThreeRingCollider.get(1);
        require(item.getItemDamage() == GTNRMachineID.ThreeRingCollider.id, "wrong controller ID");
        require(outputRecipe(RecipeMaps.assemblerRecipes, item).mEUt == TierEU.RECIPE_ZPM, "controller not at ZPM");
        verifyRecipes(
            colliderAccelerationRecipes,
            RecipeMaps.cyclotronRecipes,
            LanthanidesRecipeMaps.sourceChamberRecipes);
        verifyRecipes(colliderTargetRecipes, LanthanidesRecipeMaps.targetChamberRecipes);
        verifyRecipes(colliderBeamRecipes, RecipeMaps.beamcrafterRecipes);
        verifyRecipes(colliderCondensateRecipes, TecTechRecipeMaps.condensateAssemblingRecipes);
        for (RingPiece piece : RingPiece.values()) indexStructure(piece);
        require(ports.size() == 34, "entry ports " + ports.size());
        report.append("occupied chunks ")
            .append(chunks.size())
            .append('\n');
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    private void verifyRecipes(RecipeMap<?> target, RecipeMap<?>... sources) {
        var remaining = new ArrayList<>(target.getAllRecipes());
        report.append(target.unlocalizedName)
            .append(' ')
            .append(remaining.size())
            .append('\n');
        for (RecipeMap<?> source : sources) {
            int count = 0;
            for (GTRecipe original : source.getAllRecipes()) {
                if (!original.mEnabled || original.mFakeRecipe) continue;
                if (original.mOutputs.length == 0 && original.mFluidOutputs.length == 0) continue;
                String id = source.unlocalizedName + " " + Arrays.toString(original.mOutputs);
                if (verifyRecipe(target, original, id, remaining)) count++;
            }
            require(count > 0, "missing source " + source.unlocalizedName);
        }
        require(remaining.isEmpty(), "unexpected recipes in " + target.unlocalizedName + " " + remaining.size());
    }

    private static boolean unavailable(ItemStack stack) {
        return stack == null || stack.getItem() == null || stack.getItem() == Item.getItemFromBlock(Blocks.fire);
    }

    private boolean verifyRecipe(RecipeMap<?> target, GTRecipe original, String id, List<GTRecipe> remaining) {
        ItemStack[] expected = original.mInputs.clone();
        if (original instanceof GTRecipe.GTRecipe_WithAlt alt && alt.mOreDictAlt != null) {
            for (int i = 0; i < Math.min(expected.length, alt.mOreDictAlt.length); i++) {
                if (!unavailable(expected[i]) || alt.mOreDictAlt[i] == null) continue;
                expected[i] = Arrays.stream(alt.mOreDictAlt[i])
                    .filter(item -> !unavailable(item))
                    .findFirst()
                    .orElse(null);
            }
        }
        if (Arrays.stream(expected)
            .anyMatch(ThreeRingColliderServerChecks::unavailable)
            || Arrays.stream(original.mOutputs)
                .anyMatch(ThreeRingColliderServerChecks::unavailable)) {
            report.append("unavailable source item ")
                .append(id)
                .append('\n');
            return false;
        }
        FluidStack[] fluids = original.mFluidInputs;
        if (target == colliderCondensateRecipes) {
            var condensates = original.getMetadata(CONDENSATE_INPUT);
            require(condensates != null && condensates.length > 0, "missing source condensate " + id);
            fluids = new FluidStack[condensates.length];
            for (int i = 0; i < fluids.length; i++) {
                var type = CondensateType.getCondensateType(condensates[i].getFluid());
                fluids[i] = new FluidStack(type.getSourceFluid(), condensates[i].amount);
            }
        }
        ItemStack[] items = Arrays.stream(expected)
            .map(stack -> {
                ItemStack copy = stack.copy();
                copy.stackSize = Math.max(1, copy.stackSize);
                return copy;
            })
            .toArray(ItemStack[]::new);
        var matches = target.findRecipeQuery()
            .items(items)
            .fluids(fluids)
            .findAll()
            .toList();
        int fluidCount = fluids.length;
        GTRecipe actual = matches.stream()
            .filter(
                candidate -> candidate.mInputs.length == expected.length && candidate.mFluidInputs.length == fluidCount
                    && candidate.mEUt == original.mEUt
                    && remaining.contains(candidate))
            .findFirst()
            .orElseThrow(() -> new AssertionError("unreachable " + id + " " + matches));
        remaining.remove(actual);
        if (matches.size() > 1) report.append("overlap ")
            .append(id)
            .append(" first ")
            .append(Arrays.toString(matches.get(0).mOutputs))
            .append('\n');
        require(
            actual.mEnabled && !actual.mFakeRecipe && actual.mEUt == original.mEUt && actual.mDuration > 0,
            id + " eut " + actual.mEUt + " expected " + original.mEUt + " duration " + actual.mDuration);
        require(
            actual.mInputs.length == expected.length && actual.mFluidInputs.length == fluids.length
                && actual.mOutputs.length == original.mOutputs.length
                && actual.mFluidOutputs.length == original.mFluidOutputs.length,
            "I/O counts " + id);
        for (int i = 0; i < expected.length; i++) require(
            ItemStack.areItemStacksEqual(expected[i], actual.mInputs[i])
                && actual.getInputChance(i) == original.getInputChance(i),
            "item input " + id + " #" + i + " expected " + expected[i] + " found " + actual.mInputs[i]);
        for (int i = 0; i < fluids.length; i++) require(
            fluids[i].isFluidStackIdentical(actual.mFluidInputs[i])
                && actual.getFluidInputChance(i) == original.getFluidInputChance(i),
            "fluid input " + id);
        for (int i = 0; i < original.mOutputs.length; i++) require(
            ItemStack.areItemStacksEqual(original.mOutputs[i], actual.mOutputs[i])
                && actual.getOutputChance(i) == original.getOutputChance(i),
            "item output " + id);
        for (int i = 0; i < original.mFluidOutputs.length; i++) require(
            original.mFluidOutputs[i].isFluidStackIdentical(actual.mFluidOutputs[i])
                && actual.getFluidOutputChance(i) == original.getFluidOutputChance(i),
            "fluid output " + id);
        require(
            actual.getMetadata(CONDENSATE_INPUT) == null && actual.getMetadata(RecipeMaps.BEAMCRAFTER_METADATA) == null
                && actual.getMetadata(LanthanidesRecipeMaps.SOURCE_CHAMBER_METADATA) == null
                && actual.getMetadata(LanthanidesRecipeMaps.TARGET_CHAMBER_METADATA) == null,
            "external dependency " + id);
        if (target == colliderCondensateRecipes) {
            var tiers = actual.getMetadata(NANITE_TIERS);
            require(
                tiers != null && tiers.length == actual.mInputs.length
                    && Arrays.equals(tiers, original.getMetadata(NANITE_TIERS)),
                "nanite stages " + id);
        }
        return true;
    }

    private static GTRecipe outputRecipe(RecipeMap<?> map, ItemStack product) {
        return map.getAllRecipes()
            .stream()
            .filter(recipe -> recipe.mOutputs.length > 0 && ItemStack.areItemStacksEqual(product, recipe.mOutputs[0]))
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing recipe for " + product));
    }

    private void verifyCasingRoutes() {
        // Only recipes available before ring 3 are allowed to bootstrap the new casing set.
        var ready = new ArrayList<ItemStack>();
        for (var part : List.of(ItemList.PeaceEnforcementCasing, ItemList.ConflictInducementCasing)) {
            var recipe = outputRecipe(RecipeMaps.formingPressRecipes, part.get(1));
            verifyCasingInputs(ready, recipe.mInputs, recipe.mFluidInputs);
            ready.add(recipe.mOutputs[0]);
        }
        for (var unit : List.of(ItemList.StableBaryonContainmentUnit, ItemList.StableMesonContainmentUnit)) {
            var beam = outputRecipe(colliderBeamRecipes, unit.get(1));
            require(
                machine.checkRingRequirements(colliderBeamRecipes, beam)
                    .wasSuccessful(),
                "ring 2 cannot supply " + unit);
            verifyCasingInputs(ready, beam.mInputs, beam.mFluidInputs);
        }
        verifyAssembly(ready, ItemList.BlockQuarkContainmentCasing, ItemList.StableBaryonContainmentUnit);
        verifyAssembly(ready, ItemList.BlockQuarkPipe, ItemList.StableMesonContainmentUnit);
        verifyAssembly(ready, ItemList.ElectromagneticallyIsolatedCasing, ItemList.BlockQuarkContainmentCasing);
        verifyAssembly(ready, ItemList.CoherencePreservingPlasmaConduit, ItemList.PeaceEnforcementCasing);
        verifyAssembly(ready, ItemList.FineStructureConstantManipulator, ItemList.ConflictInducementCasing);
        report.append(
            "ring 2 supplies research samples, five BEC parts available through forming press and assembly line\n");
    }

    private static void verifyAssembly(List<ItemStack> ready, ItemList product, ItemList sample) {
        var output = product.get(1);
        var research = TecTechRecipeMaps.researchableALRecipeList.stream()
            .filter(
                r -> output.isItemEqual(r.mOutput) && sample.get(1)
                    .isItemEqual(r.mResearchItem))
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing research for " + product));
        var line = GTRecipe.RecipeAssemblyLine.sAssemblylineRecipes.stream()
            .filter(r -> output.isItemEqual(r.mOutput) && r.getPersistentHash() == research.getPersistentHash())
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing assembly line for " + product));
        verifyCasingInputs(ready, line.mInputs, line.mFluidInputs);
        ready.add(output);
    }

    private static void verifyCasingInputs(List<ItemStack> ready, ItemStack[] items, FluidStack[] fluids) {
        for (var input : items) {
            require(!unavailable(input), "missing casing ingredient " + input);
            if (ready.stream()
                .anyMatch(input::isItemEqual)) continue;
            require(
                input.getItem() != Item.getItemFromBlock(GregTechAPI.sBlockCasingsBEC)
                    && colliderCondensateRecipes.getAllRecipes()
                        .stream()
                        .noneMatch(
                            r -> Arrays.stream(r.mOutputs)
                                .anyMatch(input::isItemEqual)),
                "unresolved BEC prerequisite " + input);
        }
        for (var fluid : fluids) require(
            fluid != null && fluid.getFluid() != null && CondensateType.getCondensateType(fluid.getFluid()) == null,
            "casing needs condensate or missing fluid");
    }

    private void indexStructure(RingPiece piece) {
        var shape = MultiblockStructureLoader.load(
            "three_ring_collider_" + piece.name()
                .toLowerCase(Locale.ROOT));
        for (int z = 0; z < shape.length; z++) {
            for (int y = 0; y < shape[z].length; y++) {
                String row = shape[z][y];
                for (int x = 0; x < row.length(); x++) {
                    char block = row.charAt(x);
                    if (block == ' ') continue;
                    int a = piece.horizontal - x, b = Y + piece.vertical - y, c = z - piece.depth;
                    if (piece == RingPiece.LARGE && MAIN_RING_CASINGS.containsKey(block)) {
                        casingSamples
                            .computeIfAbsent(MAIN_RING_CASINGS.get(block), key -> new ChunkCoordinates(a, b, c));
                    }
                    chunks.add(new ChunkCoordIntPair(a >> 4, c >> 4));
                    if (block == 'H') ports.add(new ChunkCoordinates(a, b, c));
                    if (piece == RingPiece.ENTRY) continue;
                    var sample = samples.get(piece);
                    if (sample == null || a * a + c * c > sample.posX * sample.posX + sample.posZ * sample.posZ)
                        samples.put(piece, new ChunkCoordinates(a, b, c));
                }
            }
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        World world = server.worldServerForDimension(0);
        if (!chunks.isEmpty()) {
            // Generate only occupied chunks and spread terrain generation across server ticks.
            var iterator = chunks.iterator();
            for (int i = 0; i < 8 && iterator.hasNext(); i++) {
                var chunk = iterator.next();
                world.getChunkFromChunkCoords(chunk.chunkXPos, chunk.chunkZPos);
                iterator.remove();
            }
            return;
        }
        if (++waitTicks >= 400)
            throw new AssertionError("timeout at stage " + stage + ", rings " + machine.getRingCount());
        switch (stage) {
            case BUILD -> {
                controller = place(world, new ChunkCoordinates(0, Y, 0), GTNRItemList.ThreeRingCollider.get(1));
                machine = (ThreeRingCollider) controller.getMetaTileEntity();
                verifyDefaultSwitches();
                machine.construct(new ItemStack(Items.stick), false);
                input = place(world, ports.get(0), ItemList.Hatch_Input_Bus_IV.get(1));
                output = place(world, ports.get(1), ItemList.Hatch_Output_Bus_IV.get(1));
                energy = place(world, ports.get(2), ItemList.Hatch_Energy_UMV.get(1));
                tank = (MTEHatchInput) place(world, ports.get(3), ItemList.Hatch_Input_UV.get(1)).getMetaTileEntity();
                for (int i = 0; i < tools.length; i++)
                    tools[i] = (MTEHatchNanite) place(world, ports.get(4 + i), ItemList.Hatch_Nanite.get(1))
                        .getMetaTileEntity();
                machine.fixAllIssues();
                machine.mStartUpCheck = -1;
                machine.checkStructure(true, controller);
            }
            case ACCELERATION -> {
                if (!formed(1)) return;
                var beam = outputRecipe(colliderBeamRecipes, ItemList.Quark_Creation_Catalyst_Top.get(1));
                checkRouting(colliderBeamRecipes, beam, false);
                loadTopQuark();
                checkBlocked("beam recipe accepted on a single ring");
                input.setInventorySlotContents(0, Materials.Uranium.getDust(1));
                tank.setFillableStack(null);
                startBatch(WerkstoffMaterialPool.Thorium234.get(OrePrefixes.dust, 1));
            }
            case TARGET -> {
                if (!received()) return;
                input.setInventorySlotContents(0, new ItemStack(LanthItemList.maskMap.get(MaskList.ILC)));
                input.setInventorySlotContents(1, ItemList.Circuit_Silicon_Wafer.get(64));
                input.setInventorySlotContents(2, ItemList.Circuit_Silicon_Wafer.get(36));
                ItemStack wafers = ItemList.Circuit_Wafer_ILC.get(1);
                wafers.stackSize = 800;
                startBatch(wafers);
            }
            case ADD_MEDIUM, ADD_LARGE -> {
                if (!received()) return;
                machine.construct(new ItemStack(Items.stick, stage == Stage.ADD_MEDIUM ? 2 : 3), false);
                if (stage == Stage.ADD_LARGE) {
                    // The top-quark catalyst needs UMV. Run the waveguide at its native UIV voltage.
                    energy.setStoredEU(0);
                    energy = place(world, ports.get(2), ItemList.Hatch_Energy_UIV.get(1));
                }
                machine.checkStructure(true, controller);
            }
            case BEAM -> {
                if (!formed(2)) return;
                verifyCasingRoutes();
                loadTopQuark();
                startBatch(ItemList.Quark_Creation_Catalyst_Top.get(1));
            }
            case CONDENSATE -> {
                if (!formed(3)) return;
                require(casingSamples.size() == MAIN_RING_CASINGS.size(), "missing main ring casing type");
                casingSamples.forEach(
                    (part, pos) -> require(
                        world.getBlock(pos.posX, pos.posY, pos.posZ) == part.getBlock()
                            && world.getBlockMetadata(pos.posX, pos.posY, pos.posZ) == part.getBlockMeta(),
                        "wrong block for " + part));
                GTRecipe bec = outputRecipe(colliderCondensateRecipes, ItemList.MetaMaterial_Waveguide1.get(1));
                for (int i = 0; i < bec.mInputs.length; i++) input.setInventorySlotContents(i, bec.mInputs[i].copy());
                require(bec.mFluidInputs.length == 1, "waveguide fluid count");
                tank.setFillableStack(bec.mFluidInputs[0].copy());
                var tiers = Arrays.stream(bec.getMetadata(NANITE_TIERS))
                    .distinct()
                    .toList();
                require(tiers.size() == tools.length, "waveguide nanite tiers " + tiers);
                for (int i = 0; i < tools.length; i++) {
                    if (i == tools.length - 1) {
                        checkRouting(colliderCondensateRecipes, bec, false);
                        checkBlocked("BEC accepted without all nanite tiers");
                    }
                    tools[i].setItemStack(
                        tiers.get(i)
                            .getStack());
                    tools[i].setItemCount(1);
                }
                checkRouting(colliderCondensateRecipes, bec, true);
                startBatch(bec.mOutputs[0]);
                for (var tool : tools) require(tool.getItemCount() == 1, "consumed a tool nanite");
            }
            case BREAK_LARGE -> {
                var job = assemblyTask();
                if (job.getProgress() == 0) return;
                require(
                    job.getDuration() > 3 && job.getEUt() == TierEU.RECIPE_UIV,
                    "waveguide duration " + job.getDuration() + " EU/t " + job.getEUt());
                require(
                    energy.getEUCapacity() - energy.getStoredEU() == job.getEUt(),
                    "wrong EU spent on the first assembly tick");
                report.append("waveguide ")
                    .append(job.getDuration())
                    .append(" ticks at ")
                    .append(job.getEUt())
                    .append(" EU/t\n");
                breakRing(world, RingPiece.LARGE);
            }
            case PARK -> {
                if (!formed(2)) {
                    energy.setStoredEU(energy.getEUCapacity());
                    return;
                }
                var job = assemblyTask();
                parkedProgress = job.getProgress();
                parkedEnergy = energy.getStoredEU();
                require(
                    parkedProgress > 0 && !job.isFinished() && job.getThread() >= machine.getTotalRecipeThreads(),
                    "unfinished outer ring job was not parked");
            }
            case RUN_INNER -> {
                require(
                    energy.getStoredEU() == parkedEnergy && assemblyTask().getProgress() == parkedProgress,
                    "parked job consumed power or progressed");
                if (waitTicks < 5) return;
                input.setInventorySlotContents(0, Materials.Uranium.getDust(1));
                startBatch(WerkstoffMaterialPool.Thorium234.get(OrePrefixes.dust, 1));
            }
            case RESTORE_LARGE, RESTORE_MEDIUM, RESTORE_SMALL -> {
                if (stage == Stage.RESTORE_LARGE) {
                    if (!received()) return;
                    require(assemblyTask().getProgress() == parkedProgress, "inner recipe advanced outer ring job");
                    product = ItemList.MetaMaterial_Waveguide1.get(1);
                    energy.setStoredEU(energy.getEUCapacity());
                }
                int remaining = stage == Stage.RESTORE_LARGE ? 2 : stage == Stage.RESTORE_MEDIUM ? 1 : 0;
                if (!formed(remaining)) return;
                if (stage == Stage.RESTORE_MEDIUM) loadParkedJobs();
                require(
                    world.setBlock(brokenAt.posX, brokenAt.posY, brokenAt.posZ, brokenBlock, brokenMeta, 3),
                    "restore " + brokenAt);
                if (stage == Stage.RESTORE_LARGE) {
                    // The repaired segment can leave the player view before the next scheduled scan.
                    ((WorldServer) world).theChunkProviderServer
                        .unloadChunksIfNotNearSpawn(brokenAt.posX >> 4, brokenAt.posZ >> 4);
                }
                machine.checkStructure(true, controller);
            }
            case RESUME_FULL -> {
                if (!formed(3)) return;
                require(
                    machine.getRecipeThreadTasks()
                        .size() == 65,
                    "lost parked jobs on ring restore");
                input.setInventorySlotContents(0, Materials.Uranium.getDust(1));
                energy.setStoredEU(energy.getEUCapacity());
                controller.enableWorking();
            }
            case BREAK_MEDIUM, BREAK_SMALL -> {
                if (stage == Stage.BREAK_MEDIUM && !received()) {
                    if (waitTicks == 5) {
                        boolean loaded = world.blockExists(brokenAt.posX, brokenAt.posY, brokenAt.posZ);
                        require(!loaded, "the restored section must unload before recovery");
                        report.append("repaired outer chunk unloaded: ")
                            .append(!loaded)
                            .append('\n');
                    }
                    // A normal energy hatch buffers only eight voltage packets. Keep supplying the resumed craft.
                    energy.setStoredEU(energy.getEUCapacity());
                    return;
                }
                if (!formed(3)) return;
                if (stage == Stage.BREAK_SMALL) verifyParkedJobs();
                breakRing(world, stage == Stage.BREAK_MEDIUM ? RingPiece.MEDIUM : RingPiece.SMALL);
            }
            case FINISH -> {
                if (!formed(3)) return;
                verifyNeptuniumLock();
                FMLCommonHandler.instance()
                    .bus()
                    .unregister(this);
                Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "PASS\n" + report);
                server.initiateShutdown();
                return;
            }
        }
        stage = Stage.values()[stage.ordinal() + 1];
        waitTicks = 0;
    }

    private void verifyDefaultSwitches() {
        require(machine.isInputSeparationEnabled() && machine.isBatchModeEnabled(), "new collider defaults");
        require(
            !machine.supportsMachineModeSwitch() && machine.nextMachineMode() == machine.getMachineMode(),
            "automatic collider offers a manual mode");
        for (boolean separate : new boolean[] { false, true }) {
            for (boolean batch : new boolean[] { false, true }) {
                machine.setInputSeparation(separate);
                machine.setBatchMode(batch);
                var saved = new NBTTagCompound();
                machine.saveNBTData(saved);
                machine.setInputSeparation(!separate);
                machine.setBatchMode(!batch);
                machine.loadNBTData(saved);
                require(
                    machine.isInputSeparationEnabled() == separate && machine.isBatchModeEnabled() == batch,
                    "saved input separation or batch mode changed");
            }
        }
        report.append("input separation and batch mode default on, all four saved combinations preserved\n");
    }

    private void loadParkedJobs() {
        // Recreate a save with all 64 outer jobs parked and an inner job due to finish on the next tick.
        controller.disableWorking();
        var save = new NBTTagCompound();
        machine.saveNBTData(save);
        var tasks = new NBTTagList();
        var empty = new RecipeThreadOutputs(null, null);
        for (int i = 0; i <= 64; i++) {
            var job = new RecipeThreadTask(i == 0 ? 0 : 63 + i, 1, i == 0 ? 1 : 60, 1, empty).save();
            job.setInteger("station", i == 0 ? 1 : 3);
            tasks.appendTag(job);
        }
        save.setTag("gtnrRecipeThreads", tasks);
        machine.loadNBTData(save);
    }

    private void verifyParkedJobs() {
        var jobs = machine.getRecipeThreadTasks();
        require(
            jobs.size() == 64 && jobs.stream()
                .allMatch(job -> job.getStation() == 3 && job.getThread() < 64),
            "an overflow job lost its slot to new work");
        require(input.getStackInSlot(0) != null, "fresh uranium ran before a paid job");
        input.setInventorySlotContents(0, null);
        for (var job : jobs) job.advance(job.getDuration());
        report.append("65 jobs on restore, all 64 outer jobs active after inner completion\n");
    }

    private void checkRouting(RecipeMap<?> map, GTRecipe recipe, boolean ready) {
        var lock = machine.getSingleRecipeCheck();
        try (var selection = PatternRecipeRouting.select(machine, map)) {
            require(selection != null && !selection.changedMode(), "failed automatic selection " + map.unlocalizedName);
            require(
                (MachineLimits.whyNot(List.of(machine), map, recipe) == null) == ready,
                "limits " + map.unlocalizedName);
        }
        require(
            machine.getRecipeMap() == null && machine.getSingleRecipeCheck() == lock,
            "routing changed machine state");
    }

    private void verifyNeptuniumLock() {
        // Both source chamber and cyclotron accept uranium. Reload through GT's own single-recipe check.
        var uranium = MaterialsElements.getInstance().URANIUM238.getDust(1);
        controller.enableWorking();
        energy.setStoredEU(energy.getEUCapacity());
        machine.setRecipeLocking(true);
        input.setInventorySlotContents(0, uranium.copy());
        tank.setFillableStack(Materials.Deuterium.getGas(400));
        require(
            machine.checkProcessing()
                .wasSuccessful(),
            "neptunium-238 recipe not accepted");
        require(
            input.getStackInSlot(0) == null && (tank.getFillableStack() == null || tank.getFillableStack().amount == 0),
            "source chamber shadowed neptunium-238");
        var lock = machine.getSingleRecipeCheck();
        require(lock != null && lock.getRecipeMap() == colliderAccelerationRecipes, "wrong lock map");
        int mode = machine.getMachineMode();
        machine.setMachineMode(1);
        require(
            machine.getMachineMode() == mode && machine.getSingleRecipeCheck() == lock,
            "unexpected mode change cleared the recipe lock");
        report.append("manual mode update ignored with recipe lock intact\n");
        var save = new NBTTagCompound();
        machine.saveNBTData(save);
        machine.setRecipeLocking(false);
        machine.loadNBTData(save);
        var restored = machine.getSingleRecipeCheck();
        require(
            machine.isRecipeLockingEnabled() && controller.isAllowedToWork()
                && restored != null
                && restored.getRecipe() == lock.getRecipe(),
            "lost neptunium lock on load");
        checkRouting(colliderAccelerationRecipes, restored.getRecipe(), true);
        try (var other = PatternRecipeRouting.select(machine, colliderTargetRecipes)) {
            require(other == null && machine.getSingleRecipeCheck() == restored, "routing bypassed recipe lock");
        }
        report.append("routing checked ring, nanite and lock requirements without switching modes\n");
        for (var job : machine.getRecipeThreadTasks()) job.advance(job.getDuration());
        input.setInventorySlotContents(0, uranium.copy());
        tank.setFillableStack(null);
        require(
            !machine.checkProcessing()
                .wasSuccessful() && ItemStack.areItemStacksEqual(input.getStackInSlot(0), uranium),
            "locked machine accepted uranium without deuterium");
        tank.setFillableStack(Materials.Deuterium.getGas(400));
        require(
            machine.checkProcessing()
                .wasSuccessful() && input.getStackInSlot(0) == null
                && (tank.getFillableStack() == null || tank.getFillableStack().amount == 0),
            "locked neptunium recipe failed after resupplying deuterium");
        report.append("neptunium-238 lock survived NBT reload, required uranium and 400 L deuterium\n");
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack item) {
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) item.getItemDamage());
        tile.setOwnerName("ColliderQA");
        tile.setOwnerUuid(new UUID(1, 1));
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private boolean formed(int rings) {
        if (machine.getRingCount() != rings || machine.mMachine != (rings > 0)) return false;
        if (rings > 0) {
            require(machine.getTotalRecipeThreads() == 16 << (rings - 1), "threads for ring " + rings);
            require(machine.getMaxParallelRecipes() == 256 << (2 * (rings - 1)), "parallel for ring " + rings);
            require(
                machine.getSpeedMultiplier() == (rings == 1 ? 10 : rings == 2 ? 50 : 100),
                "speed for ring " + rings);
        }
        report.append("rings ")
            .append(rings)
            .append(" after ")
            .append(waitTicks)
            .append(" ticks\n");
        return true;
    }

    private void breakRing(World world, RingPiece piece) {
        brokenAt = samples.get(piece);
        int x = brokenAt.posX, y = brokenAt.posY, z = brokenAt.posZ;
        brokenBlock = world.getBlock(x, y, z);
        brokenMeta = world.getBlockMetadata(x, y, z);
        require(world.setBlockToAir(x, y, z), "break " + piece + " at " + brokenAt);
        // Unpopulated chunks in a headless world may omit the client update. Simulate it only for the outer ring.
        if (piece == RingPiece.LARGE) world.markBlockForUpdate(x, y, z);
    }

    private void loadTopQuark() {
        input.setInventorySlotContents(0, ItemList.Quark_Catalyst_Housing.get(1));
        tank.setFillableStack(Materials.Radon.getGas(1000));
    }

    private void checkBlocked(String message) {
        energy.setStoredEU(energy.getEUCapacity());
        var before = input.getStackInSlot(0)
            .copy();
        var fluid = tank.getFillableStack()
            .copy();
        require(
            !machine.checkProcessing()
                .wasSuccessful(),
            message);
        require(
            ItemStack.areItemStacksEqual(input.getStackInSlot(0), before)
                && fluid.isFluidStackIdentical(tank.getFillableStack()),
            "blocked craft took inputs");
    }

    private void startBatch(ItemStack expected) {
        energy.setStoredEU(energy.getEUCapacity());
        controller.enableWorking();
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), "failed to start " + expected + " " + result.getDisplayString());
        for (int i = 0; i < 5; i++) require(input.getStackInSlot(i) == null, "remaining input in slot " + i);
        require(tank.getFillableStack() == null || tank.getFillableStack().amount == 0, "did not consume fluid");
        var tasks = machine.getRecipeThreadTasks();
        var task = tasks.stream()
            .filter(
                t -> t.getOutputs()
                    .hasItemOutput(expected))
            .findFirst()
            .orElseThrow(() -> new AssertionError("pending output " + expected));
        // Run assembly in real time. Other checks only need the final powered tick and physical delivery.
        if (stage != Stage.CONDENSATE) task.advance(task.getDuration() - 1);
        product = expected;
    }

    private RecipeThreadTask assemblyTask() {
        return machine.getRecipeThreadTasks()
            .stream()
            .filter(task -> task.getStation() == 3)
            .findFirst()
            .orElseThrow(
                () -> new AssertionError("missing outer ring job at " + stage + " after " + waitTicks + " ticks"));
    }

    private boolean received() {
        int total = 0;
        for (int i = 0; i < output.getSizeInventory(); i++) {
            ItemStack item = output.getStackInSlot(i);
            if (item == null) continue;
            require(item.isItemEqual(product) && ItemStack.areItemStackTagsEqual(item, product), "unexpected " + item);
            total += item.stackSize;
        }
        if (total == 0) return false;
        require(total == product.stackSize, "delivered " + total + " of " + product);
        require(
            machine.getRecipeThreadTasks()
                .size() == (stage == Stage.RESTORE_LARGE ? 1 : 0),
            "unexpected task count after delivery");
        report.append("delivered ")
            .append(product)
            .append('\n');
        for (int i = 0; i < output.getSizeInventory(); i++) output.setInventorySlotContents(i, null);
        return true;
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private enum Stage {
        BUILD,
        ACCELERATION,
        TARGET,
        ADD_MEDIUM,
        BEAM,
        ADD_LARGE,
        CONDENSATE,
        BREAK_LARGE,
        PARK,
        RUN_INNER,
        RESTORE_LARGE,
        BREAK_MEDIUM,
        RESTORE_MEDIUM,
        RESUME_FULL,
        BREAK_SMALL,
        RESTORE_SMALL,
        FINISH
    }
}
