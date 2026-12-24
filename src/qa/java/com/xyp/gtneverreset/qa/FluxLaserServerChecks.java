package com.xyp.gtneverreset.qa;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityFluxConnector;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.common.misc.WirelessNetworkManager;
import tectech.thing.metaTileEntity.hatch.MTEHatchDynamoTunnel;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/FluxLaserServerChecks.java
@Mod(modid = "fluxlaserqa", name = "Flux laser QA", version = "1", dependencies = "required-after:gtneverreset")
public final class FluxLaserServerChecks {

    private static final long UV = GTValues.V[8];
    private static final long UV_RATE = UV * 16_384;
    private WorldServer world;
    private FakePlayer owner;
    private BaseMetaTileEntity source;
    private TileEntityFluxConnector plug;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (world == null) {
            world = server.worldServerForDimension(0);
            owner = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "FluxTester"));
            source = hatch(1, MetaTileEntityIDs.UV16384AtLaserSourceHatch);
            plug = connector(1, GTNRItemList.FluxPlug);
            require(plug.voltage() == UV && plug.amperage() == 16_384, "UV source placement detection");
            require(plug.hasVisualConnection(ForgeDirection.WEST), "visible front connection");
            require(!TileEntityFluxConnector.suppliesPlugEnergy(source, ForgeDirection.NORTH), "side connection");
            source.setStoredEU(2 * UV_RATE + 7);
            return;
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        require(source.getStoredEU() == UV_RATE + 7, "source debit after one scheduled tick");
        require(plug.lastTransfer() == UV_RATE && plug.stored() == 0, "UV transfer rate");
        require(balance().equals(BigInteger.valueOf(UV_RATE)), "wireless credit after one scheduled tick");
        checkControls();
        long legendaryRate = checkLegendarySource();
        long receiverRate = checkLongLimits();
        Files.writeString(
            Path.of(System.getProperty("gtnr.bench.output"), "result.txt"),
            "PASS\nUV EU/t = " + UV_RATE
                + "\nLegendary EU/t = "
                + legendaryRate
                + "\nUV 64 A hatch input EU/t = "
                + receiverRate
                + "\n");
        server.initiateShutdown();
    }

    private void checkControls() {
        var hatch = hatch(3, MetaTileEntityIDs.UV16384AtLaserSourceHatch);
        var input = connector(3, GTNRItemList.FluxPlug);
        hatch.setStoredEU(UV_RATE);
        BigInteger before = balance();
        input.toggleEnabled();
        input.updateEntity();
        input.toggleEnabled();
        input.toggleConnected();
        input.updateEntity();
        input.toggleConnected();
        input.toggleRedstone();
        input.updateEntity();
        input.toggleRedstone();
        input.configure(UV - 1, 16_384);
        input.updateEntity();
        input.configure(UV, 10);
        hatch.setFrontFacing(ForgeDirection.NORTH);
        input.updateEntity();
        require(
            hatch.getStoredEU() == UV_RATE && balance().equals(before),
            "disabled, disconnected, redstone, voltage and facing gates");
        hatch.setFrontFacing(ForgeDirection.EAST);
        require(input.injectEnergyUnits(ForgeDirection.UP, UV, 3) == 3, "ordinary EU injection");
        input.updateEntity();
        require(hatch.getStoredEU() == UV_RATE - 7 * UV, "shared 10 A limit with ordinary packets");
        require(
            balance().subtract(before)
                .equals(BigInteger.valueOf(10 * UV)),
            "mixed credit");
        input.updateEntity();
        require(hatch.getStoredEU() == UV_RATE - 7 * UV, "same-tick budget survives settlement");

        var limited = hatch(5, MetaTileEntityIDs.UV16384AtLaserSourceHatch);
        var receiver = connector(5, GTNRItemList.FluxPlug);
        ((MTEHatchDynamoTunnel) limited.getMetaTileEntity()).setAmperes(4);
        limited.setStoredEU(9 * UV + 7);
        receiver.updateEntity();
        require(limited.getStoredEU() == 5 * UV + 7 && receiver.lastTransfer() == 4 * UV, "live hatch limit");
        var ordinary = hatch(7, MetaTileEntityIDs.UV64ADynamoHatch);
        var ordinaryPlug = connector(7, GTNRItemList.FluxPlug);
        ordinary.setStoredEU(2 * UV);
        ordinaryPlug.updateEntity();
        require(ordinary.getStoredEU() == 2 * UV && ordinaryPlug.amperage() == 1, "ordinary dynamo stays push-only");
    }

    private long checkLegendarySource() {
        var legendary = hatch(9, MetaTileEntityIDs.LegendaryLaserSourceHatch);
        var input = connector(9, GTNRItemList.FluxPlug);
        var laser = (MTEHatchDynamoTunnel) legendary.getMetaTileEntity();
        long rate = Math.multiplyExact(laser.maxEUOutput(), laser.maxAmperesOut());
        require(input.amperage() > 1_048_576 && input.amperage() == laser.maxAmperesOut(), "legendary amperage");
        BigInteger before = balance();
        legendary.setStoredEU(rate + 1);
        input.updateEntity();
        require(legendary.getStoredEU() == 1 && input.lastTransfer() == rate, "legendary debit");
        require(
            balance().subtract(before)
                .equals(BigInteger.valueOf(rate)),
            "legendary credit");
        return rate;
    }

    private long checkLongLimits() {
        var input = connector(11, GTNRItemList.FluxPlug);
        input.configure(Long.MAX_VALUE, Long.MAX_VALUE);
        var tag = new NBTTagCompound();
        input.writeToNBT(tag);
        input.readFromNBT(tag);
        require(input.voltage() == Long.MAX_VALUE && input.amperage() == Long.MAX_VALUE, "long settings round trip");
        BigInteger before = balance();
        require(input.injectEnergyUnits(ForgeDirection.UP, Long.MAX_VALUE, 2) == 1, "one maximum packet");
        require(input.injectEnergyUnits(ForgeDirection.UP, 1, 1) == 0, "no overflow beyond maximum");
        input.updateEntity();
        require(
            balance().subtract(before)
                .equals(BigInteger.valueOf(Long.MAX_VALUE)),
            "maximum credit");
        var point = connector(13, GTNRItemList.FluxPoint);
        point.configure(Long.MAX_VALUE, Long.MAX_VALUE);
        before = balance();
        point.updateEntity();
        require(point.voltage() == Long.MAX_VALUE && point.amperage() == Long.MAX_VALUE, "point settings");
        require(
            point.stored() == 0 && point.lastTransfer() == 0 && balance().equals(before),
            "unused point reservation returned");

        var sink = hatch(15, MetaTileEntityIDs.UV64AEnergyHatch);
        var output = connector(15, GTNRItemList.FluxPoint);
        for (int tick = 0; tick < 25 && !sink.inputEnergyFrom(ForgeDirection.EAST); tick++) sink.updateEntity();
        output.configure(UV, Long.MAX_VALUE);
        before = balance();
        output.updateEntity();
        // GT's 64 A hatch allows a 25% input margin above its working current.
        long accepted = sink.getInputAmperage() * UV;
        require(accepted > 0 && sink.getStoredEU() == accepted && output.lastTransfer() == accepted, "receiver limit");
        require(
            before.subtract(balance())
                .equals(BigInteger.valueOf(accepted)),
            "only accepted packets charged");
        return sink.getStoredEU();
    }

    private BaseMetaTileEntity hatch(int z, MetaTileEntityIDs type) {
        world.setBlockToAir(1, 100, z);
        world.setBlock(1, 100, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(1, 100, z);
        tile.setInitialValuesAsNBT(null, (short) type.ID);
        tile.setFrontFacing(ForgeDirection.EAST);
        tile.updateEntity();
        return tile;
    }

    private TileEntityFluxConnector connector(int z, GTNRItemList item) {
        world.setBlockToAir(2, 100, z);
        Block block = Block.getBlockFromItem(item.getItem());
        world.setBlock(2, 100, z, block, 0, 3);
        block.onBlockPlacedBy(world, 2, 100, z, owner, item.get(1));
        return (TileEntityFluxConnector) world.getTileEntity(2, 100, z);
    }

    private BigInteger balance() {
        return WirelessNetworkManager.getUserEU(owner.getUniqueID());
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
