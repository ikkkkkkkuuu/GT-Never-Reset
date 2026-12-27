package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;

import com.gtnewhorizon.gtnhlib.teams.TeamManager;
import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.item.items.ItemUniversalWand;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler.SavedTasks;
import com.xyp.gtneverreset.loader.ItemLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/WandTeamAccelerationChecks.java
@Mod(
    modid = "wandteamqa",
    name = "Wand team acceleration QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WandTeamAccelerationChecks {

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var owner = player(world, "WandOwner");
        var editor = player(world, "WandEditor");
        try {
            checkTeamAccess(world, owner, editor);
        } finally {
            world.playerEntities.remove(owner);
            world.playerEntities.remove(editor);
            UniversalWandAccelerationHandler.cancel(owner.getUniqueID());
            UniversalWandAccelerationHandler.cancel(editor.getUniqueID());
        }
        Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "PASS\n");
        server.initiateShutdown();
    }

    private static void checkTeamAccess(WorldServer world, EntityPlayerMP owner, EntityPlayerMP editor) {
        UUID actor = editor.getUniqueID();
        var team = TeamManager.createTeam("WandOwner", owner.getUniqueID());
        var other = TeamManager.createTeam("Other", UUID.randomUUID());
        other.addMember(actor);
        world.setBlock(4, 100, 8, Blocks.furnace);
        world.setBlock(4, 100, 9, Blocks.furnace);
        apply(owner, 8, 2, 1);
        apply(owner, 9, 2, 1);
        require(history(owner).contains(";0,4,100,8,2,1,"), "owner could not create a permanent target");
        world.playerEntities.remove(owner);

        require(!history(editor).contains(";"), "unrelated team saw the target");
        apply(editor, 8, 16, 2);
        manage(editor, 2);
        require(history(owner).contains(";0,4,100,8,2,1,"), "unrelated team changed the target");

        other.removeMember(actor);
        team.addMember(actor);
        require(history(editor).contains(";0,4,100,8,2,1,"), "offline teammate's target missing");
        require(ItemUniversalWand.setAccelerationGtMode(editor, editor.getHeldItem(), false), "select normal engine");
        apply(editor, 8, 16, 2);
        require(history(editor).contains(";0,4,100,8,16,2,"), "teammate could not change rate and mode");
        require(history(editor).contains(";0,4,100,9,2,1,"), "missing second target");
        apply(editor, 9, 0, 2);
        reload(world);
        checkOnlyTeammate(editor);
        String before = history(editor);
        world.setBlock(4, 100, 8, Blocks.chest);
        manage(editor, 4);
        require(!history(editor).equals(before), "refresh ignored teammate's replacement block");

        apply(editor, 9, 4, 1);
        String mixed = history(editor);
        require(mixed.startsWith("0,1,2,1;") && mixed.contains(";0,4,100,9,4,1,"), "wrong mixed history");
        manage(editor, 3);
        checkOnlyTeammate(editor);
        apply(editor, 9, 4, 1);
        require(history(editor).contains(";0,4,100,9,4,1,"), "could not recreate personal target");
        require(ItemUniversalWand.setTimeAccelerationEnabled(editor, editor.getHeldItem(), false), "disable");
        checkOnlyTeammate(editor);
        require(ItemUniversalWand.setTimeAccelerationEnabled(editor, editor.getHeldItem(), true), "enable");

        for (int z = 9; z <= 13; z++) {
            world.setBlock(4, 100, z, Blocks.furnace);
            apply(editor, z, 4, 1);
        }
        require(
            UniversalWandAccelerationHandler.history(actor, 1)
                .startsWith("1,2,6,5;0,4,100,13,"),
            "team history counts and ordering across pages");
        manage(editor, 3);
        checkOnlyTeammate(editor);

        world.setBlockToAir(4, 100, 8);
        UniversalWandAccelerationHandler.requestManagement(editor, 2, 0, 4, 100, 8);
        team.removeMember(actor);
        other.addMember(actor);
        flush();
        require(!history(editor).contains(";"), "former teammate retained access or inherited ownership");
        require(history(owner).contains(";0,4,100,8,16,2,"), "queued deletion survived team change");
        other.removeMember(actor);
        team.addMember(actor);
        checkOnlyTeammate(editor);
        manage(editor, 2);
        reload(world);
        require(!history(owner).contains(";"), "could not clean up a dismantled teammate target");
    }

    private static void reload(WorldServer world) {
        SavedTasks restored = new SavedTasks();
        NBTTagCompound data = new NBTTagCompound();
        world.mapStorage.loadData(SavedTasks.class, restored.mapName)
            .writeToNBT(data);
        restored.readFromNBT(data);
        UniversalWandAccelerationHandler.clearAll();
        world.mapStorage.setData(restored.mapName, restored);
    }

    private static EntityPlayerMP player(WorldServer world, String name) {
        var server = MinecraftServer.getServer();
        var player = new EntityPlayerMP(
            server,
            world,
            new GameProfile(UUID.randomUUID(), name),
            new ItemInWorldManager(world));
        new NetHandlerPlayServer(server, new NetworkManager(false), player) {

            @Override
            public void sendPacket(Packet packet) {}
        };
        player.theItemInWorldManager.setGameType(WorldSettings.GameType.SURVIVAL);
        world.playerEntities.add(player);
        var wand = new ItemStack(ItemLoader.universalWand);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, wand);
        require(ItemUniversalWand.setTimeAccelerationEnabled(player, wand, true), "enable time acceleration");
        return player;
    }

    private static void apply(EntityPlayerMP player, int z, int rate, int mode) {
        var wand = player.getHeldItem();
        require(ItemUniversalWand.setAccelerationRate(player, wand, rate), "set rate");
        require(ItemUniversalWand.setAccelerationMode(player, wand, mode), "set mode");
        player.setSneaking(true);
        player.setPositionAndRotation(1.5, 100.5 - player.getEyeHeight(), z + 0.5, -90, 0);
        UniversalWandAccelerationHandler.use(player, 4, 100, z);
    }

    private static void manage(EntityPlayerMP editor, int action) {
        UniversalWandAccelerationHandler.requestManagement(editor, action, 0, 4, 100, 8);
        flush();
    }

    private static void flush() {
        new UniversalWandAccelerationHandler().onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
    }

    private static String history(EntityPlayerMP player) {
        return UniversalWandAccelerationHandler.history(player.getUniqueID(), 0);
    }

    private static void checkOnlyTeammate(EntityPlayerMP editor) {
        String rows = history(editor);
        require(
            rows.startsWith("0,1,1,0;0,4,100,8,16,2,") && rows.endsWith(",0,team"),
            "wrong targets remaining: " + rows);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
