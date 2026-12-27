package com.xyp.gtneverreset.qa;

import static com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider.CORE;
import static com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider.PATTERNS;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Future;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.factory.TileEntityGuiFactory;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.glodblock.github.loader.ItemAndBlockHolder;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.packet.PackagedConnectorPacket;
import com.xyp.gtneverreset.utils.enums.AltarStatus;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.PlayerSource;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;
import appeng.tile.storage.TileDrive;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import codechicken.nei.api.API;
import codechicken.nei.recipe.IRecipeHandler;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import vazkii.botania.client.integration.nei.recipe.RecipeHandlerPetalApothecary;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.block.tile.TileAltar;
import vazkii.botania.common.crafting.ModPetalRecipes;
import vazkii.botania.common.item.ModItems;

@Mod(
    modid = "petalapothecaryqa",
    name = "Petal Apothecary Packaging QA",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:Botania")
public final class PetalApothecaryChecks {

    private static final int Y = 80;
    private static final int ALTAR_X = 2;
    private static final String SCREENSHOT = "petal-apothecary-packaging.png";

    private final StringBuilder report = new StringBuilder();
    private TileEntityPackagedProvider provider;
    private TileAltar altar;
    private ItemStack product;
    private ItemStack fakeProduct;
    private ICraftingPatternDetails pattern;
    private ICraftingPatternDetails fakePattern;
    private ICraftingPatternDetails fluidPattern;
    private Future<ICraftingJob> plan;
    private ICraftingLink link;
    private ICraftingCPU cpu;
    private volatile Throwable failure;
    private volatile boolean ready;
    private boolean launched;
    private boolean finished;
    private int menuTicks;
    private int clientTicks;
    private int serverTicks;
    private int frames;
    private boolean openedTargets;
    private volatile boolean clicked;
    private volatile boolean checked;
    private int settleTicks;
    private int step;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null || !GregTechAPI.sFullLoadFinished) return;
        if (ready) {
            if (clicked && !checked && ++settleTicks >= 15) {
                if (provider.connections()
                    .size() != 1
                    || provider.connections()
                        .get(0).x != ALTAR_X + 1) {
                    failure = new AssertionError("a duplicate unlink must leave the second target intact");
                } else checked = true;
            }
            return;
        }
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        EntityPlayerMP player = (EntityPlayerMP) players.get(0);
        try {
            if (++serverTicks > 400) throw new AssertionError("Fixture timed out at step " + step);
            if (provider == null) {
                prepare(player);
                return;
            }
            if (!provider.getProxy()
                .isActive()) return;
            if (pattern == null || fakePattern == null || fluidPattern == null) {
                var grid = provider.getProxy()
                    .getGrid()
                    .<ICraftingGrid>getCache(ICraftingGrid.class);
                pattern = findPattern(grid, product, player.worldObj, 0);
                fakePattern = findPattern(grid, fakeProduct, player.worldObj, 1);
                fluidPattern = findPattern(grid, product, player.worldObj, 2);
                if (pattern != null && fakePattern != null && fluidPattern != null) {
                    pass("AE advertises the item-only and water-fed processing patterns");
                }
                return;
            }
            if (!provider.isBusy()) checkNext(player);
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void prepare(EntityPlayerMP player) {
        World world = player.worldObj;
        world.getGameRules()
            .setOrCreateGameRule("doMobSpawning", "false");
        world.setWorldTime(6000);
        for (int x = -4; x <= 6; x++) {
            for (int z = -4; z <= 8; z++) world.setBlock(x, Y - 1, z, Blocks.stone);
        }
        ItemStack providerStack = GTNRItemList.WirelessPackagedPatternProvider.get(1);
        Block providerBlock = Block.getBlockFromItem(providerStack.getItem());
        world.setBlock(0, Y, 0, providerBlock);
        providerBlock.onBlockPlacedBy(world, 0, Y, 0, player, providerStack);
        provider = (TileEntityPackagedProvider) world.getTileEntity(0, Y, 0);
        var definitions = AEApi.instance()
            .definitions();
        world.setBlock(
            -1,
            Y,
            0,
            definitions.blocks()
                .energyCellCreative()
                .maybeBlock()
                .get());
        world.setBlock(ALTAR_X, Y, 0, ModBlocks.altar);
        altar = (TileAltar) world.getTileEntity(ALTAR_X, Y, 0);
        ItemStack core = GTNRItemList.PetalApothecaryCore.get(1);
        require(provider.isItemValidForSlot(CORE, core), "flower core fits the packaged provider");
        provider.setInventorySlotContents(CORE, core);
        require(
            provider.bind(new PackagedTarget(world.provider.dimensionId, ALTAR_X, Y, 0, ForgeDirection.UP.ordinal())),
            "provider binds the native apothecary");

        product = ModPetalRecipes.pureDaisyRecipe.getOutput()
            .copy();
        fakeProduct = product.copy()
            .setStackDisplayName("Incorrect flower NBT");
        provider.setInventorySlotContents(0, encodedPattern(product, false));
        provider.setInventorySlotContents(1, encodedPattern(fakeProduct, false));
        provider.setInventorySlotContents(2, encodedPattern(product, true));
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.setPositionAndUpdate(1.5, Y + 1, 5.5);
    }

    private void checkCraftingPlayers(EntityPlayerMP player) {
        require(provider.getCraftingPlayer() == player, "the online placer crafts in person");
        provider.setOwnerName("");
        require(provider.getCraftingPlayer() == null, "a missing placer cannot borrow another player's research");

        String name = "GTNROfflineQA";
        var nether = MinecraftServer.getServer()
            .worldServerForDimension(-1);
        require(nether != null && nether.provider.dimensionId == -1 && player.dimension == 0, "both worlds are loaded");
        var other = new TileEntityPackagedProvider();
        other.setOwnerName(name);
        other.setWorldObj(nether);
        var first = other.getCraftingPlayer();
        provider.setOwnerName(name);
        var second = provider.getCraftingPlayer();
        require(
            first instanceof FakePlayer && second instanceof FakePlayer
                && first.worldObj == nether
                && second.worldObj == player.worldObj
                && name.equals(first.getCommandSenderName())
                && name.equals(second.getCommandSenderName()),
            "the same offline placer crafts independently in the Nether and Overworld");
    }

    private void checkNext(EntityPlayerMP player) throws Exception {
        switch (step) {
            case 0 -> {
                checkCraftingPlayers(player);
                reject(pattern, delivery(petals(4), seeds(1)), "dry altar leaves the attempt unpaid");
                require(
                    provider.getAltarStatus() == AltarStatus.PetalApothecaryWater,
                    "provider displays missing water");
            }
            case 1 -> {
                altar.setLava(true);
                reject(pattern, delivery(petals(4), seeds(1)), "lava stays intact and never accepts a flower recipe");
                altar.setLava(false);
                altar.setWater(true);
            }
            case 2 -> {
                altar.setInventorySlotContents(0, petals(1));
                reject(pattern, delivery(petals(4), seeds(1)), "player ingredients in the altar are preserved");
                require(
                    ItemStack.areItemStacksEqual(altar.getStackInSlot(0), petals(1)),
                    "occupied altar keeps its exact input");
                altar.setInventorySlotContents(0, null);
            }
            case 3 -> reject(pattern, delivery(), "empty delivery is rejected");
            case 4 -> reject(pattern, delivery(petals(3), seeds(1)), "incomplete native recipe is rejected");
            case 5 -> reject(pattern, delivery(petals(4)), "seed is required");
            case 6 -> reject(pattern, delivery(petals(4), seeds(2)), "two seeds are rejected");
            case 7 -> reject(
                pattern,
                delivery(petals(4), new ItemStack(Items.stick)),
                "other items do not qualify as the finishing seed");
            case 8 -> reject(fakePattern, delivery(petals(4), seeds(1)), "an output differing only by NBT is rejected");
            case 9 -> {
                for (int i = PATTERNS; i < CORE; i++)
                    provider.setInventorySlotContents(i, new ItemStack(Blocks.stone, 64));
                reject(
                    pattern,
                    delivery(petals(4), seeds(1)),
                    "a full return buffer blocks crafting without spending water");
                require(
                    provider.getAltarStatus() == AltarStatus.PetalApothecaryReturnsFull,
                    "provider displays full return buffer");
                for (int i = PATTERNS; i < CORE; i++) provider.setInventorySlotContents(i, null);
            }
            case 10 -> {
                craft(pattern, delivery(seeds(1), petals(4)), 1, false);
                altar.setWater(true);
                reject(pattern, delivery(petals(4), seeds(1)), "the same altar cannot dispatch twice in one tick");
            }
            case 11 -> craft(pattern, delivery(seeds(1), petals(4)), 2, false);
            case 12 -> reject(
                fluidPattern,
                deliveryWithFluid(new FluidStack(FluidRegistry.WATER, 500)),
                "a half bucket of water is rejected");
            case 13 -> reject(
                fluidPattern,
                deliveryWithFluid(new FluidStack(FluidRegistry.LAVA, 1000)),
                "lava in a processing pattern is rejected");
            case 14 -> craft(fluidPattern, deliveryWithFluid(new FluidStack(FluidRegistry.WATER, 1000)), 3, false);
            case 15 -> {
                altar.setWater(true);
                craft(fluidPattern, deliveryWithFluid(new FluidStack(FluidRegistry.WATER, 1000)), 4, true);
                attachDrive(player.worldObj);
            }
            case 16 -> {
                if (provider.getStackInSlot(PATTERNS) != null) return;
                require(
                    stored(AEItemStack.create(product)) == 4L * product.stackSize,
                    "AE storage receives exactly four native results");
                prepareCpu(player);
            }
            case 17 -> {
                var grid = provider.getProxy()
                    .getGrid();
                var crafting = grid.<ICraftingGrid>getCache(ICraftingGrid.class);
                var result = AEItemStack.create(product);
                var options = crafting.getCraftingFor(result, null, 0, player.worldObj);
                if (crafting.getCpus()
                    .isEmpty() || options.size() != 1
                    || !options.contains(fluidPattern)) return;
                plan = crafting.beginCraftingJob(
                    player.worldObj,
                    grid,
                    new PlayerSource(player, provider),
                    (IAEStack<?>) result,
                    null);
            }
            case 18 -> {
                if (!plan.isDone()) return;
                var crafting = provider.getProxy()
                    .getGrid()
                    .<ICraftingGrid>getCache(ICraftingGrid.class);
                ICraftingJob job = plan.get();
                require(!job.isSimulation(), "native AE CPU plans the water-fed flower recipe");
                cpu = crafting.getCpus()
                    .iterator()
                    .next();
                link = crafting.submitJob(job, null, cpu, false, new PlayerSource(player, provider));
                require(link != null, "native AE CPU accepts the water-fed flower recipe");
            }
            case 19 -> {
                if (link.isCanceled()) throw new AssertionError("The ME order was canceled");
                if (cpu.isBusy() || provider.getStackInSlot(PATTERNS) != null) return;
                require(
                    stored(AEItemStack.create(product)) == 5L * product.stackSize,
                    "ME returns the CPU's completed flower to storage");
                require(
                    stored(AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1))) == 750,
                    "ME order debits exactly 1000 mB of water");
                require(
                    stored(AEItemStack.create(seeds(1))) == 0 && stored(AEItemStack.create(petals(1))) == 0,
                    "ME order consumes one seed and all four petals");
                require(!altar.hasWater() && altar.isEmpty(), "the native ME order completes against a dry altar");
                checkConnector(player);
                player.inventory.setInventorySlotContents(0, product.copy());
                require(provider.isUseableByPlayer(player), "a permitted teammate can open the provider");
                TileEntityGuiFactory.INSTANCE.open(player, 0, Y, 0);
                ready = true;
            }
            default -> throw new AssertionError("Unknown step " + step);
        }
        step++;
    }

    private void checkConnector(EntityPlayerMP player) {
        player.worldObj.setBlock(ALTAR_X + 1, Y, 0, ModBlocks.altar);
        player.inventory.currentItem = 0;
        player.inventory.setInventorySlotContents(0, GTNRItemList.ItemWirelessConnector.get(1));
        new PackagedConnectorPacket(0, Y, 0, ForgeDirection.UP.ordinal()).handleServer(player);
        var bind = new PackagedConnectorPacket(ALTAR_X + 1, Y, 0, ForgeDirection.UP.ordinal());
        player.setSneaking(true);
        MinecraftForge.EVENT_BUS.register(this);
        try {
            bind.handleServer(player);
            require(
                provider.connections()
                    .size() == 1,
                "revoked provider access blocks binding to an allowed target");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(this);
        }
        bind.handleServer(player);
        player.setSneaking(false);
        require(
            provider.connections()
                .size() == 2,
            "permitted teammate binds the second altar");
    }

    @SubscribeEvent
    public void denyProvider(PlayerInteractEvent event) {
        if (event.x == 0 && event.y == Y && event.z == 0) event.useBlock = Event.Result.DENY;
    }

    private void reject(ICraftingPatternDetails details, MEInventoryCrafting input, String label) {
        ItemStack[] altarSlots = snapshot(altar, 0, altar.getSizeInventory());
        ItemStack[] returns = snapshot(provider, PATTERNS, CORE);
        boolean water = altar.hasWater();
        boolean lava = altar.hasLava();
        NBTTagCompound[] previousInputs = new NBTTagCompound[input.getSizeInventory()];
        for (int i = 0; i < previousInputs.length; i++) previousInputs[i] = ingredientTag(input, i);
        require(!provider.pushPattern(details, input), label);
        require(
            water == altar.hasWater() && lava == altar.hasLava()
                && unchanged(altarSlots, altar, 0)
                && unchanged(returns, provider, PATTERNS)
                && provider.queuedJobs() == 0,
            "rejected dispatch leaves the altar and return buffer unchanged");
        for (int i = 0; i < previousInputs.length; i++) {
            require(previousInputs[i].equals(ingredientTag(input, i)), "AE retains each rejected input exactly");
        }
    }

    private static ItemStack[] snapshot(IInventory inventory, int start, int end) {
        ItemStack[] stacks = new ItemStack[end - start];
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = inventory.getStackInSlot(start + i);
            stacks[i] = stack == null ? null : stack.copy();
        }
        return stacks;
    }

    private static boolean unchanged(ItemStack[] snapshot, IInventory inventory, int start) {
        for (int i = 0; i < snapshot.length; i++) {
            if (!ItemStack.areItemStacksEqual(snapshot[i], inventory.getStackInSlot(start + i))) return false;
        }
        return true;
    }

    private static NBTTagCompound ingredientTag(MEInventoryCrafting input, int slot) {
        var stack = input.getAEStackInSlot(slot);
        return stack == null ? new NBTTagCompound() : stack.toNBTGeneric();
    }

    private void craft(ICraftingPatternDetails details, MEInventoryCrafting input, int count, boolean waterAfter) {
        require(provider.pushPattern(details, input), "AE dispatches the native flower recipe with the placer offline");
        require(
            provider.getAltarStatus() == AltarStatus.PetalApothecaryReady,
            "provider displays the native recipe success");
        ItemStack result = provider.getStackInSlot(PATTERNS);
        require(
            TileEntityPackagedProvider.sameItem(result, product) && result.stackSize == count * product.stackSize,
            "synchronous return buffer contains the exact native result");
        require(
            altar.hasWater() == waterAfter && altar.isEmpty() && provider.queuedJobs() == 0,
            "craft spends only its own water and leaves no receipt");
        require(
            altar.getWorldObj()
                .getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(1, Y, -1, 4, Y + 3, 2))
                .isEmpty(),
            "output buffering leaves no loose entities around the altar");
    }

    private static void attachDrive(World world) {
        var definitions = AEApi.instance()
            .definitions();
        world.setBlock(
            -2,
            Y,
            0,
            definitions.blocks()
                .drive()
                .maybeBlock()
                .get());
        var inventory = ((TileDrive) world.getTileEntity(-2, Y, 0)).getInternalInventory();
        inventory.setInventorySlotContents(
            0,
            definitions.items()
                .cell1k()
                .maybeStack(1)
                .get());
        inventory.setInventorySlotContents(1, new ItemStack(ItemAndBlockHolder.SINGULARITY_CELL));
    }

    private void prepareCpu(EntityPlayerMP player) throws Exception {
        provider.setInventorySlotContents(0, null);
        provider.setInventorySlotContents(1, null);
        altar.setWater(false);
        player.worldObj.setBlock(
            -3,
            Y,
            0,
            AEApi.instance()
                .definitions()
                .blocks()
                .craftingStorage1k()
                .maybeBlock()
                .get());
        var storage = provider.getProxy()
            .getStorage();
        var source = new PlayerSource(player, provider);
        require(
            storage.getItemInventory()
                .injectItems(AEItemStack.create(petals(4)), Actionable.MODULATE, source) == null,
            "ME storage accepts four native ingredients");
        require(
            storage.getItemInventory()
                .injectItems(AEItemStack.create(seeds(1)), Actionable.MODULATE, source) == null,
            "ME storage accepts one seed");
        require(
            storage.getFluidInventory()
                .injectItems(
                    AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1750)),
                    Actionable.MODULATE,
                    source)
                == null,
            "ME storage accepts 1750 mB of water");
    }

    private long stored(IAEItemStack stack) throws Exception {
        var exact = provider.getProxy()
            .getStorage()
            .getItemInventory()
            .getStorageList()
            .findPrecise(stack);
        return exact == null ? 0 : exact.getStackSize();
    }

    private long stored(IAEFluidStack stack) throws Exception {
        var exact = provider.getProxy()
            .getStorage()
            .getFluidInventory()
            .getStorageList()
            .findPrecise(stack);
        return exact == null ? 0 : exact.getStackSize();
    }

    private ICraftingPatternDetails findPattern(ICraftingGrid grid, ItemStack output, World world, int patternSlot) {
        for (var detail : grid.getCraftingFor(AEItemStack.create(output), null, 0, world)) {
            if (TileEntityPackagedProvider.sameItem(detail.getPattern(), provider.getStackInSlot(patternSlot))) {
                return detail;
            }
        }
        return null;
    }

    private static ItemStack encodedPattern(ItemStack output, boolean water) {
        var items = AEApi.instance()
            .definitions()
            .items();
        ItemStack encoded = (water ? items.encodedUltimatePattern() : items.encodedPattern()).maybeStack(1)
            .get();
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList inputs = new NBTTagList();
        inputs.appendTag(
            AEItemStack.create(petals(4))
                .toNBTGeneric());
        inputs.appendTag(
            AEItemStack.create(seeds(1))
                .toNBTGeneric());
        if (water) inputs.appendTag(
            AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1000))
                .toNBTGeneric());
        NBTTagList outputs = new NBTTagList();
        outputs.appendTag(
            AEItemStack.create(output)
                .toNBTGeneric());
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        if (!water) tag.setBoolean("crafting", false);
        encoded.setTagCompound(tag);
        return encoded;
    }

    private static MEInventoryCrafting delivery(ItemStack... items) {
        var result = new MEInventoryCrafting(new ContainerNull(), Math.max(1, items.length), 1);
        for (int i = 0; i < items.length; i++) result.setInventorySlotContents(i, AEItemStack.create(items[i]));
        return result;
    }

    private static MEInventoryCrafting deliveryWithFluid(FluidStack fluid) {
        var result = new MEInventoryCrafting(new ContainerNull(), 3, 1);
        result.setInventorySlotContents(0, AEItemStack.create(petals(4)));
        result.setInventorySlotContents(1, AEItemStack.create(seeds(1)));
        IAEStack<?> suppliedFluid = AEFluidStack.create(fluid);
        result.setInventorySlotContents(2, suppliedFluid);
        return result;
    }

    private static ItemStack petals(int amount) {
        return new ItemStack(ModItems.petal, amount, 0);
    }

    private static ItemStack seeds(int amount) {
        return new ItemStack(Items.wheat_seeds, amount);
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft client = Minecraft.getMinecraft();
        try {
            client.gameSettings.pauseOnLostFocus = false;
            if (!launched && client.theWorld == null && client.currentScreen != null && ++menuTicks > 60) {
                launched = true;
                client.launchIntegratedServer(
                    "petal-apothecary-" + System.currentTimeMillis(),
                    "Petal Apothecary Packaging QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (failure != null) finish(failure);
            else if (launched && ++clientTicks > 1600) finish(new AssertionError("Client fixture timed out"));
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ready || finished) return;
        Minecraft client = Minecraft.getMinecraft();
        if (client.theWorld == null || client.currentScreen == null || ++frames < 30) return;
        try {
            var screen = ModularScreen.getCurrent();
            if (screen == null) return;
            if (!openedTargets) {
                checkNeiTransfer();
                screenshot(client, SCREENSHOT);
                button(screen.getMainPanel(), "targets").onMousePressed(0);
                openedTargets = true;
                frames = 0;
            } else if (!clicked) {
                var panel = screen.getPanelManager()
                    .getTopMostPanel();
                if (!button(panel, "target_row_1").isEnabled()) return;
                screenshot(client, "packaged-targets.png");
                var row = button(panel, "target_row_0");
                // Both requests identify the first altar, even when the second reaches an already shifted list.
                row.onMousePressed(1);
                row.onMousePressed(1);
                clicked = true;
            } else if (checked) {
                pass("a stale unlink cannot remove the next target");
                finish(null);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void screenshot(Minecraft client, String name) {
        ScreenShotHelper
            .saveScreenshot(new File("."), name, client.displayWidth, client.displayHeight, client.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", name)), "captured " + name);
    }

    private static ButtonWidget<?> button(IWidget panel, String name) {
        for (var child : panel.getChildren()) {
            if (child instanceof ButtonWidget<?>button && name.equals(button.getName())) return button;
        }
        throw new AssertionError("Missing button " + name);
    }

    private void checkNeiTransfer() throws ReflectiveOperationException {
        var handler = new RecipeHandlerPetalApothecary();
        handler.loadCraftingRecipes(product);
        require(handler.numRecipes() > 0, "NEI shows the native Pure Daisy recipe");
        require(
            API.hasGuiOverlayHandler(QuickEncodingTerminalGui.class, handler.getOverlayIdentifier()),
            "quick encoding terminal receives the apothecary recipe overlay");
        var ingredients = handler.getIngredientStacks(0);
        require(
            ingredients.stream()
                .anyMatch(
                    slot -> slot.item != null && slot.item.getItem() == Items.wheat_seeds
                        && slot.item.hasDisplayName()),
            "native NEI seed has a display-only name");
        var selection = Class.forName("com.xyp.gtneverreset.compat.nei.TerminalRecipeIngredients")
            .getDeclaredMethod("inputs", IRecipeHandler.class, List.class, boolean.class);
        selection.setAccessible(true);
        int seeds = 0;
        for (Object ingredient : (List<?>) selection.invoke(null, handler, ingredients, false)) {
            var getStack = ingredient.getClass()
                .getDeclaredMethod("getStack");
            getStack.setAccessible(true);
            if (getStack.invoke(ingredient) instanceof ItemStack stack && stack.getItem() == Items.wheat_seeds) {
                require(!stack.hasTagCompound(), "transferred pattern uses an ordinary wheat seed");
                seeds += stack.stackSize;
            }
        }
        require(seeds == 1, "transfer keeps the single finishing seed");
    }

    private void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        pass(label);
    }

    private void pass(String label) {
        report.append("PASS ")
            .append(label)
            .append('\n');
    }

    private void finish(Throwable error) {
        if (finished) return;
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("report.txt"), report);
            Files.writeString(Path.of("result.txt"), error == null ? "PASS\n" : "FAIL " + error + "\n");
        } catch (Exception writeError) {
            writeError.printStackTrace();
        }
        Minecraft.getMinecraft()
            .shutdown();
    }
}
