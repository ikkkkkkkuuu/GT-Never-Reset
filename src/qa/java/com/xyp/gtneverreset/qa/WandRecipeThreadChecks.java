package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.LightHunterSpaceStation;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachineWithRecipe;
import gregtech.api.metatileentity.implementations.MTEBasicMachineWithRecipe.SpecialEffects;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.misc.WirelessNetworkManager;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/WandRecipeThreadChecks.java
@Mod(
    modid = "wandthreadqa",
    name = "Wand recipe thread QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WandRecipeThreadChecks {

    private Method accelerate;
    private BaseMetaTileEntity furnace;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) throws Exception {
        accelerate = UniversalWandAccelerationHandler.class
            .getDeclaredMethod("accelerateGt", IGregTechTileEntity.class, TileEntity.class, int.class);
        accelerate.setAccessible(true);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        var server = MinecraftServer.getServer();
        World world = server.worldServerForDimension(0);
        if (furnace == null) {
            if (event.phase != TickEvent.Phase.END) return;
            // Leave the following tick's shared launch budget available for the next recipe.
            furnace = place(world, GTNRMachineID.LargeFurnace, 4, 0);
            var machine = (GTNRMultiBlockBase<?>) furnace.getMetaTileEntity();
            addEnergyHatch(machine, world);
            machine.loadNBTData(singleRecipe());
            startController(furnace);
            return;
        }
        if (event.phase != TickEvent.Phase.START) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        checkRestart(world);
        checkMachine(world, GTNRMachineID.UniversalJointFactory, 0, 1);
        checkMachine(world, GTNRMachineID.UniversalJointFactory, 1, 0);
        checkMachine(world, GTNRMachineID.LargeOreProcessor, 2, 1);
        checkSatellite(world);
        checkWoodPlant(world);
        checkShortRecipes(world);
        Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "PASS\n");
        server.initiateShutdown();
    }

    private void checkShortRecipes(World world) throws Exception {
        world.setBlock(7, 100, 7, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(7, 100, 7);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Machine_LV_Assembler.get(1)
                .getItemDamage());
        tile.updateEntity();
        var machine = new RepeatingMachine();
        tile.setMetaTileEntity(machine);
        machine.setBaseMetaTileEntity(tile);
        tile.enableWorking();
        tile.setActive(true);
        machine.mMaxProgresstime = 1;
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long[] allocations = new long[11];
        for (int round = -4; round < allocations.length; round++) {
            int before = machine.completed;
            long bytes = bean.getCurrentThreadAllocatedBytes();
            boost(tile, 1024);
            if (round >= 0) allocations[round] = bean.getCurrentThreadAllocatedBytes() - bytes;
            require(
                machine.completed == before + 1024 && machine.marked == machine.completed,
                "each short recipe must complete once inside the acceleration scope");
            require(
                !UniversalWandAccelerationHandler.isUpdating(tile)
                    && !UniversalWandAccelerationHandler.isCompletingRecipe(tile),
                "completion leaked into normal ticks");
        }
        Arrays.sort(allocations);
        System.out.println("[wand-qa] 1024 one-tick completions median bytes=" + allocations[allocations.length / 2]);
        int before = machine.completed;
        machine.mProgresstime = -1;
        boost(tile, 1024);
        require(machine.completed == before && machine.mProgresstime == -1, "accelerated low-power recovery");
        machine.mProgresstime = 0;
        machine.mMaxProgresstime = 5;
        boost(tile, 12);
        require(machine.completed == before + 2 && machine.mProgresstime == 2, "five-tick recipe remainder lost");
        world.setBlockToAir(7, 100, 7);
    }

    private static BaseMetaTileEntity place(World world, GTNRMachineID id, int x, int z) {
        world.setBlock(x, 100, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, 100, z);
        tile.setInitialValuesAsNBT(null, (short) id.id);
        tile.updateEntity();
        return tile;
    }

    private static BaseMetaTileEntity hatch(World world, ItemList type) {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(
            null,
            (short) type.get(1)
                .getItemDamage());
        return tile;
    }

    private static BaseMetaTileEntity addEnergyHatch(GTNRMultiBlockBase<?> machine, World world) {
        var power = hatch(world, ItemList.Hatch_Energy_MV);
        power.setStoredEU(10000);
        machine.mEnergyHatches.add((MTEHatchEnergy) power.getMetaTileEntity());
        return power;
    }

    private static void startController(BaseMetaTileEntity tile) {
        var machine = (MTEMultiBlockBase) tile.getMetaTileEntity();
        machine.fixAllIssues();
        machine.mMachine = true;
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
        tile.enableWorking();
        tile.updateEntity();
    }

    private void checkMachine(World world, GTNRMachineID id, int x, int shortSlot) throws Exception {
        var tile = place(world, id, x, 0);
        var machine = (GTNRMultiBlockBase<?>) tile.getMetaTileEntity();
        var power = addEnergyHatch(machine, world);
        var tasks = new NBTTagList();
        var empty = new RecipeThreadOutputs(null, null);
        tasks.appendTag(new RecipeThreadTask(shortSlot, 1, 10, 1, empty).save());
        tasks.appendTag(new RecipeThreadTask(1 - shortSlot, 1, 600, 1, empty).save());
        tasks.appendTag(new RecipeThreadTask(2, 1, 10, 1, empty).save());
        var blocked = new RecipeThreadOutputs(new ItemStack[] { new ItemStack(Items.diamond) }, null);
        tasks.appendTag(new RecipeThreadTask(3, 1, 12, 1, blocked).save());
        tasks.appendTag(new RecipeThreadTask(4, 100000, 2, 1, empty).save());
        tasks.appendTag(new RecipeThreadTask(1000, 1, 2, 1, empty).save());
        var tag = new NBTTagCompound();
        tag.setTag("gtnrRecipeThreads", tasks);
        machine.loadNBTData(tag);
        startController(tile);
        var jobs = machine.getRecipeThreadTasks();
        require(tile.isActive() && machine.getRunningRecipeThreads() == 4, "expected four powered threads on " + id);
        long energy = power.getStoredEU();
        require(energy < 10000, "ordinary progress did not draw power");
        boost(tile, 4);
        require(
            machine.mProgresstime == 5 && jobs.get(0)
                .getProgress() == 5
                && jobs.get(1)
                    .getProgress() == 5,
            "display and both real tasks must advance");
        tile.disableWorking();
        boost(tile, 256);
        require(
            jobs.get(0)
                .getProgress() == 5,
            "disabled controller advanced");
        tile.enableWorking();
        boost(tile, 256);
        require(
            jobs.get(shortSlot)
                .isFinished()
                && jobs.get(2)
                    .isFinished()
                && machine.recipesDone == 2,
            "simultaneous completions were not settled exactly once");
        require(
            jobs.get(1 - shortSlot)
                .getProgress() == 261 && machine.mProgresstime == 261,
            "unused ticks lost or counted twice after changing displayed slot");
        require(
            jobs.get(3)
                .isFinished()
                && machine.getRecipeThreadTasks()
                    .contains(jobs.get(3)),
            "blocked output was dropped");
        require(
            jobs.get(4)
                .getProgress() == 0
                && jobs.get(5)
                    .getProgress() == 0,
            "power-starved or out-of-range slot advanced");
        require(power.getStoredEU() == energy, "extra GT completion ticks drained power");
        boost(tile, 339);
        require(machine.recipesDone == 3 && !tile.isActive(), "last thread did not settle on the exact boundary");
        require(
            !UniversalWandAccelerationHandler.isCompletingRecipe(tile)
                && !UniversalWandAccelerationHandler.isUpdating(tile),
            "leaked acceleration state");
    }

    private static NBTTagCompound singleRecipe() {
        var tasks = new NBTTagList();
        tasks.appendTag(new RecipeThreadTask(0, 8, 10, 1, new RecipeThreadOutputs(null, null)).save());
        var tag = new NBTTagCompound();
        tag.setTag("gtnrRecipeThreads", tasks);
        return tag;
    }

    private void checkRestart(World world) throws Exception {
        var machine = (GTNRMultiBlockBase<?>) furnace.getMetaTileEntity();
        var input = (MTEHatchInputBus) hatch(world, ItemList.Hatch_Input_Bus_LV).getMetaTileEntity();
        var output = (MTEHatchOutputBus) hatch(world, ItemList.Hatch_Output_Bus_HV).getMetaTileEntity();
        machine.mInputBusses.add(input);
        machine.mOutputBusses.add(output);
        input.setInventorySlotContents(0, new ItemStack(Items.beef));
        require(
            machine.getRecipeMap()
                .findRecipeQuery()
                .items(new ItemStack(Items.beef))
                .findAll()
                .findAny()
                .isPresent(),
            "missing smelting recipe");
        require(
            !machine.getStoredInputs()
                .isEmpty(),
            "input bus is not visible");
        boost(furnace, 1024);
        require(
            machine.recipesDone == 2 && machine.getRecipeThreadTasks()
                .isEmpty(),
            "next recipe did not finish, completed=" + machine.recipesDone
                + ", active="
                + furnace.isActive()
                + ", input="
                + input.getStackInSlot(0)
                + ", result="
                + machine.getCheckRecipeResult()
                    .getDisplayString());
        require(
            input.getStackInSlot(0) == null && Arrays.stream(output.mInventory)
                .filter(stack -> stack != null && stack.getItem() == Items.cooked_beef)
                .mapToInt(stack -> stack.stackSize)
                .sum() == 1,
            "next recipe did not consume and deliver exactly once");
    }

    private void checkSatellite(World world) throws Exception {
        var station = place(world, GTNRMachineID.LightHunterSpaceStation, 0, 8);
        station.setFrontFacing(ForgeDirection.NORTH);
        UUID owner = UUID.randomUUID();
        station.setOwnerUuid(owner);
        WirelessNetworkManager.strongCheckOrAddUser(owner);
        WirelessNetworkManager.setUserEU(owner, BigInteger.valueOf(LightHunterSpaceStation.MAINTENANCE_EUT + 1000));
        startController(station);
        var tile = place(world, GTNRMachineID.AssemblySatelliteMkI, 9, 49);
        tile.setFrontFacing(ForgeDirection.WEST);
        var machine = (GTNRMultiBlockBase<?>) tile.getMetaTileEntity();
        machine.loadNBTData(singleRecipe());
        startController(tile);
        require(
            WirelessNetworkManager.getUserEU(owner)
                .equals(BigInteger.valueOf(992)),
            "wireless tick cost");
        boost(tile, 9);
        require(machine.recipesDone == 1, "satellite did not complete");
        require(
            WirelessNetworkManager.getUserEU(owner)
                .equals(BigInteger.valueOf(992)),
            "wireless charge on completion");
    }

    private void checkWoodPlant(World world) throws Exception {
        var tile = place(world, GTNRMachineID.WoodChemicalPlant, 3, 0);
        var machine = (GTNRMultiBlockBase<?>) tile.getMetaTileEntity();
        addEnergyHatch(machine, world);
        var tag = singleRecipe();
        tag.setInteger("nitrogenBoostTicks", 100);
        machine.loadNBTData(tag);
        startController(tile);
        require(machine.mProgresstime == 2, "ordinary progress lost its nitrogen bonus");
        boost(tile, 8);
        require(machine.recipesDone == 1, "wood plant did not complete");
        var saved = new NBTTagCompound();
        machine.saveNBTData(saved);
        require(saved.getInteger("nitrogenBoostTicks") == 99, "extra nitrogen tick consumed");
    }

    private void boost(BaseMetaTileEntity tile, int rate) throws Exception {
        require((boolean) accelerate.invoke(null, tile, tile, rate), "GT acceleration fell through to normal ticking");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    /** Keep the real GT tile update, replacing just the recipe body with a deterministic restart. */
    private static final class RepeatingMachine extends MTEBasicMachineWithRecipe {

        private int completed;
        private int marked;

        private RepeatingMachine() {
            super(
                "qa.wand",
                1,
                new String[0],
                RecipeMaps.assemblerRecipes,
                1,
                1,
                false,
                false,
                0,
                1,
                new ITexture[0][][],
                null,
                SpecialEffects.NONE);
        }

        @Override
        public void onPostTick(IGregTechTileEntity base, long tick) {
            TileEntity tile = (TileEntity) base;
            if (UniversalWandAccelerationHandler.isUpdating(tile)
                && UniversalWandAccelerationHandler.isCompletingRecipe(tile)) marked++;
            if (++mProgresstime == mMaxProgresstime) {
                completed++;
                mProgresstime = 0;
            }
        }
    }
}
