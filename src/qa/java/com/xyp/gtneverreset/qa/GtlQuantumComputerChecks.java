package com.xyp.gtneverreset.qa;

import java.io.File;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.machine.multiblock.GtlQuantumComputerController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.common.WirelessComputationPacket;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import gtPlusPlus.core.fluids.GTPPFluids;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;
import tectech.thing.metaTileEntity.hatch.MTEHatchEnergyMulti;
import tectech.thing.metaTileEntity.hatch.MTEHatchWirelessComputationInput;
import tectech.thing.metaTileEntity.hatch.MTEHatchWirelessComputationOutput;
import tectech.thing.metaTileEntity.multi.MTEResearchStation;

@Mod(
    modid = "gtlquantumcomputerqa",
    name = "GTL Quantum Computer QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class GtlQuantumComputerChecks {

    private static final String SCREENSHOT = "gtl-quantum-computer.png";
    private static final String STRUCTURE_SCREENSHOT = "gtl-quantum-computer-structure.png";
    private static final int[] ORIGIN = { 0, 82, 0 };
    private static final int COOLANT_SUPPLY = 384_000;
    private static final int FUNDED_TICKS = 90;
    private static final int CIRCUIT = 1;
    private static final int CUPRONICKEL_HEAT = 1_801;
    private static final int ETERNAL_HEAT = 13_501;
    private static final int MIN_CW = 1_024;
    private static final long MIN_ENERGY = 122_880L;
    private static final long MAX_ENERGY = 8_246_337_208_320L;
    private static final ForgeDirection FRONT = ForgeDirection.NORTH;

    private final StringBuilder report = new StringBuilder();
    private BaseMetaTileEntity controllerTile, stationEnergy, stationOutput;
    private GtlQuantumComputerController computer;
    private MTEResearchStation researchStation;
    private MTEHatchInput coolant;
    private MTEHatchDataInput receiver;
    private MTEHatchWirelessComputationOutput wirelessOutput;
    private MTEHatchWirelessComputationInput wirelessReceiver, outsideReceiver;
    private UUID owner, broadcastOwner;
    private long wirelessComputationDownloaded;
    private boolean fullWirelessPacket, outsideWirelessPacket, auditWireless;
    private BigInteger initialEnergy;
    private OperatingPoint operatingPoint;
    private int stage, stageTicks, menuTicks, frames, structureFrames;
    private boolean launched, fullPacketReceived;
    private volatile boolean ready, finished;
    private volatile boolean awaitingStructureScreenshot, structureCaptured;
    private volatile Throwable failure;
    private volatile Object cofhLoginListener;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.gtl.quantum.computer.qa")) {
            FMLCommonHandler.instance()
                .bus()
                .register(this);
        }
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished
            || ready
            || failure != null
            || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        try {
            if (controllerTile == null) {
                prepare(player);
                return;
            }
            stationEnergy.setStoredEU(((MTEHatchEnergyMulti) stationEnergy.getMetaTileEntity()).maxEUStore());
            if (receiver.q != null && receiver.q.getContent() == operatingPoint.computation()) {
                fullPacketReceived = true;
            }
            observeWirelessOutput();
            int observationTicks = switch (stage) {
                case 0 -> 120;
                case 5 -> FUNDED_TICKS + 75;
                case 14 -> 90;
                default -> 45;
            };
            if (++stageTicks >= observationTicks) {
                advance(player);
                stage++;
                stageTicks = 0;
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void advance(EntityPlayerMP player) {
        switch (stage) {
            case 0 -> {
                require(
                    computer.checkStructure(true, controllerTile),
                    "The full GTL computer forms with its wired output, coolant and maintenance hatches");
                verifyBeaconVariants(player.worldObj);
                verifyStructureHatchLimits(player.worldObj);
                require(
                    researchStation.checkStructure(true, researchStation.getBaseMetaTileEntity()),
                    "TecTech research station forms at the connected receiver");
                initialEnergy = operatingPoint.energy()
                    .multiply(BigInteger.valueOf(FUNDED_TICKS));
                coolant.setFillableStack(new FluidStack(GTPPFluids.Cryotheum, COOLANT_SUPPLY));
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
                controllerTile.enableWorking();
            }
            case 1 -> {
                requireIdle("Missing circuit prevents withdrawal, coolant consumption and output", COOLANT_SUPPLY);
                installCircuit(9);
            }
            case 2 -> {
                requireIdle("Circuit 9 prevents withdrawal, coolant consumption and output", COOLANT_SUPPLY);
                installCircuit(CIRCUIT);
                coolant.setFillableStack(new FluidStack(FluidRegistry.WATER, COOLANT_SUPPLY));
            }
            case 3 -> {
                requireIdle("Water does not substitute for Gelid Cryotheum", COOLANT_SUPPLY);
                initialEnergy = operatingPoint.energy()
                    .subtract(BigInteger.ONE);
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
                coolant.setFillableStack(new FluidStack(GTPPFluids.Cryotheum, COOLANT_SUPPLY));
            }
            case 4 -> {
                requireIdle("A one-EU shortfall does not consume coolant or publish output", COOLANT_SUPPLY);
                initialEnergy = operatingPoint.energy()
                    .multiply(BigInteger.valueOf(FUNDED_TICKS));
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
                researchStation.getBaseMetaTileEntity()
                    .enableWorking();
            }
            case 5 -> {
                int expected = (int) ((operatingPoint.cw() * (long) FUNDED_TICKS + 999_999) / 1_000_000);
                require(
                    WirelessNetworkManager.getUserEU(owner)
                        .signum() == 0,
                    "The machine withdraws exactly the funded " + FUNDED_TICKS + " ticks of wireless EU");
                require(
                    tankAmount() == COOLANT_SUPPLY - expected,
                    "Fractional coolant usage totals " + expected + " L");
                var saved = new NBTTagCompound();
                computer.saveNBTData(saved);
                require(
                    saved.getInteger("coolantCredit")
                        == expected * 1_000_000L - operatingPoint.cw() * (long) FUNDED_TICKS,
                    "Unspent fractional coolant credit is persisted");
                require(
                    fullPacketReceived && operatingPoint.computation() > Integer.MAX_VALUE,
                    "The painted TecTech receiver gets the full " + operatingPoint.computation() + " computation");
                require(
                    receiver.q == null && !controllerTile.isActive(),
                    "Output expires and the machine becomes inactive after energy runs out");
                ItemStack dataStick = stationOutput.getStackInSlot(0);
                require(
                    AssemblyLineUtils.findALRecipeFromDataStick(dataStick)
                        .stream()
                        .anyMatch(
                            recipe -> GTNRItemList.GtlQuantumComputer.get(1)
                                .isItemEqual(recipe.mOutput)),
                    "The connected research station issues an assembly-line data stick for this computer");
                require(
                    controllerTile.getStackInSlot(computer.getControllerSlotIndex()).stackSize == 1,
                    "The integrated circuit remains installed");
                coolant.setFillableStack(null);
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
            }
            case 6 -> {
                requireIdle("An empty coolant input prevents withdrawal and output", 0);
                fullPacketReceived = false;
                coolant.setFillableStack(new FluidStack(GTPPFluids.Cryotheum, COOLANT_SUPPLY));
                WirelessNetworkManager.setUserEU(owner, initialEnergy.multiply(BigInteger.TEN));
            }
            case 7 -> {
                require(
                    fullPacketReceived && controllerTile.isActive(),
                    "Refilling coolant restores full wired output");
                prepareWirelessHatches(player.worldObj);
            }
            case 8 -> {
                require(
                    computer.checkStructure(true, controllerTile),
                    "The GTL computer forms with the native wireless output hatch");
                verifyMixedOutputLimit(player.worldObj);
                coolant.setFillableStack(new FluidStack(GTPPFluids.Cryotheum, COOLANT_SUPPLY));
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
                controllerTile.enableWorking();
            }
            case 9 -> {
                requireIdle("An ownerless wireless output cannot consume EU or coolant", COOLANT_SUPPLY);
                require(
                    !fullWirelessPacket && !outsideWirelessPacket,
                    "An ownerless wireless output publishes no data");
                wirelessOutput.getBaseMetaTileEntity()
                    .setOwnerUuid(broadcastOwner);
            }
            case 10 -> {
                require(
                    fullWirelessPacket,
                    "A native wireless input owned by a teammate receives the full per-tick computation");
                require(
                    !outsideWirelessPacket && receiver.q == null,
                    "The controller owner's separate team and the wired receiver get none of the wireless data");
                auditWireless = true;
                wirelessReceiver.setRequiredComputation(0);
                wirelessReceiver.setContents(null);
                initialEnergy = operatingPoint.energy()
                    .subtract(BigInteger.ONE);
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
            }
            case 11 -> {
                // At most the last paid tick can remain in the native double buffer.
                require(
                    WirelessNetworkManager.getUserEU(owner)
                        .equals(initialEnergy) && !controllerTile.isActive()
                        && wirelessComputationDownloaded <= operatingPoint.computation(),
                    "A wireless output with a one-EU shortfall publishes no excess data");
                wirelessComputationDownloaded = 0;
                WirelessNetworkManager.setUserEU(owner, operatingPoint.energy());
            }
            case 12 -> {
                require(
                    WirelessNetworkManager.getUserEU(owner)
                        .signum() == 0 && !controllerTile.isActive()
                        && wirelessComputationDownloaded == operatingPoint.computation()
                        && wirelessOutput.q == null,
                    "Exactly one paid tick reaches the native GTNH wireless network with no repeats");
                require(
                    WirelessComputationPacket.getPacketByUserId(broadcastOwner).wirelessEnabled,
                    "The team network stays enabled when this producer runs out of EU");
                wirelessComputationDownloaded = 0;
                coolant.setFillableStack(null);
                initialEnergy = operatingPoint.energy()
                    .multiply(BigInteger.valueOf(FUNDED_TICKS));
                WirelessNetworkManager.setUserEU(owner, initialEnergy);
            }
            case 13 -> {
                requireIdle("An empty coolant input spends no EU with the wireless output installed", 0);
                require(wirelessComputationDownloaded == 0, "An empty coolant input publishes no wireless computation");
                auditWireless = false;
                coolant.setFillableStack(new FluidStack(GTPPFluids.Cryotheum, COOLANT_SUPPLY));
                WirelessNetworkManager.setUserEU(owner, initialEnergy.multiply(BigInteger.TEN));
                wirelessReceiver.setRequiredComputation(operatingPoint.computation());
                player.playerNetServerHandler.setPlayerLocation(132, 193, -128, 45, 23);
                awaitingStructureScreenshot = true;
            }
            case 14 -> {
                require(structureCaptured, "The full GTL structure was captured in the running client");
                player.playerNetServerHandler.setPlayerLocation(2.5, ORIGIN[1] + 2.5, -3.5, 32, 22);
            }
            case 15 -> {
                require(controllerTile.isActive(), "The GTL computer keeps running through structure capture");
                computer.onRightclick(controllerTile, player, FRONT, 0.5F, 0.5F, 0.5F);
                ready = true;
            }
            default -> throw new IllegalStateException("unexpected test stage " + stage);
        }
    }

    private void prepare(EntityPlayerMP player) throws ReflectiveOperationException {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        owner = player.getUniqueID();
        WirelessNetworkManager.strongCheckOrAddUser(owner);
        verifyOperatingPoints();
        operatingPoint = expectedOperatingPoint(CUPRONICKEL_HEAT, CIRCUIT);
        var world = player.worldObj;
        var shape = MultiblockStructureLoader.load("gtl_quantum_computer");
        long occupied = Arrays.stream(shape)
            .flatMap(Arrays::stream)
            .mapToLong(
                row -> row.chars()
                    .filter(symbol -> symbol != ' ')
                    .count())
            .sum();
        require(
            occupied == 7_875 && shape.length == 74
                && shape[0].length == 149
                && shape[0][0].length() == 149
                && shape[67][68].charAt(74) == '~',
            "The imported GTL structure is 149 by 74 by 149 with the original anchor");
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(2.5, ORIGIN[1] + 2.5, -3.5, 32, 22);
        world.setWorldTime(6_000);
        for (int chunkX = -5; chunkX <= 5; chunkX++) {
            for (int chunkZ = -5; chunkZ <= 5; chunkZ++) world.getChunkFromChunkCoords(chunkX, chunkZ);
        }
        controllerTile = place(world, ORIGIN, GTNRItemList.GtlQuantumComputer.get(1), FRONT);
        controllerTile.setOwnerName(player.getCommandSenderName());
        controllerTile.setOwnerUuid(owner);
        controllerTile.disableWorking();
        computer = (GtlQuantumComputerController) controllerTile.getMetaTileEntity();
        computer.construct(new ItemStack(Items.stick), false);
        computer.fixAllIssues();
        var facing = computer.getExtendedFacing();
        var outputPosition = position(facing, ORIGIN, -6, 0, 6);
        var output = place(world, outputPosition, CustomItemList.dataOut_Hatch.get(1), ForgeDirection.EAST);
        output.setColorization((byte) 4);
        coolant = (MTEHatchInput) place(world, position(facing, ORIGIN, 1, 0, 1), ItemList.Hatch_Input_UV.get(1), FRONT)
            .getMetaTileEntity();
        place(world, position(facing, ORIGIN, 0, 1, 1), ItemList.Hatch_Maintenance.get(1), FRONT);
        prepareResearchStation(world, outputPosition);
    }

    private void verifyBeaconVariants(World world) {
        var beacon = GameRegistry.findBlock(Mods.EtFuturumRequiem.ID, "beacon");
        var beaconPosition = position(computer.getExtendedFacing(), ORIGIN, 0, -47, 6);
        int x = beaconPosition[0], y = beaconPosition[1], z = beaconPosition[2];
        require(
            beacon != null && world.getBlock(x, y, z) == beacon,
            "Creative construction uses the Et Futurum beacon");

        // Suppress block update notifications so Et Futurum does not replace the vanilla beacon.
        world.setBlock(x, y, z, Blocks.beacon, 0, 0);
        require(
            world.getBlock(x, y, z) == Blocks.beacon && computer.checkStructure(true, controllerTile),
            "The computer also forms with a vanilla beacon");

        world.setBlock(x, y, z, Blocks.stone, 0, 3);
        require(!computer.checkStructure(true, controllerTile), "Stone cannot replace the beacon");
        world.setBlock(x, y, z, beacon, 0, 3);
        require(computer.checkStructure(true, controllerTile), "The Et Futurum beacon restores formation");
    }

    private void verifyStructureHatchLimits(World world) {
        var facing = computer.getExtendedFacing();
        var spare = position(facing, ORIGIN, -1, 0, 1);
        place(world, spare, ItemList.Hatch_Input_UV.get(1), FRONT);
        require(!computer.checkStructure(true, controllerTile), "A second fluid input prevents formation");
        var casing = Casings.HighPowerCasing;
        world.setBlock(spare[0], spare[1], spare[2], casing.getBlock(), casing.getBlockMeta(), 3);

        var maintenance = position(facing, ORIGIN, 0, 1, 1);
        world.setBlock(maintenance[0], maintenance[1], maintenance[2], casing.getBlock(), casing.getBlockMeta(), 3);
        require(!computer.checkStructure(true, controllerTile), "The maintenance hatch is required");
        place(world, maintenance, ItemList.Hatch_Maintenance.get(1), FRONT);
        require(computer.checkStructure(true, controllerTile), "The correct hatch arrangement restores formation");
    }

    private void prepareResearchStation(World world, int[] outputPosition) {
        var outputFacing = ForgeDirection.EAST;
        var facing = ExtendedFacing.of(outputFacing);
        ItemStack expectedOutput = GTNRItemList.GtlQuantumComputer.get(1);
        TecTechRecipeMaps.TTResearchStationALRecipe recipe = TecTechRecipeMaps.researchableALRecipeList.stream()
            .filter(candidate -> expectedOutput.isItemEqual(candidate.mOutput))
            .findFirst()
            .orElseThrow();
        require(
            CustomItemList.rack_Hatch.get(1)
                .isItemEqual(recipe.mResearchItem)
                && TecTechRecipeMaps.researchableALRecipeList.stream()
                    .filter(candidate -> GTUtility.areStacksEqual(candidate.mResearchItem, recipe.mResearchItem, true))
                    .count() == 1,
            "The Computer Rack uniquely unlocks the GTL computer at the research station");
        var infinity = GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 1);
        require(
            AssemblyLineUtils.findALRecipeByOutput(expectedOutput)
                .stream()
                .anyMatch(
                    assembly -> assembly.mEUt == TierEU.RECIPE_UHV && Arrays.stream(assembly.mInputs)
                        .anyMatch(input -> infinity.isItemEqual(input))
                        && Arrays.stream(assembly.mInputs)
                            .anyMatch(CustomItemList.Machine_Multi_Computer.get(1)::isItemEqual)
                        && Arrays.stream(assembly.mFluidInputs)
                            .anyMatch(fluid -> fluid.getFluid() == GTPPFluids.Cryotheum)),
            "The assembly line requires UHV, Infinity, the previous TecTech computer and Cryotheum");

        int[] receiverPosition = { outputPosition[0] + outputFacing.offsetX, outputPosition[1], outputPosition[2] };
        var researchOrigin = position(facing, receiverPosition, 0, 0, -2);
        var tile = place(world, researchOrigin, CustomItemList.Machine_Multi_Research.get(1), outputFacing);
        tile.disableWorking();
        researchStation = (MTEResearchStation) tile.getMetaTileEntity();
        researchStation.fixAllIssues();
        researchStation.construct(new ItemStack(Items.stick), false);

        var input = place(world, receiverPosition, CustomItemList.dataIn_Hatch.get(1), outputFacing.getOpposite());
        input.setColorization((byte) 4);
        receiver = (MTEHatchDataInput) input.getMetaTileEntity();
        stationEnergy = place(
            world,
            position(facing, researchOrigin, -1, -1, 2),
            CustomItemList.eM_energyMulti16_UV.get(1),
            outputFacing);
        stationOutput = place(
            world,
            position(facing, researchOrigin, 1, -1, 2),
            ItemList.Hatch_Output_Bus_UV.get(1),
            outputFacing);
        place(world, position(facing, researchOrigin, -1, 0, 2), ItemList.Hatch_Maintenance.get(1), outputFacing);
        var holder = place(
            world,
            position(facing, researchOrigin, 0, 0, -3),
            CustomItemList.holder_Hatch.get(1),
            outputFacing);
        holder.setInventorySlotContents(0, recipe.mResearchItem.copy());
        tile.setInventorySlotContents(researchStation.getControllerSlotIndex(), ItemList.Tool_DataStick.get(1));
    }

    private void prepareWirelessHatches(World world) {
        controllerTile.disableWorking();
        var outputPosition = position(computer.getExtendedFacing(), ORIGIN, -6, 0, 6);
        var output = place(world, outputPosition, CustomItemList.dataOut_Wireless_Hatch.get(1), ForgeDirection.EAST);
        output.setOwnerUuid(GTUtility.defaultUuid);
        wirelessOutput = (MTEHatchWirelessComputationOutput) output.getMetaTileEntity();

        broadcastOwner = UUID.randomUUID();
        UUID teamMember = UUID.randomUUID();
        SpaceProjectManager.checkOrCreateTeam(broadcastOwner);
        SpaceProjectManager.putInTeam(teamMember, broadcastOwner);
        wirelessReceiver = placeWirelessReceiver(world, 18, teamMember);
        outsideReceiver = placeWirelessReceiver(world, 24, owner);
        WirelessComputationPacket.enableWirelessNetWork(outsideReceiver.getBaseMetaTileEntity());
    }

    private MTEHatchWirelessComputationInput placeWirelessReceiver(World world, int x, UUID receiverOwner) {
        var tile = place(world, new int[] { x, ORIGIN[1], 6 }, CustomItemList.dataIn_Wireless_Hatch.get(1), FRONT);
        tile.setOwnerUuid(receiverOwner);
        var hatch = (MTEHatchWirelessComputationInput) tile.getMetaTileEntity();
        hatch.setRequiredComputation(operatingPoint.computation());
        return hatch;
    }

    private void verifyMixedOutputLimit(World world) {
        var spare = position(computer.getExtendedFacing(), ORIGIN, -1, 0, 1);
        place(world, spare, CustomItemList.dataOut_Hatch.get(1), FRONT);
        require(
            !computer.checkStructure(true, controllerTile),
            "One wired and one wireless output together prevent formation");
        var casing = Casings.HighPowerCasing;
        world.setBlock(spare[0], spare[1], spare[2], casing.getBlock(), casing.getBlockMeta(), 3);
        require(computer.checkStructure(true, controllerTile), "Removing the extra wired output restores formation");
    }

    private void observeWirelessOutput() {
        if (wirelessReceiver == null) return;
        if (wirelessReceiver.q != null && wirelessReceiver.q.getContent() == operatingPoint.computation()) {
            fullWirelessPacket = true;
        }
        if (outsideReceiver.q != null) outsideWirelessPacket = true;
        if (auditWireless) {
            wirelessComputationDownloaded += WirelessComputationPacket.downloadData(
                broadcastOwner,
                Long.MAX_VALUE,
                MinecraftServer.getServer()
                    .getTickCounter());
        }
    }

    private void verifyOperatingPoints() throws ReflectiveOperationException {
        Class<?>[] settings = { int.class, int.class };
        OperatingPoint minimum = point(invokeStatic("fromComputation", new Class<?>[] { int.class }, MIN_CW));
        OperatingPoint maximum = point(invokeStatic("fromSettings", settings, ETERNAL_HEAT, 8));
        require(
            minimum.cw() == MIN_CW && minimum.energy()
                .equals(BigInteger.valueOf(MIN_ENERGY)),
            "The lower energy endpoint is exactly 122,880 EU/t at 1,024 CW/t");
        require(
            maximum.cw() == Integer.MAX_VALUE && maximum.energy()
                .equals(BigInteger.valueOf(MAX_ENERGY)),
            "The upper energy endpoint is exactly 8,246,337,208,320 EU/t at 2,147,483,647 CW/t");
        require(maximum.computation() == 16L * Integer.MAX_VALUE, "Maximum TecTech computation preserves all 64 bits");

        for (int temperature : new int[] { CUPRONICKEL_HEAT, 7_201, ETERNAL_HEAT }) {
            for (int circuit : new int[] { 1, 4, 8 }) {
                OperatingPoint actual = point(invokeStatic("fromSettings", settings, temperature, circuit));
                require(
                    actual.equals(expectedOperatingPoint(temperature, circuit)),
                    "Both formulas match at " + temperature + " K and circuit " + circuit);
            }
        }
        require(
            point(invokeStatic("fromSettings", settings, CUPRONICKEL_HEAT, 1))
                .equals(new OperatingPoint(277_453_122, 4_439_249_952L, BigInteger.valueOf(1_260_932))),
            "Cupronickel and circuit 1 produce 277,453,122 CW/t at 1,260,932 EU/t");
    }

    private static OperatingPoint expectedOperatingPoint(int temperature, int circuit) {
        long cwRange = (long) Integer.MAX_VALUE - MIN_CW;
        double coilShare = temperature / (double) ETERNAL_HEAT;
        double circuitShare = circuit / 8.0;
        int cw = MIN_CW + (int) Math.floor(cwRange * (coilShare + circuitShare) / 2);
        double position = (cw - MIN_CW) / (double) cwRange;
        double energyRatio = MAX_ENERGY / (double) MIN_ENERGY;
        long eut = (long) Math.ceil(MIN_ENERGY * Math.pow(energyRatio, position));
        return new OperatingPoint(cw, 16L * cw, BigInteger.valueOf(eut));
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        var mc = Minecraft.getMinecraft();
        try {
            if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
                launched = true;
                if (Loader.isModLoaded("CoFHCore")) {
                    // Avoid concurrent CoFH ore dictionary rebuilds on the two sides of the integrated login.
                    cofhLoginListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhLoginListener);
                }
                mc.launchIntegratedServer(
                    "gtl-quantum-computer-qa-" + System.currentTimeMillis(),
                    "GTL Quantum Computer QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (failure != null) throw failure;
            if (awaitingStructureScreenshot && !structureCaptured) structureFrames++;
            if (ready && ++frames > 240) throw new AssertionError("The controller GUI did not open");
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        var mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || finished) return;
        if (awaitingStructureScreenshot && !structureCaptured && structureFrames >= 30) {
            try {
                ScreenShotHelper.saveScreenshot(
                    new File("."),
                    STRUCTURE_SCREENSHOT,
                    mc.displayWidth,
                    mc.displayHeight,
                    mc.getFramebuffer());
                structureCaptured = Files.isRegularFile(Path.of("screenshots", STRUCTURE_SCREENSHOT));
            } catch (Throwable error) {
                finish(error);
            }
        }
        if (!ready || finished || frames < 15 || !(mc.currentScreen instanceof GuiContainer)) return;
        try {
            ScreenShotHelper
                .saveScreenshot(new File("."), SCREENSHOT, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(Files.isRegularFile(Path.of("screenshots", SCREENSHOT)), "The running computer GUI was captured");
            finish(null);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void requireIdle(String message, int remainingCoolant) {
        require(
            WirelessNetworkManager.getUserEU(owner)
                .equals(initialEnergy) && tankAmount() == remainingCoolant
                && receiver.q == null
                && !controllerTile.isActive(),
            message);
    }

    private void installCircuit(int circuit) {
        controllerTile.setInventorySlotContents(
            computer.getControllerSlotIndex(),
            GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(circuit)));
    }

    private int tankAmount() {
        var stored = coolant.getFluid();
        return stored == null ? 0 : stored.amount;
    }

    private static int[] position(ExtendedFacing facing, int[] origin, int x, int y, int z) {
        int[] position = new int[3];
        facing.getWorldOffset(new int[] { x, y, z }, position);
        for (int i = 0; i < position.length; i++) position[i] += origin[i];
        return position;
    }

    private static BaseMetaTileEntity place(World world, int[] position, ItemStack stack, ForgeDirection facing) {
        int x = position[0], y = position[1], z = position[2];
        world.setBlockToAir(x, y, z);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(facing);
        return tile;
    }

    private static Object invokeStatic(String name, Class<?>[] parameterTypes, Object... args)
        throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.xyp.gtneverreset.common.machine.multiblock.QuantumResearchOperatingPoint");
        Method method = type.getDeclaredMethod(name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(null, args);
    }

    private static OperatingPoint point(Object record) throws ReflectiveOperationException {
        Method cw = record.getClass()
            .getDeclaredMethod("cwPerTick");
        Method computation = record.getClass()
            .getDeclaredMethod("computationPerTick");
        Method energy = record.getClass()
            .getDeclaredMethod("energyPerTick");
        cw.setAccessible(true);
        computation.setAccessible(true);
        energy.setAccessible(true);
        return new OperatingPoint(
            (int) cw.invoke(record),
            (long) computation.invoke(record),
            (BigInteger) energy.invoke(record));
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append(message)
            .append('\n');
    }

    private void finish(Throwable error) {
        finished = true;
        try {
            if (error != null) {
                error.printStackTrace();
                report.append(error)
                    .append('\n');
            }
            Files.writeString(Path.of("report.txt"), report);
            Files.writeString(Path.of("result.txt"), error == null ? "PASS\n" : "FAIL\n");
        } catch (Exception writeFailure) {
            writeFailure.printStackTrace();
        }
        Minecraft.getMinecraft()
            .shutdown();
    }

    private record OperatingPoint(int cw, long computation, BigInteger energy) {}
}
