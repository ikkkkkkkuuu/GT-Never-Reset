package com.xyp.gtneverreset.qa;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.items.MetaGeneratedTool;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.TurbineStatCalculator;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;
import gregtech.common.misc.WirelessNetworkManager;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchTurbine;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MegaGasTurbineChecks.java -PbenchOutput=build/mega-gas-qa
@Mod(
    modid = "megagasturbineqa",
    name = "Mega Gas Turbine dedicated server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MegaGasTurbineChecks {

    private static final int Y = 100;
    private static final int[] ROTOR_DEPTHS = { 10, 12, 13, 15, 23, 25, 26, 28, 35, 37, 38, 40 };
    private Rig base;
    private Rig upgraded;
    private int ticks;
    private String normalRun;
    private String highSpeedRun;
    private int fullFlow;
    private boolean checkedWireless;
    private BigInteger wirelessStart;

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
        var output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (base == null) {
                checkRecipe();
                var world = server.worldServerForDimension(0);
                base = new Rig(world, ForgeDirection.NORTH, false);
                upgraded = new Rig(world, ForgeDirection.SOUTH, true);
                checkUpgradeMaterials(base.turbine);
                return;
            }
            base.collect();
            if (++ticks > 1_500) throw new AssertionError("Turbine startup timed out");
            if (highSpeedRun == null) {
                checkOutput(server);
                return;
            }
            if (base.fullSpeedTicks < 60) return;
            long rating = GTValues.V[VoltageIndex.UEV];
            if (fullFlow == 0) {
                base.verify(rating);
                fullFlow = base.turbine.getGasLitresPerSecond();
                require(fullFlow > 0, "Missing full-speed gas flow");
                base.limitOutput();
                return;
            }
            if (!checkedWireless) {
                base.verify(rating);
                int halfFlow = base.turbine.getGasLitresPerSecond();
                require(Math.abs(fullFlow - 2 * halfFlow) <= 2, "Half output did not halve methane consumption");
                base.checkHighSpeed();
                base.enableWirelessOutput();
                wirelessStart = WirelessNetworkManager.getUserEU(base.tile.getOwnerUuid());
                checkedWireless = true;
                return;
            }
            long wirelessRating = 13_056_000L;
            base.verifyWireless(wirelessRating, wirelessStart);
            base.checkHighSpeed();
            base.checkNoDynamoWireless();
            base.turbine.stopMachine(ShutDownReasonRegistry.NONE);
            base.requireNoFlow();
            Files.writeString(
                output,
                "PASS\n" + normalRun
                    + highSpeedRun
                    + "UEV limited="
                    + rating
                    + " EU/t, "
                    + fullFlow
                    + " L/s\nwireless="
                    + wirelessRating
                    + " EU/t, net gain="
                    + WirelessNetworkManager.getUserEU(base.tile.getOwnerUuid())
                        .subtract(wirelessStart)
                    + " EU\n");
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(output, "FAIL\n" + failure + "\n" + base + "\n" + upgraded + "\n");
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void checkOutput(MinecraftServer server) {
        upgraded.collect();
        if (ticks % 100 == 0) System.out.println("Turbine tick " + ticks + "\n" + base + "\n" + upgraded);
        if (!base.atSpeed() || !upgraded.atSpeed()) return;
        if (normalRun == null) {
            base.verify(4_352_000);
            upgraded.verify(13_056_000);
            require(upgraded.fullSpeedTicks > base.fullSpeedTicks, "Higher tier coils did not shorten startup");
            normalRun = "Normal mode, " + ticks + " ticks\n" + base + "\n" + upgraded + "\n";
            // An empty dedicated world otherwise suspends tile ticks after one minute.
            server.worldServerForDimension(0)
                .resetUpdateEntityTick();
            base.startHighSpeed();
            upgraded.startHighSpeed();
            return;
        }
        base.verify(13_056_000);
        upgraded.verify(39_168_000);
        highSpeedRun = "High speed, " + ticks + " ticks\n" + base + "\n" + upgraded + "\n";
        base.checkHighSpeed();
        upgraded.checkHighSpeed();
        upgraded.checkFailedSettlement();
        upgraded.checkShellAlone();
        base.limitDynamo();
    }

    private static void checkUpgradeMaterials(MegaGasTurbineController machine) {
        var sections = StructureTooltipReader.readStructure(machine)
            .sections();
        require(sections.size() == 2, "Projector should expose both structures");
        var addition = sections.get(1);
        require(
            addition.hatches()
                .size() == 1 && "0-8".equals(
                    addition.hatches()
                        .get(0)
                        .count()),
            "Only the dynamo limit changes after upgrading");
        require(
            addition.blocks()
                .stream()
                .anyMatch(block -> "24-28".equals(block.count())),
            "Four of the 28 rear casings can be replaced by dynamos");
    }

    private static void checkRecipe() {
        var recipes = RecipeMaps.assemblerRecipes.getAllRecipes();
        var recipe = recipes.stream()
            .filter(
                candidate -> Arrays.stream(candidate.mOutputs)
                    .anyMatch(GTNRItemList.MegaGasTurbine::isStackEqual))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Missing controller assembler recipe"));
        require(
            recipe.mEUt == TierEU.RECIPE_IV && recipe.mDuration == 1_200
                && recipe.mInputs.length == 7
                && Arrays.stream(recipe.mInputs)
                    .anyMatch(
                        input -> input.stackSize == 8 && ItemList.GasTurbine.get(1)
                            .isItemEqual(input)),
            "Controller recipe should consume eight gas turbines at IV for 60 seconds");
        var assembly = GregtechItemList.Hatch_Turbine_Rotor.get(1);
        require(
            recipes.stream()
                .anyMatch(
                    candidate -> Arrays.stream(candidate.mOutputs)
                        .anyMatch(output -> output != null && assembly.isItemEqual(output))),
            "Rotor assembly is missing its assembler recipe");
    }

    private static ItemStack rotor(Materials material) {
        return MetaGeneratedTool01.INSTANCE
            .getToolWithStats(IDMetaTool01.TURBINE_HUGE.ID, 1, material, Materials.TungstenSteel, null);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Rig {

        private final World world;
        private final int x, z;
        private final ForgeDirection front;
        private final boolean upgrade;
        private final BaseMetaTileEntity tile;
        private final MegaGasTurbineController turbine;
        private final MTEHatchInput fuel;
        private long supplied;
        private long consumed;
        private final MTEHatchTurbine[] holders = new MTEHatchTurbine[ROTOR_DEPTHS.length];
        private BaseMetaTileEntity supply;
        private long produced, peak, delivered;
        private int fullSpeedTicks;

        Rig(World world, ForgeDirection front, boolean upgrade) {
            this.world = world;
            this.front = front;
            this.upgrade = upgrade;
            x = world.getSpawnPoint().posX + 10 * front.offsetZ;
            z = world.getSpawnPoint().posZ + 22 * front.offsetZ;
            for (int dx = -6; dx <= 6; dx++) {
                for (int dy = -5; dy <= 5; dy++) {
                    for (int depth = -1; depth <= 44; depth++) {
                        world.setBlockToAir(x + dx, Y + dy, z - front.offsetZ * depth);
                    }
                }
            }
            tile = place(0, 0, 0, GTNRItemList.MegaGasTurbine.get(1), front);
            tile.setOwnerName("TurbineQA");
            tile.setOwnerUuid(UUID.randomUUID());
            tile.disableWorking();
            turbine = (MegaGasTurbineController) tile.getMetaTileEntity();
            require(turbine.getOutputLimitPercent() == 100, "New turbine has an output limit");
            turbine.setOutputLimitPercent(Integer.MIN_VALUE);
            require(turbine.getOutputLimitPercent() == 10, "Minimum output limit");
            turbine.setOutputLimitPercent(Integer.MAX_VALUE);
            require(turbine.getOutputLimitPercent() == 100, "Maximum output limit");
            requireNoFlow();
            turbine.construct(new ItemStack(Items.stick, upgrade ? 2 : 1), false);
            place(0, 3, 2, ItemList.Hatch_Muffler_IV.get(1), ForgeDirection.UP);
            place(0, 1, 0, ItemList.Hatch_Maintenance.get(1), front);
            place(1, 1, 0, ItemList.Hatch_Dynamo_UIV.get(1), front);
            fuel = (MTEHatchInput) place(-1, 1, 0, ItemList.Hatch_Input_UEV.get(1), front).getMetaTileEntity();
            for (int i = 0; i < holders.length; i++) {
                var facing = i % 2 == 0 ? front.getOpposite() : front;
                var holder = (BaseMetaTileEntity) world.getTileEntity(x, Y, z - front.offsetZ * ROTOR_DEPTHS[i]);
                require(
                    holder != null && holder.getFrontFacing() == facing,
                    front + " failed to place rotor " + i + " facing " + facing);
                holders[i] = (MTEHatchTurbine) holder.getMetaTileEntity();
            }
            turbine.fixAllIssues();
            checkTier(upgrade);
            require(turbine.getWeakestRotorPercent() == 0, "Empty rotor holders reported durability");
            holders[0].getBaseMetaTileEntity()
                .setFrontFacing(front);
            require(!turbine.checkStructure(true, tile), "A reversed rotor holder formed");
            holders[0].getBaseMetaTileEntity()
                .setFrontFacing(front.getOpposite());
            checkTier(upgrade);
            checkClearanceAndCasing();
            checkCoils(upgrade ? Casings.InfinityCoilBlock : Casings.TriniumCoilBlock);
            require(turbine.getCoilTier() == (upgrade ? 12 : 9), "Incorrect heating coil tier");
            if (!upgrade) checkSingleLitre();
            refillMethane();
            if (upgrade) {
                checkUpgrade();
                supply = place(0, -1, 0, ItemList.Hatch_Input_Bus_IV.get(1), front);
                for (int i = 0; i < holders.length; i++) {
                    supply.setInventorySlotContents(i, rotor(Materials.TungstenSteel));
                }
            } else {
                for (int i = 1; i < holders.length; i++) {
                    require(holders[i].insertTurbine(rotor(Materials.TungstenSteel)), "Rotor rejected");
                }
                require(
                    !turbine.checkProcessing()
                        .wasSuccessful(),
                    "Eleven rotors started the turbine");
                require(holders[0].insertTurbine(rotor(Materials.Steel)), "Steel rotor rejected");
                require(
                    !turbine.checkProcessing()
                        .wasSuccessful(),
                    "Mixed rotor materials started the turbine");
                require(fuel.getFluidAmount() == supplied, "Invalid rotor configuration consumed fuel");
                require(holders[0].insertTurbine(rotor(Materials.TungstenSteel)), "Replacement rotor rejected");
                var weakest = holders[4].getTurbine();
                long durability = MetaGeneratedTool.getToolMaxDamage(weakest);
                MetaGeneratedTool.setToolDamage(weakest, durability / 2);
                require(turbine.getWeakestRotorPercent() == 50, "The weakest rotor was not identified");
                MetaGeneratedTool.setToolDamage(weakest, durability);
                require(turbine.getWeakestRotorPercent() == 0, "Broken rotor reported durability");
                MetaGeneratedTool.setToolDamage(weakest, 0);
                require(turbine.getWeakestRotorPercent() == 100, "New rotors did not report full durability");
            }
            checkTier(upgrade);
            require(
                turbine.getDynamoCapacity() == GTValues.V[VoltageIndex.UIV] * (upgrade ? 2 : 1),
                "Incorrect combined dynamo capacity");
            turbine.fixAllIssues();
            tile.enableWorking();
        }

        private BaseMetaTileEntity place(int dx, int dy, int depth, ItemStack item, ForgeDirection facing) {
            int px = x + dx, py = Y + dy, pz = z - front.offsetZ * depth;
            world.setBlockToAir(px, py, pz);
            world.setBlock(px, py, pz, GregTechAPI.sBlockMachines, 0, 3);
            var placed = (BaseMetaTileEntity) world.getTileEntity(px, py, pz);
            placed.setInitialValuesAsNBT(null, (short) item.getItemDamage());
            placed.setFrontFacing(facing);
            return placed;
        }

        private void checkTier(boolean expectedUpgrade) {
            if (!turbine.checkStructure(true, tile)) {
                var errors = new ArrayList<StructureError>();
                turbine.clearHatches();
                turbine.checkMachine(tile, null, errors);
                throw new AssertionError(
                    front + " failed to form "
                        + errors.stream()
                            .map(StructureError::getDisplayString)
                            .toList());
            }
            require(turbine.isUpgraded() == expectedUpgrade, front + " expected upgrade=" + expectedUpgrade);
        }

        private void checkClearanceAndCasing() {
            int gap = z - front.offsetZ * 11;
            world.setBlock(x + 1, Y, gap, Blocks.stone);
            require(!turbine.checkStructure(true, tile), "Stone between rotor holders did not prevent formation");
            world.setBlockToAir(x + 1, Y, gap);
            checkTier(upgrade);

            int rear = z - front.offsetZ * 41;
            var casing = world.getBlock(x, Y, rear);
            int meta = world.getBlockMetadata(x, Y, rear);
            world.setBlockToAir(x, Y, rear);
            require(!turbine.checkStructure(true, tile), "Machine formed without a main casing");
            world.setBlock(x, Y, rear, casing, meta, 3);
            checkTier(upgrade);
        }

        private void checkCoils(Casings coil) {
            world.setBlock(x, Y + 2, z - front.offsetZ * 10, coil.getBlock(), coil.getBlockMeta(), 3);
            require(!turbine.checkStructure(true, tile), "Mixed heating coils formed");
            for (int depth : new int[] { 10, 12, 13, 15 }) {
                int pz = z - front.offsetZ * depth;
                for (int i = -1; i <= 1; i++) {
                    for (int side : new int[] { -2, 2 }) {
                        world.setBlock(x + side, Y + i, pz, coil.getBlock(), coil.getBlockMeta(), 3);
                        world.setBlock(x + i, Y + side, pz, coil.getBlock(), coil.getBlockMeta(), 3);
                    }
                }
            }
            checkTier(upgrade);
        }

        private void checkUpgrade() {
            var rear = place(0, -5, 44, ItemList.Hatch_Dynamo_UIV.get(1), front.getOpposite());
            checkTier(true);
            require(turbine.mDynamoHatches.size() == 2, "Rear dynamo not connected");
            int px = rear.xCoord + 1, py = rear.yCoord, pz = rear.zCoord;
            var casing = world.getBlock(px, py, pz);
            int meta = world.getBlockMetadata(px, py, pz);
            world.setBlockToAir(px, py, pz);
            checkTier(false);
            require(turbine.mDynamoHatches.size() == 1, "An incomplete shell retained its dynamo");
            world.setBlock(px, py, pz, casing, meta, 3);
            checkTier(true);
            for (int i = 1; i <= 3; i++) place(i, -5, 44, ItemList.Hatch_Dynamo_UIV.get(1), front.getOpposite());
            checkTier(true);
            require(turbine.mDynamoHatches.size() == 5, "Four rear dynamos should connect");
            place(4, -5, 44, ItemList.Hatch_Dynamo_UIV.get(1), front.getOpposite());
            checkTier(false);
            require(turbine.mDynamoHatches.size() == 1, "Five rear dynamos should disable the entire upgrade");
            for (int i = 1; i <= 4; i++) world.setBlock(rear.xCoord + i, py, pz, casing, meta, 3);
            checkTier(true);
        }

        private void checkSingleLitre() {
            var hydrogen = Materials.Hydrogen.getGas(1);
            var recipe = RecipeMaps.gasTurbineFuels.getBackend()
                .findFuel(hydrogen);
            var tool = MetaGeneratedTool01.INSTANCE;
            var small = tool.getToolWithStats(IDMetaTool01.TURBINE_SMALL.ID, 1, Materials.Steel, Materials.Steel, null);
            int efficiency = Math.round(new TurbineStatCalculator(tool, small).getGasEfficiency() * 100);
            if (recipe == null || recipe.mSpecialValue * efficiency >= 2_000) return;
            for (var holder : holders) require(holder.insertTurbine(small.copy()), "Small rotor rejected");
            require(fuel.fill(hydrogen, true) == 1, "Hydrogen input rejected");
            require(
                !turbine.checkProcessing()
                    .wasSuccessful() && fuel.getFluidAmount() == 1,
                "Insufficient hydrogen should not be consumed");
            System.out.println("Hydrogen check passed, 1 L retained at " + efficiency + "% efficiency");
            fuel.drain(1, true);
            for (var holder : holders) holder.setInventorySlotContents(0, null);
        }

        private void refillMethane() {
            int missing = fuel.getCapacity() - fuel.getFluidAmount();
            int filled = fuel.fill(Materials.Methane.getGas(missing), true);
            require(filled == missing && filled > 0, "Methane input rejected");
            supplied += filled;
        }

        void collect() {
            require(fuel.getFluidAmount() > 0, "Turbine ran out of methane");
            long total = supplied - fuel.getFluidAmount();
            if (total > consumed) {
                require(turbine.getGasLitresPerSecond() == total - consumed, "Gas flow did not match the hatch debit");
                require(
                    Materials.Methane.getGas(1)
                        .getFluid()
                        .getName()
                        .equals(turbine.getFuelName()),
                    "Incorrect fuel registry name");
                consumed = total;
            }
            if (fuel.getFluidAmount() < fuel.getCapacity() / 2) refillMethane();
            delivered = 0;
            for (var hatch : turbine.mDynamoHatches) {
                var port = (BaseMetaTileEntity) hatch.getBaseMetaTileEntity();
                delivered += port.getStoredEU();
                port.setStoredEU(0);
            }
            produced += delivered;
            peak = Math.max(peak, delivered);
            if (turbine.getRotorSpeed() == MegaGasTurbineController.MAX_ROTOR_SPEED) fullSpeedTicks++;
        }

        boolean atSpeed() {
            return fullSpeedTicks >= 40;
        }

        void startHighSpeed() {
            peak = 0;
            fullSpeedTicks = 0;
            turbine.setMachineMode(1);
            require(turbine.getRotorSpeed() == 0, "High speed mode kept the old rotor speed");
            requireNoFlow();
        }

        void limitDynamo() {
            peak = 0;
            fullSpeedTicks = 0;
            place(1, 1, 0, ItemList.Hatch_Dynamo_UEV.get(1), front);
            checkTier(false);
        }

        void limitOutput() {
            fullSpeedTicks = 0;
            turbine.setOutputLimitPercent(50);
            require(turbine.getOutputLimitPercent() == 50, "Output limit rejected");
            require(turbine.getRotorSpeed() == MegaGasTurbineController.MAX_ROTOR_SPEED, "Throttling reset the rotor");
            require(turbine.getCurrentOutput() == delivered, "Limit changed a prepaid cycle");
        }

        void enableWirelessOutput() {
            fullSpeedTicks = 0;
            turbine.setOutputLimitPercent(100);
            turbine.setWirelessOutput(true);
            require(turbine.isWirelessOutput(), "Wireless output rejected");
            require(
                turbine.getRotorSpeed() == MegaGasTurbineController.MAX_ROTOR_SPEED,
                "Enabling wireless output reset the rotor");
        }

        void verifyWireless(long rating, BigInteger startBalance) {
            BigInteger gain = WirelessNetworkManager.getUserEU(tile.getOwnerUuid())
                .subtract(startBalance);
            require(
                turbine.mMachine && turbine.isWirelessOutput()
                    && delivered == 0
                    && turbine.getCurrentOutput() == rating
                    && turbine.getRatedOutput() == rating
                    && gain.compareTo(BigInteger.valueOf(rating * 20L)) >= 0,
                "Expected wireless delivery at " + rating + " EU/t, got gain=" + gain + " dynamo=" + delivered);
        }

        void checkNoDynamoWireless() {
            int dx = 1, dy = 1, depth = 0;
            int px = x + dx, py = Y + dy, pz = z - front.offsetZ * depth;
            world.setBlock(
                px,
                py,
                pz,
                Casings.StainlessSteelTurbineCasing.getBlock(),
                Casings.StainlessSteelTurbineCasing.getBlockMeta(),
                3);
            checkTier(false);
            require(turbine.getDynamoCapacity() == 0, "Expected zero dynamo capacity");
            require(
                turbine.checkProcessing()
                    .wasSuccessful(),
                "Wireless mode should run without dynamos");
            turbine.setWirelessOutput(false);
            require(
                !turbine.checkProcessing()
                    .wasSuccessful(),
                "Dynamo mode should fail cleanly without dynamos");
            turbine.setWirelessOutput(true);
        }

        void verify(long rating) {
            long expected = rating * turbine.getOutputLimitPercent() / 100;
            require(
                turbine.mMachine && turbine.isUpgraded() == upgrade
                    && delivered == expected
                    && peak == rating
                    && turbine.getCurrentOutput() == expected
                    && turbine.getRatedOutput() == rating,
                "Expected sustained dynamo delivery of " + expected + " EU/t");
            require(turbine.getFuelEfficiencyPercent() == (upgrade ? 221 : 170), "Fuel efficiency changed");
            require(turbine.getLoadedRotors() == holders.length, "Not all holders received rotors");
            if (supply != null) {
                for (int i = 0; i < supply.getSizeInventory(); i++) {
                    require(supply.getStackInSlot(i) == null, "A spare was copied instead of consumed");
                }
            }
            var methane = RecipeMaps.gasTurbineFuels.getBackend()
                .findFuel(Materials.Methane.getGas(1));
            long perLitre = (long) methane.mSpecialValue * turbine.getFuelEfficiencyPercent();
            long pending = (supplied - fuel.getFluidAmount()) * perLitre - produced * 100;
            // One paid cycle may still be running, plus the unused fraction of the last litre.
            var state = new NBTTagCompound();
            turbine.saveNBTData(state);
            require(
                pending == state.getLong("gasFuelCredit") && pending >= 0 && pending < expected * 20 * 100 + perLitre,
                "Fuel imbalance in hundredths of EU: " + pending);
        }

        void checkHighSpeed() {
            var state = new NBTTagCompound();
            turbine.saveNBTData(state);
            var copy = new BaseMetaTileEntity();
            copy.setWorldObj(world);
            copy.setInitialValuesAsNBT(null, (short) tile.getMetaTileID());
            var restored = (MegaGasTurbineController) copy.getMetaTileEntity();
            restored.loadNBTData(state);
            restored.onPostTick(copy, 1);
            require(
                restored.getMachineMode() == 1 && restored.getRotorSpeed() == turbine.getRotorSpeed()
                    && restored.lEUt == turbine.lEUt,
                "High speed mode and speed did not survive NBT reload");
            var roundTrip = new NBTTagCompound();
            restored.saveNBTData(roundTrip);
            require(
                state.hasKey("gasFuelCredit") && state.getLong("gasFuelCredit") == roundTrip.getLong("gasFuelCredit"),
                "Fuel credit did not survive NBT reload");
            require(restored.getOutputLimitPercent() == turbine.getOutputLimitPercent(), "Lost saved output limit");
            require(restored.isWirelessOutput() == turbine.isWirelessOutput(), "Lost saved wireless output flag");
            state.removeTag("outputLimitPercent");
            state.removeTag("wirelessOutput");
            restored.loadNBTData(state);
            require(restored.getOutputLimitPercent() == 100, "Old save unexpectedly throttled");
            require(!restored.isWirelessOutput(), "Old save unexpectedly enabled wireless output");
        }

        void requireNoFlow() {
            require(
                turbine.getGasLitresPerSecond() == 0 && turbine.getFuelName()
                    .isEmpty(),
                "Stale gas indication");
        }

        void checkFailedSettlement() {
            require(turbine.getGasLitresPerSecond() > 0, "No gas flow before failed settlement");
            turbine.startRecipeProcessing();
            turbine.setCheckRecipeResult(CheckRecipeResultRegistry.NO_FUEL_FOUND);
            turbine.endRecipeProcessing();
            requireNoFlow();
        }

        void checkShellAlone() {
            tile.disableWorking();
            String[][] main = MultiblockStructureLoader.load("mega_gas_turbine");
            for (int layer = 0; layer < main.length; layer++) {
                for (int depth = 0; depth < main[layer].length; depth++) {
                    String row = main[layer][depth];
                    for (int i = 0; i < row.length(); i++) {
                        char part = row.charAt(i);
                        if (part == ' ' || part == '~') continue;
                        world.setBlockToAir(x + 5 - i, Y + 5 - layer, z - depth);
                    }
                }
            }
            require(!turbine.checkStructure(true, tile), "The outer shell formed without the main turbine");
        }

        @Override
        public String toString() {
            return front + " upgraded="
                + turbine.isUpgraded()
                + " formed="
                + turbine.mMachine
                + " result="
                + turbine.getCheckRecipeResult()
                    .getID()
                + " rpm="
                + turbine.getRotorSpeed()
                + " peak="
                + peak
                + " EU/t total="
                + produced
                + " EU methane="
                + (supplied - fuel.getFluidAmount())
                + " L efficiency="
                + turbine.getFuelEfficiencyPercent()
                + "% rotors="
                + turbine.getLoadedRotors();
        }
    }
}
