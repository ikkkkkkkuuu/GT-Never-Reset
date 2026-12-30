package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Future;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardMaterials;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.StringFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.tileentities.machines.multi.MTEIndustrialExtruder;

@Mod(
    modid = "wildcardorderqa",
    name = "Wildcard rod order QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WildcardOrderChecks {

    private static final List<String> METALS = List.of("BlackMetal", "BloodSteel", "Hypogen", "Iron");
    private static final int INGOTS = 64;
    private static final int RODS = 128;

    private BaseMetaTileEntity controller, energy;
    private MTEIndustrialExtruder extruder;
    private CircuitMEPatternBuffer hatch;
    private IAEItemStack ingots, rods, die;
    private ICraftingCPU cpu;
    private Future<ICraftingJob> plan;
    private ICraftingLink link;
    private int ticks, seeded, materialIndex;
    private boolean running;
    private long usedEU;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var result = Path.of(System.getProperty("gtnr.wildcard.server.result"));
        try {
            if (++ticks == 1) {
                world.theChunkProviderServer.loadChunk(0, 0);
                build(world);
                prepareOrder();
                return;
            }
            if (ticks > 1200) throw new AssertionError(
                "timeout, hatch active=" + hatch.isActive() + ", submitted=" + (link != null) + ", running=" + running);
            if (!advance(world)) return;
            System.out.printf(
                "[wildcard-order-qa] PASS %s %d -> %d, %d EU%n",
                METALS.get(materialIndex),
                INGOTS,
                RODS,
                usedEU);
            if (materialIndex + 1 < METALS.size()) {
                materialIndex++;
                prepareOrder();
                return;
            }
            Files.writeString(result, "PASS\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + METALS.get(materialIndex) + " " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void build(World world) {
        controller = place(
            world,
            new ChunkCoordinates(4, 80, 4),
            ItemList.IndustrialExtruder.get(1),
            ForgeDirection.NORTH);
        controller.disableWorking();
        extruder = (MTEIndustrialExtruder) controller.getMetaTileEntity();
        extruder.construct(new ItemStack(Items.stick), false);
        // Use the rear panel so the ME drive, controller and CPU fit outside the extruder.
        var ports = new ArrayList<ChunkCoordinates>();
        var casing = Casings.TensionResistantMachineCasing;
        for (int y = 82; y >= 79; y--) for (int x = 0; x < 16; x++) {
            if (world.getBlock(x, y, 7) == casing.getBlock()
                && world.getBlockMetadata(x, y, 7) == casing.getBlockMeta()) ports.add(new ChunkCoordinates(x, y, 7));
        }
        require(ports.size() >= 4, "missing rear panel");
        place(world, ports.get(0), ItemList.Hatch_Muffler_UV.get(1), ForgeDirection.UP);
        var bus = place(world, ports.get(1), GTNRItemList.CircuitMEPatternBuffer.get(1), ForgeDirection.SOUTH);
        bus.enableWorking();
        hatch = (CircuitMEPatternBuffer) bus.getMetaTileEntity();
        energy = place(world, ports.get(2), ItemList.Hatch_Energy_UXV.get(1), ForgeDirection.SOUTH);
        place(world, ports.get(3), ItemList.Hatch_Maintenance.get(1), ForgeDirection.SOUTH);
        require(
            extruder.checkStructure(true, controller) && extruder.mDualInputHatches.contains(hatch)
                && extruder.getRecipeMap() == RecipeMaps.extruderRecipes,
            "industrial extruder did not form with the circuit pattern hatch");
        extruder.fixAllIssues();
        extruder.setBatchMode(false);
        extruder.mStartUpCheck = -1;
        extruder.mUpdate = 2000;

        var definitions = AEApi.instance()
            .definitions();
        var blocks = definitions.blocks();
        placeAE(world, bus, 1, blocks.drive());
        var drive = (TileDrive) world.getTileEntity(bus.xCoord, bus.yCoord, bus.zCoord + 1);
        drive.setInventorySlotContents(
            0,
            definitions.items()
                .cell1k()
                .maybeStack(1)
                .get());
        placeAE(world, bus, 2, blocks.creativeEnergyController());
        placeAE(world, bus, 3, blocks.craftingStorage1k());

        var pattern = GTNRItemList.WildcardPattern.get(1);
        WildcardPatternGenerator.markAsWildcard(pattern);
        PatternRecipeMap.write(pattern, RecipeMaps.extruderRecipes.unlocalizedName);
        WildcardModelState
            .setFilters(pattern, List.of(new StringFilterComponent("^(" + String.join("|", METALS) + ")$", true)));
        WildcardModelState.setInputs(
            pattern,
            List.of(
                new PrefixIOComponent(OrePrefixes.ingot, INGOTS),
                new SimpleIOComponent(ItemList.Shape_Extruder_Rod.get(0), 1)));
        WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.stick, RODS)));
        hatch.setInventorySlotContents(0, pattern);
        die = AEItemStack.create(ItemList.Shape_Extruder_Rod.get(1));
    }

    private void prepareOrder() {
        // Keep the machine stopped until the CPU delivery and the zero-sized die have been inspected.
        controller.disableWorking();
        String metal = METALS.get(materialIndex);
        ingots = AEItemStack.create(WildcardMaterials.makePrefixStack(OrePrefixes.ingot, metal, INGOTS));
        rods = AEItemStack.create(WildcardMaterials.makePrefixStack(OrePrefixes.stick, metal, RODS));
        require(ingots.getStackSize() == INGOTS && rods.getStackSize() == RODS, "incorrect material quantities");
        plan = null;
        link = null;
        running = false;
        usedEU = 0;
        seeded = 0;
    }

    private boolean advance(World world) throws Exception {
        if (running) {
            usedEU += energy.getEUCapacity() - energy.getStoredEU();
            energy.setStoredEU(energy.getEUCapacity());
        }
        if (ticks < 40 || !hatch.isActive()) return false;
        var proxy = hatch.getProxy();
        var crafting = proxy.getCrafting();
        var source = hatch.getMEOutputActionSource();
        require(stored(die) == 0, "physical die in ME storage");
        if (seeded == 0) {
            if (crafting.getCpus()
                .isEmpty()) return false;
            var options = crafting.getCraftingFor((IAEStack<?>) rods, null, 0, world);
            if (options.isEmpty()) return false;
            require(options.size() == 1, "unexpected alternate rod recipe");
            checkPattern(
                options.iterator()
                    .next());
            require(stored(ingots) == 0 && stored(rods) == 0, "unexpected initial stock");
            require(
                proxy.getStorage()
                    .getItemInventory()
                    .injectItems(ingots.copy(), Actionable.MODULATE, source) == null,
                "failed to seed ingots");
            seeded = ticks;
            return false;
        }
        if (plan == null) {
            if (ticks - seeded < 20) return false;
            require(stored(ingots) == INGOTS && stored(rods) == 0, "wrong balance before crafting");
            plan = crafting.beginCraftingJob(world, proxy.getGrid(), source, (IAEStack<?>) rods.copy(), null);
            return false;
        }
        if (link == null) {
            if (!plan.isDone()) return false;
            var job = plan.get();
            require(!job.isSimulation(), "AE calculated a simulation only");
            cpu = crafting.getCpus()
                .iterator()
                .next();
            link = crafting.submitJob(job, null, cpu, false, source);
            require(link != null, "CPU rejected the order");
            return false;
        }
        require(!link.isCanceled(), "AE canceled the job");
        var slot = hatch.getPatternSlot(0);
        if (!running) {
            if (slot.isEmpty()) return false;
            var real = slot.getStoredItems();
            require(
                real.size() == 1 && ingots.isSameType(real.get(0))
                    && real.get(0)
                        .getStackSize() == INGOTS,
                "the CPU must deliver only ingots");
            var visible = slot.getItemInputs();
            require(
                visible.length == 2 && Arrays.stream(visible)
                    .anyMatch(item -> ItemStack.areItemStacksEqual(item, ingots.getItemStack()))
                    && Arrays.stream(visible)
                        .anyMatch(item -> ItemStack.areItemStacksEqual(item, ItemList.Shape_Extruder_Rod.get(0))),
                "wrong machine inputs or missing virtual die");
            require(stored(ingots) == 0 && stored(rods) == 0, "CPU did not debit the ingots");
            running = true;
            energy.setStoredEU(energy.getEUCapacity());
            controller.enableWorking();
            return false;
        }
        if (cpu.isBusy() || stored(rods) < RODS) return false;
        require(
            stored(rods) == RODS && stored(ingots) == 0 && slot.isEmpty() && usedEU > 0 && extruder.mMachine,
            "incorrect final inventory or no energy consumed");
        return true;
    }

    private void checkPattern(ICraftingPatternDetails pattern) {
        var inputs = pattern.getCondensedAEInputs();
        var outputs = pattern.getCondensedAEOutputs();
        var molds = CircuitPatternCodec.molds(pattern);
        require(
            inputs.length == 1 && ingots.isSameType(inputs[0]) && inputs[0].getStackSize() == INGOTS,
            "AE must request only ingots");
        require(
            outputs.length == 1 && rods.isSameType(outputs[0]) && outputs[0].getStackSize() == RODS,
            "wrong rod yield");
        require(
            molds.length == 1 && ItemStack.areItemStacksEqual(molds[0], ItemList.Shape_Extruder_Rod.get(0)),
            "missing virtual rod die");
    }

    private long stored(IAEItemStack key) throws Exception {
        var value = hatch.getProxy()
            .getStorage()
            .getItemInventory()
            .extractItems(
                key.copy()
                    .setStackSize(1_000),
                Actionable.SIMULATE,
                hatch.getMEOutputActionSource());
        return value == null ? 0 : value.getStackSize();
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack item, ForgeDirection facing) {
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) item.getItemDamage());
        tile.setFrontFacing(facing);
        tile.updateEntity();
        return tile;
    }

    private static void placeAE(World world, BaseMetaTileEntity bus, int offset, ITileDefinition definition) {
        var item = definition.maybeStack(1)
            .get();
        world.setBlock(
            bus.xCoord,
            bus.yCoord,
            bus.zCoord + offset,
            Block.getBlockFromItem(item.getItem()),
            item.getItemDamage(),
            3);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
