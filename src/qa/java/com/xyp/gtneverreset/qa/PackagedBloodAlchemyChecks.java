package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.utils.enums.AltarStatus;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;

import WayofTime.alchemicalWizardry.ModBlocks;
import WayofTime.alchemicalWizardry.ModItems;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import WayofTime.alchemicalWizardry.common.tileEntity.TEWritingTable;
import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.container.ContainerNull;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Run with run-machine-stress.init.gradle in a fresh server world. */
@Mod(
    modid = "gtnrpackagedalchemyqa",
    name = "Packaged blood alchemy checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class PackagedBloodAlchemyChecks {

    private static final String OWNER = "AlchemyQA";
    private static final int Y = 200;
    private static final int ORB = 0;
    private static final int OUTPUT = 6;
    private static final int RECIPE_TICKS = 100;
    private static final int PAUSE_TICKS = 25;
    private static final int STARTING_LP = 10000;
    private TileEntityPackagedProvider provider;
    private TEWritingTable table;
    private PackagedTarget target;
    private ItemStack orb;
    private int cost;
    private int ticks;
    private int dispatched;
    private int decoySlot;
    private boolean buckets;
    private boolean unblocked;
    private boolean done;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (++ticks >= 500) throw new AssertionError("timeout at " + dispatched + ", " + provider.getAltarStatus());
            if (!check(server.worldServerForDimension(0))) return;
            Files.writeString(
                output,
                "PASS\nNative weak binding agent and obsidian, orb tier, exact inputs, LP pause/resume, NBT, "
                    + "output isolation, full returns and two empty buckets.\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + failure);
            failure.printStackTrace();
        }
        done = true;
        server.initiateShutdown();
    }

    private boolean check(World world) throws Exception {
        if (provider == null) {
            install(world);
            return false;
        }
        var expected = buckets ? new ItemStack(Blocks.obsidian) : new ItemStack(ModItems.weakBindingAgent);
        if (dispatched == 0) {
            if (provider.isBusy()) return false;
            var grid = provider.getProxy()
                .getGrid()
                .<ICraftingGrid>getCache(ICraftingGrid.class);
            for (var pattern : grid.getCraftingFor(AEItemStack.create(expected), null, 0, world)) {
                dispatch(pattern, expected);
                break;
            }
            return false;
        }
        require(ItemStack.areItemStacksEqual(orb, table.getStackInSlot(ORB)), "bound orb changed");
        int elapsed = ticks - dispatched;
        if (!buckets && elapsed <= PAUSE_TICKS) {
            require(!table.isWorking() && table.getStackInSlot(OUTPUT) == null, "crafted without LP");
            require(provider.queuedJobs() == 1 && !provider.releaseInterrupted(0), "lost a live receipt");
            require(ItemStack.areItemStacksEqual(expected, table.getStackInSlot(decoySlot)), "collected an input");
            if (elapsed == PAUSE_TICKS) {
                table.setInventorySlotContents(decoySlot, null);
                SoulNetworkHandler.setCurrentEssence(OWNER, cost);
            }
            return false;
        }
        if (elapsed == (buckets ? 1 : PAUSE_TICKS + 1)) {
            require(table.isWorking() && SoulNetworkHandler.getCurrentEssence(OWNER) < cost, "no native LP drain");
            var saved = new NBTTagCompound();
            table.writeToNBT(saved);
            table.clear();
            table.readFromNBT(saved);
            require(table.isWorking() && table.isRecipeValid(), "lost recipe on NBT round trip");
            if (buckets) {
                // Move a bucket during processing. The old slot no longer belongs to the recipe.
                table.setInventorySlotContents(4, table.getStackInSlot(1));
                table.setInventorySlotContents(1, new ItemStack(Items.diamond));
            }
            for (int i = TileEntityPackagedProvider.PATTERNS; i < TileEntityPackagedProvider.CORE; i++) {
                provider.setInventorySlotContents(i, new ItemStack(Items.stick));
            }
        }
        return checkReturns(expected);
    }

    private boolean checkReturns(ItemStack expected) {
        if (!unblocked) {
            if (provider.getAltarStatus() != AltarStatus.ReturnsFull) return false;
            require(
                provider.queuedJobs() == 1 && ItemStack.areItemStacksEqual(expected, table.getStackInSlot(OUTPUT)),
                "full returns must leave the completed recipe on the table");
            require(SoulNetworkHandler.getCurrentEssence(OWNER) == 0, "wrong LP cost");
            // A spare slot containing another empty bucket is not owned by the receipt.
            if (buckets) {
                table.setInventorySlotContents(decoySlot, new ItemStack(Items.bucket));
                var saved = new NBTTagCompound();
                table.writeToNBT(saved);
                table.clear();
                table.readFromNBT(saved);
            }
            for (int i = TileEntityPackagedProvider.PATTERNS; i < TileEntityPackagedProvider.CORE; i++) {
                provider.setInventorySlotContents(i, null);
            }
            unblocked = true;
            return false;
        }
        if (provider.queuedJobs() != 0) return false;
        int products = 0;
        int containers = 0;
        for (int i = TileEntityPackagedProvider.PATTERNS; i < TileEntityPackagedProvider.CORE; i++) {
            var stack = provider.getStackInSlot(i);
            if (stack == null) continue;
            if (ItemStack.areItemStacksEqual(expected, stack)) products++;
            else if (stack.getItem() == Items.bucket) containers += stack.stackSize;
            else throw new AssertionError("unexpected return: " + stack);
        }
        require(products == 1 && containers == (buckets ? 2 : 0), "incorrect product or container count");
        for (int i = 1; i <= OUTPUT; i++) {
            var wanted = buckets && i == decoySlot ? new ItemStack(Items.bucket) : null;
            if (buckets && i == 1) wanted = new ItemStack(Items.diamond);
            require(ItemStack.areItemStacksEqual(wanted, table.getStackInSlot(i)), "wrong contents of slot " + i);
        }
        if (!buckets) {
            provider.setInventorySlotContents(TileEntityPackagedProvider.PATTERNS, null);
            buckets = true;
            unblocked = false;
            dispatched = 0;
            return false;
        }
        return true;
    }

    private void dispatch(ICraftingPatternDetails pattern, ItemStack expected) {
        SoulNetworkHandler.setCurrentEssence(OWNER, STARTING_LP);
        if (!buckets) checkRejections(pattern, expected);
        var inputs = new InventoryCrafting(new ContainerNull(), 2, 1);
        inputs.setInventorySlotContents(
            0,
            buckets ? new ItemStack(Items.water_bucket) : new ItemStack(ModItems.simpleCatalyst, 2));
        inputs.setInventorySlotContents(1, new ItemStack(buckets ? Items.lava_bucket : Items.clay_ball));
        require(provider.pushPattern(pattern, inputs), "dispatch failed: " + provider.getAltarStatus());
        require(!provider.pushPattern(pattern, inputs) && provider.queuedJobs() == 1, "duplicate dispatch");
        require(!table.isWorking() && SoulNetworkHandler.getCurrentEssence(OWNER) == STARTING_LP, "prepaid the recipe");
        require(ItemStack.areItemStacksEqual(expected, table.getResultingItemStack()), "native recipe mismatch");
        cost = RECIPE_TICKS * table.getAmountNeeded(orb);
        require(cost > 0, "expected a paid recipe");
        SoulNetworkHandler.setCurrentEssence(OWNER, buckets ? cost : 0);
        decoySlot = 0;
        for (int i = 1; i < OUTPUT; i++) {
            if (table.getStackInSlot(i) == null) decoySlot = i;
        }
        require(decoySlot > 0, "no free slot");
        // Leave a matching item in an input through at least one provider collection pass.
        if (!buckets) table.setInventorySlotContents(decoySlot, expected.copy());
        dispatched = ticks;
    }

    private void checkRejections(ICraftingPatternDetails pattern, ItemStack expected) {
        reject(pattern, 2, "missing orb");
        table.setInventorySlotContents(ORB, new ItemStack(ModItems.apprenticeBloodOrb));
        reject(pattern, 2, "unbound orb");
        var weak = new ItemStack(ModItems.weakBloodOrb);
        SoulNetworkHandler.checkAndSetItemOwner(weak, OWNER);
        table.setInventorySlotContents(ORB, weak);
        reject(pattern, 2, "low tier");
        orb = new ItemStack(ModItems.apprenticeBloodOrb);
        SoulNetworkHandler.checkAndSetItemOwner(orb, OWNER);
        table.setInventorySlotContents(ORB, orb.copy());
        reject(pattern, 1, "missing catalyst");
        reject(pattern, 3, "extra catalyst");
        reject(pattern, 6, "overflow");
        var fluid = new MEInventoryCrafting(new ContainerNull(), 3, 1);
        fluid.setInventorySlotContents(0, AEItemStack.create(new ItemStack(ModItems.simpleCatalyst, 2)));
        fluid.setInventorySlotContents(1, AEItemStack.create(new ItemStack(Items.clay_ball)));
        fluid.setInventorySlotContents(2, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1000)));
        reject(pattern, fluid, "extra fluid");
        var wrong = new InventoryCrafting(new ContainerNull(), 2, 1);
        wrong.setInventorySlotContents(0, new ItemStack(Items.water_bucket));
        wrong.setInventorySlotContents(1, new ItemStack(Items.lava_bucket));
        reject(pattern, wrong, "different recipe with the wrong output");
        for (int slot : new int[] { 1, OUTPUT }) {
            table.setInventorySlotContents(slot, expected.copy());
            reject(pattern, 2, "occupied slot " + slot);
            table.setInventorySlotContents(slot, null);
        }
    }

    private void reject(ICraftingPatternDetails pattern, int catalysts, String label) {
        var inputs = new InventoryCrafting(new ContainerNull(), 2, 1);
        inputs.setInventorySlotContents(0, new ItemStack(ModItems.simpleCatalyst, catalysts));
        inputs.setInventorySlotContents(1, new ItemStack(Items.clay_ball));
        reject(pattern, inputs, label);
    }

    private void reject(ICraftingPatternDetails pattern, InventoryCrafting inputs, String label) {
        var adapter = PackagedCoreRegistry.get(provider.getStackInSlot(TileEntityPackagedProvider.CORE));
        var first = inputs.getStackInSlot(0)
            .copy();
        var second = inputs.getStackInSlot(1)
            .copy();
        var before = new NBTTagCompound();
        table.writeToNBT(before);
        require(adapter.dispatch(provider, target, pattern, inputs) == null, "accepted " + label);
        var after = new NBTTagCompound();
        table.writeToNBT(after);
        require(
            before.equals(after) && SoulNetworkHandler.getCurrentEssence(OWNER) == STARTING_LP,
            "side effects: " + label);
        require(
            ItemStack.areItemStacksEqual(inputs.getStackInSlot(0), first)
                && ItemStack.areItemStacksEqual(inputs.getStackInSlot(1), second),
            "modified supplied ingredients: " + label);
    }

    private void install(World world) {
        var grid = new InventoryCrafting(new ContainerNull(), 3, 3);
        grid.setInventorySlotContents(0, new ItemStack(ModBlocks.blockWritingTable));
        grid.setInventorySlotContents(8, GTNRItemList.BasicPackagedCore.get(1));
        require(
            ItemStack.areItemStacksEqual(
                CraftingManager.getInstance()
                    .findMatchingRecipe(grid, world),
                GTNRItemList.BloodAlchemyCore.get(1)),
            "shapeless core recipe missing");
        var spawn = world.getSpawnPoint();
        int x = (spawn.posX & ~15) + 40;
        int z = (spawn.posZ & ~15) + 8;
        world.setBlock(x, Y, z, ModBlocks.blockWritingTable);
        table = (TEWritingTable) world.getTileEntity(x, Y, z);
        var definitions = AEApi.instance()
            .definitions();
        world.setBlock(
            x + 3,
            Y,
            z,
            definitions.blocks()
                .energyCellCreative()
                .maybeBlock()
                .get());
        world.setBlock(x + 2, Y, z, Block.getBlockFromItem(GTNRItemList.WirelessPackagedPatternProvider.getItem()));
        provider = (TileEntityPackagedProvider) world.getTileEntity(x + 2, Y, z);
        provider.setOwnerName(OWNER);
        provider.setInventorySlotContents(TileEntityPackagedProvider.CORE, GTNRItemList.BloodAlchemyCore.get(1));
        target = new PackagedTarget(0, x, Y, z, ForgeDirection.UP.ordinal());
        require(provider.bind(target), "binding failed");
        encode(
            0,
            new ItemStack(ModItems.weakBindingAgent),
            new ItemStack(ModItems.simpleCatalyst, 2),
            new ItemStack(Items.clay_ball));
        encode(1, new ItemStack(Blocks.obsidian), new ItemStack(Items.water_bucket), new ItemStack(Items.lava_bucket));
    }

    private void encode(int slot, ItemStack result, ItemStack... inputs) {
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        tag.setTag("in", stackList(inputs));
        tag.setTag("out", stackList(result));
        tag.setBoolean("crafting", false);
        PackagedRecipeType.BLOOD_ALCHEMY.write(tag);
        encoded.setTagCompound(tag);
        provider.setInventorySlotContents(slot, encoded);
    }

    private static NBTTagList stackList(ItemStack... stacks) {
        var list = new NBTTagList();
        for (var stack : stacks) list.appendTag(
            AEItemStack.create(stack)
                .toNBTGeneric());
        return list;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
