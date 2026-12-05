package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.multiblock.SunwellController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Textures;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.render.IIconTexture;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.wands.ItemWandCasting;
import thaumcraft.common.tiles.TileArcaneWorkbench;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.block.tile.mana.TilePool;

@Mod(modid = "sunwellqa", name = "Sunwell QA", version = "1", dependencies = "after:gtneverreset")
public final class SunwellChecks {

    private static final int X = 0;
    private static final int Y = 84;
    private static final int Z = 0;
    private static final int FAR_DISTANCE = 768;
    private static final int OUTSIDE_DISTANCE = 1026;
    private static final int PYLON_X = X + 4;
    private static final int PYLON_Y = Y + 2;
    private static final int PYLON_Z = Z + 9;
    private static final int SAMPLE_TICKS = 60;
    private static final int REQUIRED_WATER = 25_000;
    private static final int ARCANE_WORKBENCH_META = 15;
    private static final int WORKBENCH_WAND_SLOT = 10;
    private static final String SCREENSHOT = "sunwell.png";

    private final StringBuilder report = new StringBuilder();
    private BaseMetaTileEntity tile;
    private BaseMetaTileEntity hatch;
    private SunwellController well;
    private TilePool nearPool;
    private TilePool farPool;
    private TilePool outsidePool;
    private TileArcaneWorkbench nearWorkbench;
    private TileArcaneWorkbench outsideWorkbench;
    private ItemStack wand;
    private ItemStack sceptre;
    private ItemStack backpackWand;
    private int nearVis;
    private int manaWhileBroken;
    private int ticks;
    private int stage;
    private int menuTicks;
    private int captureTicks;
    private int readyTicks;
    private boolean launched;
    private boolean finished;
    private volatile boolean screenshotReady;
    private volatile boolean screenshotCaptured;
    private volatile boolean testsComplete;
    private volatile Throwable failure;
    private volatile Object cofhLoginListener;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!Boolean.getBoolean("gtnr.sunwell.qa")) return;
        ForgeChunkManager.setForcedChunkLoadingCallback(this, (tickets, world) -> {});
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null
            || testsComplete
            || screenshotReady && !screenshotCaptured
            || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        try {
            if (well == null) {
                prepare(player);
                return;
            }
            if (++ticks < SAMPLE_TICKS) return;
            ticks = 0;
            switch (stage++) {
                case 0 -> {
                    require(well.checkStructure(true, tile), "The built Sunwell forms with one real fluid hatch");
                    require(!tile.isActive() && well.getWaterStored() == 0, "A dry Sunwell does not turn on");
                    require(readVis(wand) == 0 && nearPool.getCurrentMana() == 0, "A dry Sunwell gives no Vis or Mana");
                    require(
                        readWorkbenchVis(nearWorkbench) == 0 && readWorkbenchVis(outsideWorkbench) == 0,
                        "Both native Arcane Workbenches begin with an empty wand in slot 10");
                    fillWater(10_000);
                }
                case 1 -> {
                    require(
                        !tile.isActive() && well.getWaterStored() == 10_000,
                        "A partial fill is stored without turning on");
                    fillWater(15_000);
                }
                case 2 -> {
                    require(
                        tile.isActive() && well.getWaterStored() == REQUIRED_WATER,
                        "25,000 L of water activates the Sunwell");
                    resetWands();
                    prepareWarp(player);
                }
                case 3 -> {
                    nearVis = readVis(wand);
                    require(
                        nearVis >= 1_150 && nearVis <= 1_200,
                        "Three near pulses restore approximately 12 Vis per primal aspect. Raw Vis: " + nearVis);
                    require(readVis(sceptre) == nearVis, "A hotbar sceptre gains the same Vis as the wand");
                    require(readVis(backpackWand) == 0, "A wand outside the hotbar gains no Vis");
                    verifyWarp(player);
                    resetWands();
                    movePlayer(player, FAR_DISTANCE);
                }
                case 4 -> {
                    int farVis = readVis(wand);
                    require(
                        farVis >= 290 && farVis <= 310 && farVis < nearVis,
                        "A target at 768 blocks gains approximately one quarter of the near Vis. Raw Vis: " + farVis);
                    require(readVis(sceptre) == farVis, "The sceptre uses the same distance falloff");
                    resetWands();
                    movePlayer(player, OUTSIDE_DISTANCE);
                }
                case 5 -> {
                    require(
                        readVis(wand) == 0 && readVis(sceptre) == 0,
                        "A hotbar beyond 1,024 blocks receives no Vis");
                    require(
                        nearPool.getCurrentMana() > farPool.getCurrentMana() && farPool.getCurrentMana() > 0,
                        "Real nearby and far Botania pools both gain Mana with distance falloff. Mana: "
                            + nearPool.getCurrentMana()
                            + ", "
                            + farPool.getCurrentMana());
                    require(
                        outsidePool.getCurrentMana() == 0,
                        "An independently loaded pool outside the field gains no Mana");
                    require(
                        readWorkbenchVis(nearWorkbench) > 0,
                        "A wand inserted in a nearby native Arcane Workbench gains all six primal Vis");
                    require(
                        readWorkbenchVis(outsideWorkbench) == 0,
                        "A wand in an independently loaded native Arcane Workbench outside the field gains no Vis");
                    require(
                        well.getWaterStored() == REQUIRED_WATER,
                        "An active Sunwell keeps the initial 25,000 L of water");
                    player.inventory.setInventorySlotContents(0, null);
                    player.inventory.setInventorySlotContents(1, null);
                    player.playerNetServerHandler.setPlayerLocation(X + 9.5, Y + 8.5, Z - 8.5, 33, 32);
                    screenshotReady = true;
                }
                case 6 -> {
                    require(
                        player.worldObj.getBlock(PYLON_X, PYLON_Y, PYLON_Z) == ModBlocks.pylon,
                        "The back corner holds a real Botania mana pylon");
                    player.worldObj.setBlockToAir(PYLON_X, PYLON_Y, PYLON_Z);
                }
                case 7 -> {
                    require(
                        !tile.isActive() && !well.canEmitAura() && well.getWaterStored() == REQUIRED_WATER,
                        "Breaking a back pylon stops the Sunwell without discarding its water");
                    manaWhileBroken = nearPool.getCurrentMana();
                }
                case 8 -> {
                    require(
                        nearPool.getCurrentMana() == manaWhileBroken,
                        "An unformed Sunwell gives nearby pools no Mana");
                    require(
                        player.worldObj.setBlock(PYLON_X, PYLON_Y, PYLON_Z, ModBlocks.pylon, 0, 3),
                        "The back pylon can be placed again through the world");
                }
                case 9 -> {
                    require(
                        player.worldObj.getBlock(PYLON_X, PYLON_Y, PYLON_Z) == ModBlocks.pylon,
                        "The replaced pylon remains in the structure");
                    require(
                        tile.isActive() && well.canEmitAura() && well.getWaterStored() == REQUIRED_WATER,
                        "Replacing the pylon reactivates the Sunwell without a second fill. Active: " + tile.isActive()
                            + ", allowed: "
                            + tile.isAllowedToWork()
                            + ", stored water: "
                            + well.getWaterStored());
                    require(nearPool.getCurrentMana() > manaWhileBroken, "The repaired Sunwell resumes Mana recovery");
                    testsComplete = true;
                }
                default -> throw new AssertionError(stage);
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        var mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) mc.gameSettings.hideGUI = true;
        if (failure != null) {
            finish(failure);
        } else if (testsComplete) {
            finish(null);
        } else if (screenshotReady && !screenshotCaptured) {
            if (++captureTicks > 240) {
                finish(new AssertionError("The active Sunwell did not synchronize to the client"));
                return;
            }
            if (mc.theWorld != null && mc.currentScreen == null
                && mc.theWorld.getTileEntity(X, Y, Z) instanceof BaseMetaTileEntity clientTile
                && clientTile.getMetaTileEntity() instanceof SunwellController clientWell
                && clientTile.isActive()
                && clientWell.hasVisibleWater()
                && clientWell.getBasinFill() == 1.0) {
                readyTicks++;
            } else {
                readyTicks = 0;
            }
        } else if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
            launched = true;
            try {
                if (Loader.isModLoaded("CoFHCore")) {
                    // The integrated client reads the ore dictionary while CoFH rebuilds it on login.
                    cofhLoginListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhLoginListener);
                }
                mc.launchIntegratedServer(
                    "sunwell-" + System.currentTimeMillis(),
                    "Sunwell QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            } catch (ReflectiveOperationException error) {
                finish(error);
            }
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        // Let the client rediscover the well and animate its appearance after teleporting back.
        if (event.phase != TickEvent.Phase.END || finished || screenshotCaptured || readyTicks < 65) return;
        try {
            var mc = Minecraft.getMinecraft();
            if (mc.theWorld == null || mc.currentScreen != null) return;
            if (!(mc.theWorld.getTileEntity(X, Y, Z) instanceof BaseMetaTileEntity clientTile)
                || !(clientTile.getMetaTileEntity() instanceof SunwellController clientWell)) return;
            require(
                clientWell.getWellX() == X + 0.5 && clientWell.getWellY() == Y + 0.5
                    && clientWell.getWellZ() == Z + 5.5,
                "The client sees the basin center at the same coordinates as the server");
            verifyCasingTextures(mc.theWorld, clientTile, clientWell);
            ScreenShotHelper
                .saveScreenshot(new File("."), SCREENSHOT, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(
                Files.isRegularFile(Path.of("screenshots", SCREENSHOT)),
                "Captured the active Sunwell in the isolated client");
            screenshotCaptured = true;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void verifyCasingTextures(World world, BaseMetaTileEntity controllerTile, SunwellController controller) {
        if (!(world.getTileEntity(X + 1, Y, Z) instanceof BaseMetaTileEntity hatchTile)
            || !(hatchTile.getMetaTileEntity() instanceof MTEHatchInput clientHatch)) {
            throw new AssertionError("The client's Sunwell fluid input hatch is missing");
        }
        var brick = world.getBlock(X - 1, Y, Z);
        var sharedCasing = Textures.BlockIcons.getCasingTextureForId(SunwellController.CASING_TEXTURE_ID);
        int brickMeta = world.getBlockMetadata(X - 1, Y, Z);
        for (ForgeDirection side : new ForgeDirection[] { ForgeDirection.NORTH, ForgeDirection.UP }) {
            var controllerTextures = controller.getTexture(
                controllerTile,
                side,
                controllerTile.getFrontFacing(),
                -1,
                controllerTile.isActive(),
                false);
            var hatchTextures = clientHatch
                .getTexture(hatchTile, side, hatchTile.getFrontFacing(), -1, hatchTile.isActive(), false);
            require(
                controllerTextures[0] == sharedCasing && hatchTextures[0] == sharedCasing,
                "The controller and input hatch use the shared casing texture slot on " + side);
            require(
                controllerTextures[0] instanceof IIconTexture casing
                    && casing.getIcon(side.ordinal(), null) == brick.getIcon(side.ordinal(), brickMeta),
                "The machine casing icon matches the adjacent arcane brick on " + side);
        }
    }

    private void prepare(EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        verifyRecipe();
        World world = player.worldObj;
        var ticket = ForgeChunkManager.requestTicket(this, world, ForgeChunkManager.Type.NORMAL);
        require(ticket != null, "The isolated world can keep fixture chunks loaded across teleports");
        forceChunk(ticket, X - 5, Z);
        forceChunk(ticket, X, Z);
        forceChunk(ticket, X + FAR_DISTANCE, Z + 5);
        forceChunk(ticket, X + OUTSIDE_DISTANCE, Z + 5);
        for (int x = X - 16; x <= X + 16; x++) {
            for (int z = Z - 16; z <= Z + 20; z++) {
                world.setBlock(x, Y - 2, z, Blocks.grass, 0, 3);
            }
        }
        tile = placeMachine(world, X, Y, Z, GTNRItemList.Sunwell.get(1));
        well = (SunwellController) tile.getMetaTileEntity();
        well.construct(new ItemStack(Items.stick), false);
        require(
            well.getWellX() == X + 0.5 && well.getWellY() == Y + 0.5 && well.getWellZ() == Z + 5.5,
            "The active field originates at the middle of the basin");
        hatch = placeMachine(world, X + 1, Y, Z, ItemList.Hatch_Input_UV.get(1));
        nearPool = placePool(world, X + 7);
        farPool = placePool(world, X + FAR_DISTANCE);
        outsidePool = placePool(world, X + OUTSIDE_DISTANCE);
        nearWorkbench = placeWorkbench(world, X - 7);
        outsideWorkbench = placeWorkbench(world, X + OUTSIDE_DISTANCE);
        wand = newWand(false);
        sceptre = newWand(true);
        backpackWand = newWand(false);
        require(
            ((ItemWandCasting) sceptre.getItem()).isSceptre(sceptre),
            "The fixture uses a genuine Thaumcraft sceptre");
        player.inventory.setInventorySlotContents(0, wand);
        player.inventory.setInventorySlotContents(1, sceptre);
        player.inventory.setInventorySlotContents(9, backpackWand);
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        movePlayer(player, 0);
    }

    private void verifyRecipe() {
        var recipe = RecipeMaps.assemblerRecipes.getAllRecipes()
            .stream()
            .filter(
                candidate -> Arrays.stream(candidate.mOutputs)
                    .anyMatch(GTNRItemList.Sunwell::isStackEqual))
            .findFirst()
            .orElseThrow(() -> new AssertionError("The Sunwell controller assembler recipe is missing"));
        require(
            recipe.mEUt == TierEU.RECIPE_LuV && recipe.mDuration == 1_200
                && recipe.mInputs.length == 6
                && recipe.mFluidInputs.length == 1
                && recipe.mFluidInputs[0].isFluidStackIdentical(Materials.Gold.getMolten(576)),
            "The Sunwell controller assembler recipe runs at LuV for 60 seconds with six item inputs and 576 L gold");
    }

    private static void forceChunk(ForgeChunkManager.Ticket ticket, int x, int z) {
        ForgeChunkManager.forceChunk(ticket, new ChunkCoordIntPair(x >> 4, z >> 4));
    }

    private static BaseMetaTileEntity placeMachine(World world, int x, int y, int z, ItemStack stack) {
        world.setBlockToAir(x, y, z);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var placed = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        placed.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        placed.setFrontFacing(ForgeDirection.NORTH);
        return placed;
    }

    private static TilePool placePool(World world, int x) {
        world.setBlock(x, Y, Z + 5, ModBlocks.pool, 0, 3);
        return (TilePool) world.getTileEntity(x, Y, Z + 5);
    }

    private TileArcaneWorkbench placeWorkbench(World world, int x) {
        int z = Z + 6;
        world.setBlock(x, Y - 1, z, Blocks.stone, 0, 3);
        world.setBlock(x, Y, z, ConfigBlocks.blockTable, ARCANE_WORKBENCH_META, 3);
        if (!(world.getTileEntity(x, Y, z) instanceof TileArcaneWorkbench workbench)) {
            throw new AssertionError("The fixture could not place a native Arcane Workbench at x=" + x);
        }
        workbench.setInventorySlotContents(WORKBENCH_WAND_SLOT, newWand(false));
        return workbench;
    }

    private void fillWater(int amount) {
        require(
            hatch.fill(ForgeDirection.NORTH, new FluidStack(FluidRegistry.WATER, amount), true) == amount,
            "The fluid input hatch accepts " + amount + " L water");
    }

    private void movePlayer(EntityPlayerMP player, int xOffset) {
        player.playerNetServerHandler.setPlayerLocation(well.getWellX() + xOffset, Y + 3, well.getWellZ(), 0, 0);
    }

    private static ItemStack newWand(boolean sceptre) {
        var stack = new ItemStack(ConfigItems.itemWandCasting, 1, sceptre ? 128 : 0);
        var item = (ItemWandCasting) stack.getItem();
        item.setCap(stack, ConfigItems.WAND_CAP_THAUMIUM);
        item.setRod(stack, ConfigItems.WAND_ROD_SILVERWOOD);
        if (sceptre) stack.getTagCompound()
            .setBoolean("sceptre", true);
        return stack;
    }

    private void resetWands() {
        for (ItemStack stack : new ItemStack[] { wand, sceptre, backpackWand }) {
            var item = (ItemWandCasting) stack.getItem();
            for (Aspect aspect : Aspect.getPrimalAspects()) item.storeVis(stack, aspect, 0);
        }
    }

    private int readVis(ItemStack stack) {
        var item = (ItemWandCasting) stack.getItem();
        int vis = item.getVis(stack, Aspect.AIR);
        for (Aspect aspect : Aspect.getPrimalAspects()) {
            if (item.getVis(stack, aspect) != vis) throw new AssertionError("The six primal Vis amounts differ");
        }
        return vis;
    }

    private int readWorkbenchVis(TileArcaneWorkbench workbench) {
        ItemStack installed = workbench.getStackInSlot(WORKBENCH_WAND_SLOT);
        if (installed == null || !(installed.getItem() instanceof ItemWandCasting)) {
            throw new AssertionError("The native Arcane Workbench lost its installed wand");
        }
        return readVis(installed);
    }

    private static void prepareWarp(EntityPlayerMP player) {
        var knowledge = Thaumcraft.proxy.getPlayerKnowledge();
        String name = player.getCommandSenderName();
        knowledge.setWarpSticky(name, 2);
        knowledge.setWarpPerm(name, 2);
        knowledge.setWarpTemp(name, 2);

        // Start just short of each threshold so that a normal server pulse performs the cleanse.
        var entityData = player.getEntityData();
        var persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        var progress = new NBTTagCompound();
        progress.setDouble("normalWarp", 1_790);
        progress.setDouble("permanentWarp", 5_390);
        persisted.setTag("gtnrSunwell", progress);
        entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private void verifyWarp(EntityPlayerMP player) {
        var knowledge = Thaumcraft.proxy.getPlayerKnowledge();
        String name = player.getCommandSenderName();
        require(knowledge.getWarpSticky(name) == 1, "The Sunwell removes one ordinary Warp at its threshold");
        require(
            knowledge.getWarpPerm(name) == 1,
            "The Sunwell removes one permanent Warp at its independent threshold");
        require(knowledge.getWarpTemp(name) == 2, "The Sunwell leaves temporary Warp unchanged");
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
}
