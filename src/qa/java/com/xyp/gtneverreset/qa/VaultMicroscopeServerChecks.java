package com.xyp.gtneverreset.qa;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.research.ScanResult;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.lib.research.ScanManager;

@Mod(
    modid = "gtnrvaultmicroscopeserverqa",
    name = "Vault microscope dedicated server QA",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:thaumicenergistics")
public final class VaultMicroscopeServerChecks {

    private static final int Y = 80;
    private static final long LARGE_COUNT = 3_000_000_000L;
    private static final int MIND_AMOUNT = 4;
    private final Item samples = new Item().setHasSubtypes(true);

    @Mod.EventHandler
    public void register(FMLPreInitializationEvent event) {
        GameRegistry.registerItem(samples, "samples");
        ThaumcraftApi.registerObjectTag(sample(0), new AspectList().add(Aspect.MIND, MIND_AMOUNT));
        ThaumcraftApi.registerObjectTag(sample(1), new AspectList().add(Aspect.CRAFT, 3));
        ThaumcraftApi.registerObjectTag(sample(2), new AspectList().add(Aspect.ELDRITCH, 3));
    }

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        MinecraftServer server = MinecraftServer.getServer();
        Path result = Path.of(System.getProperty("gtnr.projector.server.result"));
        try {
            verifyScans(server, server.worldServerForDimension(0));
            Files.writeString(result, "PASS\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            throw new AssertionError("vault microscope dedicated-server regression", failure);
        } finally {
            server.initiateShutdown();
        }
    }

    private void verifyScans(MinecraftServer server, WorldServer world) throws Exception {
        EntityPlayerMP owner = player(server, world, "VaultMicroscopeOwner");
        EntityPlayerMP visitor = player(server, world, "VaultMicroscopeVisitor");
        String ownerName = owner.getCommandSenderName();
        var knowledge = Thaumcraft.proxy.getPlayerKnowledge();
        require(!knowledge.hasDiscoveredParentAspects(ownerName, Aspect.MIND), "fixture must lack MIND prerequisites");
        require(!ScanManager.completeScan(owner, result(0), "@"), "ordinary scan should require known components");

        var spawn = world.getSpawnPoint();
        int x = spawn.posX + 4;
        int z = spawn.posZ + 4;
        var controllerTile = place(world, owner, GTNRItemList.SingularityDataHub.get(1), x, z);
        var portTile = place(world, owner, GTNRItemList.VaultPortHatch.get(1), x + 3, z);
        var vault = (SingularityDataHub) controllerTile.getMetaTileEntity();
        var port = (VaultPortHatch) portTile.getMetaTileEntity();
        vault.locked = false;
        ItemStack variant = sample(0);
        var tag = new NBTTagCompound();
        tag.setBoolean("vaultQaVariant", true);
        variant.setTagCompound(tag);
        require(
            vault.injectItems(
                AEItemStack.create(sample(0))
                    .setStackSize(LARGE_COUNT),
                true) == LARGE_COUNT,
            "seed vault bulk sample");
        require(vault.injectItems(variant, true) == 1, "seed a second NBT variant for the same scan entry");
        require(vault.injectItems(sample(1), true) == 1, "seed distinct sample");

        Item microscope = GameRegistry.findItem("thaumicenergistics", "cell.microscope");
        require(microscope != null, "Thaumic Energistics microscope registration is missing");
        holdScan(world, owner, microscope, x, z, false);
        require(ScanManager.isValidScanTarget(owner, result(0), "@"), "unformed vault should be ignored");

        // The controller and port are placed normally. Simulate a formed multiblock without building its envelope.
        vault.mMachine = true;
        holdScan(world, owner, microscope, x, z, true);
        require(ScanManager.isValidScanTarget(owner, result(0), "@"), "looking away should cancel a pending scan");
        holdScan(world, owner, microscope, x, z, false);
        require(!ScanManager.isValidScanTarget(owner, result(0), "@"), "vault scan did not record the compound sample");
        require(!ScanManager.isValidScanTarget(owner, result(1), "@"), "vault scan did not record every sample");
        require(knowledge.hasDiscoveredAspect(ownerName, Aspect.MIND), "scan did not discover the compound aspect");
        short pool = knowledge.getAspectPoolFor(ownerName, Aspect.MIND);
        require(pool == MIND_AMOUNT + 2, "scan should award one sample's research points and first discovery bonus");
        holdScan(world, owner, microscope, x, z, false);
        require(knowledge.getAspectPoolFor(ownerName, Aspect.MIND) == pool, "repeat scan rewarded an existing entry");
        require(
            vault.getStoredItem(sample(0))
                .getStackSize() == LARGE_COUNT,
            "scan changed the long item count");
        require(
            vault.getStoredItem(variant)
                .getStackSize() == 1 && vault.itemsCount() == 3,
            "scan changed stored variants");
        require(!ScanManager.completeScan(owner, result(2), "@"), "bypass leaked to a later ordinary scan");

        holdScan(world, visitor, microscope, x + 3, z, false);
        require(ScanManager.isValidScanTarget(visitor, result(0), "@"), "unbound port should be ignored");
        vault.portHatch = port;
        port.bind(vault);
        Field privateAccess = BaseMetaTileEntity.class.getDeclaredField("mLockUpgrade");
        privateAccess.setAccessible(true);
        privateAccess.setBoolean(controllerTile, true);
        require(controllerTile.privateAccess(), "fixture did not lock the controller");
        holdScan(world, visitor, microscope, x + 3, z, false);
        require(ScanManager.isValidScanTarget(visitor, result(0), "@"), "port exposed the locked vault to a visitor");
        privateAccess.setBoolean(controllerTile, false);
        holdScan(world, visitor, microscope, x + 3, z, false);
        require(!ScanManager.isValidScanTarget(visitor, result(0), "@"), "bound port did not scan the vault contents");
    }

    private static EntityPlayerMP player(MinecraftServer server, WorldServer world, String name) {
        EntityPlayerMP player = FakePlayerFactory.get(world, new GameProfile(UUID.randomUUID(), name));
        new NetHandlerPlayServer(server, new NetworkManager(false), player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        player.capabilities.allowEdit = true;
        return player;
    }

    private static BaseMetaTileEntity place(WorldServer world, EntityPlayerMP player, ItemStack item, int x, int z) {
        world.setBlock(x, Y - 1, z, Blocks.stone);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, item);
        require(
            ForgeHooks
                .onPlaceItemIntoWorld(item, player, world, x, Y - 1, z, ForgeDirection.UP.ordinal(), .5F, 1F, .5F),
            "failed to place vault fixture part");
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, z);
        tile.updateEntity();
        tile.updateEntity();
        require(tile.getTimer() > 1, "GregTech did not initialize the placed vault tile");
        return tile;
    }

    private static void holdScan(WorldServer world, EntityPlayerMP player, Item microscope, int x, int z,
        boolean lookAway) {
        player.setPositionAndRotation(x + .5, Y + .5 - player.getEyeHeight(), z - 2.5, 0, 0);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, z);
        require(tile.isUseableByPlayer(player), "fixture player cannot interact with the vault block");
        ItemStack stack = new ItemStack(microscope);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
        require(
            !player.theItemInWorldManager
                .activateBlockOrUseItem(player, world, stack, x, Y, z, ForgeDirection.NORTH.ordinal(), .5F, .5F, 0F),
            "vault block activation intercepted the microscope");
        player.theItemInWorldManager.tryUseItem(player, world, stack);
        require(player.isUsingItem(), "microscope did not start its native use action");
        for (int count = microscope.getMaxItemUseDuration(stack) - 1; count > 0 && player.isUsingItem(); count--) {
            if (lookAway && count == 25) player.rotationYaw = 180;
            microscope.onUsingTick(stack, player, count);
            if (count == microscope.getMaxItemUseDuration(stack) - 1) {
                require(player.isUsingItem(), "microscope did not retain the vault target for its first use tick");
            }
        }
        require(!player.isUsingItem(), "microscope did not end its native use action");
    }

    private ItemStack sample(int damage) {
        return new ItemStack(samples, 1, damage);
    }

    private ScanResult result(int damage) {
        return new ScanResult((byte) 1, Item.getIdFromItem(samples), damage, null, "");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
