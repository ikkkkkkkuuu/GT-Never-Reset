package com.xyp.gtneverreset.qa;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.gui.WirelessTerminalGuiHandler;
import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.packet.RecipeIngredientReplacement;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;

import appeng.api.AEApi;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.storage.StorageName;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;
import appeng.container.implementations.ContainerCraftingTerm;
import appeng.container.slot.SlotCraftingTerm;
import appeng.container.slot.SlotPatternTerm;
import appeng.container.sync.ActionHandler;
import appeng.container.sync.StreamCodec;
import appeng.container.sync.SyncEndpoint;
import appeng.container.sync.SyncMode;
import appeng.items.contents.WirelessCraftingTerminalGuiObject;
import appeng.items.tools.powered.ToolWirelessTerminal;
import appeng.tile.inventory.AppEngInternalInventory;
import appeng.tile.inventory.IAEAppEngInventory;
import appeng.tile.inventory.IAEStackInventory;
import appeng.tile.inventory.InvOperation;
import appeng.tile.networking.TileWireless;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;

/** Dedicated server. Set GTNR_QUICK_TRANSFER_BASELINE=true only when running the pre-change JAR. */
@Mod(
    modid = "gtnrquicktransferqa",
    name = "Quick recipe transfer checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class QuickTerminalTransferChecks {

    private static final boolean BASELINE = Boolean.parseBoolean(System.getenv("GTNR_QUICK_TRANSFER_BASELINE"));
    private static final int SIZE = RecipeTransferPayload.SLOT_COUNT;
    private final OutputCounter counter = new OutputCounter();
    private final CountingTag tag = new CountingTag();
    private final StringBuilder report = new StringBuilder();
    private TileWireless access;
    private DualTerminalGuiObject terminal;
    private QuickEncodingTerminalContainer container;
    private ItemStack fullTerminal;
    private SlotPatternTerm resultSlot;
    private boolean done;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @Mod.EventHandler
    public void registerRecipes(FMLLoadCompleteEvent event) {
        GameRegistry.addShapedRecipe(new ItemStack(Items.apple, 3), "A A", " A ", "A A", 'A', Items.poisonous_potato);
        GameRegistry
            .addShapedRecipe(new ItemStack(Items.carrot, 2), "A A", " A ", "A A", 'A', Items.fermented_spider_eye);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        if (server.getTickCounter() < 40) return;
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            var world = server.worldServerForDimension(0);
            if (access == null) {
                var blocks = AEApi.instance()
                    .definitions()
                    .blocks();
                place(
                    world,
                    4,
                    blocks.energyCellCreative()
                        .maybeStack(1)
                        .get());
                place(
                    world,
                    3,
                    blocks.wireless()
                        .maybeStack(1)
                        .get());
                access = (TileWireless) world.getTileEntity(3, 100, 4);
                access.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
                return;
            }
            if (!access.isActive() || access.getLocatableSerial() == 0) {
                require(server.getTickCounter() < 300, "wireless network did not activate");
                return;
            }
            run(server, FakePlayerFactory.getMinecraft(world));
            Files.writeString(result, "PASS\n" + report);
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(result, "FAIL\n" + report + failure);
        }
        done = true;
        server.initiateShutdown();
    }

    private static void place(World world, int x, ItemStack stack) {
        world.setBlockToAir(x, 100, 4);
        world.setBlock(x, 100, 4, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private void run(MinecraftServer server, EntityPlayerMP player) throws IOException {
        // Let AE2 generate its normal sync packets without attaching an external client.
        var channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
        new NetHandlerPlayServer(server, new NetworkManager(false) {

            @Override
            public Channel channel() {
                return channel;
            }
        }, player);
        player.setPosition(3.5, 100.5, 6.5);
        ItemStack stack = GTNRItemList.WirelessDualInterfaceTerminal.get(1);
        stack.setTagCompound(tag);
        IWirelessTermHandler handler = (IWirelessTermHandler) stack.getItem();
        handler.setEncryptionKey(stack, String.valueOf(access.getLocatableSerial()), "Quick transfer QA");
        ((IAEItemPowerStorage) handler).injectAEPower(stack, 100000);
        player.inventory.setInventorySlotContents(0, stack);
        terminal = new DualTerminalGuiObject(handler, stack, player, player.worldObj, 0);
        container = new QuickEncodingTerminalContainer(player.inventory, terminal);
        player.openContainer = container;
        for (Object slot : container.inventorySlots) {
            if (slot instanceof SlotPatternTerm craft) resultSlot = craft;
        }
        require(resultSlot != null && container.isCraftingMode(), "native crafting slot");
        ((AppEngInternalInventory) resultSlot.inventory).setTileEntity(counter);
        container.detectAndSendChanges();
        checkCrafting();
        checkProcessing();
        checkArcane();
        checkEncoding();
        container.clear();
        checkGrid(new IAEStack<?>[SIZE], new IAEStack<?>[SIZE]);
        require(resultSlot.getStack() == null, "clear left a stale crafting result");
        require(container.isValidContainer(), "terminal lost its binding");
        container.onContainerClosed(player);
        player.openContainer = player.inventoryContainer;
        checkWireless(player);
        channel.finish();
    }

    private void checkWireless(EntityPlayerMP player) {
        var type = WirelessTerminalGuiType.WirelessCraftingTerminal;
        player.inventory.setInventorySlotContents(0, fullTerminal);
        ItemStack original = fullTerminal.copy();
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long[] allocation = new long[15];
        long[] elapsed = new long[allocation.length];
        for (int pass = -5; pass < elapsed.length; pass++) {
            long before = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            require(WirelessTerminalGuiHandler.canOpen(player, 0, type), "bound wireless terminal");
            if (pass >= 0) {
                elapsed[pass] = System.nanoTime() - start;
                allocation[pass] = bean.getCurrentThreadAllocatedBytes() - before;
            }
        }
        Arrays.sort(elapsed);
        Arrays.sort(allocation);
        report.append(
            String.format(
                Locale.ROOT,
                "wireless access check median %.3f us %d B%n",
                elapsed[elapsed.length / 2] / 1e3,
                allocation[allocation.length / 2]));
        require(ItemStack.areItemStacksEqual(original, fullTerminal), "access check modified the saved grid");
        player.setPosition(3.5, 100.5, 1000);
        require(!WirelessTerminalGuiHandler.canOpen(player, 0, type), "out-of-range access");
        fullTerminal.getTagCompound()
            .setBoolean(ToolWirelessTerminal.infinityBoosterCard, true);
        require(WirelessTerminalGuiHandler.canOpen(player, 0, type), "range booster ignored");
        player.setPosition(3.5, 100.5, 6.5);
        player.inventory.setInventorySlotContents(0, original);
        var host = (WirelessCraftingTerminalGuiObject) WirelessTerminalGuiHandler
            .buildHost(player, player.worldObj, 0, type);
        var matrix = host.getInventoryByName("crafting");
        for (int i = 0; i < 9; i++) matrix.setInventorySlotContents(i, null);
        host.writeInventory();
        measureOpen(player, null);

        var dynamic = new ShapedRecipes(
            1,
            1,
            new ItemStack[] { new ItemStack(Items.paper) },
            new ItemStack(Items.coal)) {

            @Override
            public boolean matches(InventoryCrafting inventory, World world) {
                return world == player.worldObj && inventory.getStackInSlot(0) == null;
            }
        };
        var recipes = CraftingManager.getInstance()
            .getRecipeList();
        recipes.add(0, dynamic);
        try {
            require(openResult(player).getItem() == Items.coal, "dynamic empty-grid recipe ignored");
        } finally {
            recipes.remove(dynamic);
        }
        for (int i = 0; i < 9; i += 2) matrix.setInventorySlotContents(i, new ItemStack(Items.poisonous_potato));
        host.writeInventory();
        measureOpen(player, Items.apple);
        compareCraftingPreviews(player, host);
    }

    private void compareCraftingPreviews(EntityPlayerMP player, WirelessCraftingTerminalGuiObject host) {
        IInventory saved = host.getInventoryByName("crafting");
        InventoryCrafting matrix = new InventoryCrafting(new ContainerNull(), 3, 3);
        // Exercise all occupancy masks including empty, gaps, shifted/mirrored shapes, full and two-item repair.
        for (int mask = 0; mask < 512; mask++) {
            for (int slot = 0; slot < 9; slot++) {
                ItemStack stack = null;
                if ((mask & (1 << slot)) != 0) {
                    stack = Integer.bitCount(mask) == 2 ? new ItemStack(Items.iron_pickaxe, 1, 154)
                        : new ItemStack(Items.paper);
                }
                saved.setInventorySlotContents(slot, stack);
                matrix.setInventorySlotContents(slot, stack == null ? null : stack.copy());
            }
            host.writeInventory();
            ItemStack nativeResult = CraftingManager.getInstance()
                .findMatchingRecipe(matrix, player.worldObj);
            require(ItemStack.areItemStacksEqual(nativeResult, openResult(player)), "preview mismatch at " + mask);
        }
        report.append("512 wireless crafting previews agree with the native recipe manager\n");
    }

    private void measureOpen(EntityPlayerMP player, Item expected) {
        long[] elapsed = new long[15];
        for (int pass = -5; pass < elapsed.length; pass++) {
            long start = System.nanoTime();
            var result = openResult(player);
            if (pass >= 0) elapsed[pass] = System.nanoTime() - start;
            require(
                expected == null ? result == null
                    : result != null && result.getItem() == expected && result.stackSize == 3,
                "wireless crafting result");
        }
        Arrays.sort(elapsed);
        report.append(
            String.format(
                Locale.ROOT,
                "wireless open + close %s median %.3f ms%n",
                expected == null ? "empty" : "shaped",
                elapsed[elapsed.length / 2] / 1e6));
    }

    private static ItemStack openResult(EntityPlayerMP player) {
        var view = (ContainerCraftingTerm) new WirelessTerminalGuiHandler().getServerGuiElement(
            WirelessTerminalGuiType.WirelessCraftingTerminal.ordinal(),
            player,
            player.worldObj,
            0,
            0,
            0);
        require(view != null && view.isValidContainer(), "wireless crafting terminal failed to open");
        try {
            for (Object slot : view.inventorySlots) {
                if (slot instanceof SlotCraftingTerm result) return result.getStack();
            }
            throw new AssertionError("missing crafting result slot");
        } finally {
            view.onContainerClosed(player);
        }
    }

    private void checkCrafting() throws IOException {
        checkFirstTransfer();
        var recipe = crafting(false);
        long[] times = new long[9];
        for (int iteration = -3; iteration < times.length; iteration++) {
            counter.matches = tag.writes = 0;
            long start = System.nanoTime();
            transfer(recipe);
            if (iteration >= 0) times[iteration] = System.nanoTime() - start;
            require(counter.matches == (BASELINE ? SIZE + 1 : 1), "crafting matches " + counter.matches);
            require(tag.writes > 0 && (BASELINE || tag.writes <= 4), "crafting NBT writes " + tag.writes);
            checkResult(Items.apple, 3);
        }
        Arrays.sort(times);
        report.append(
            String.format(
                Locale.ROOT,
                "crafting matches=%d writes=%d medianMs=%.3f trials=%d%n",
                counter.matches,
                tag.writes,
                times[times.length / 2] / 1e6,
                times.length));
        require(
            recipe.getInput(0)
                .getStackSize() == 12,
            "payload mutated");
        counter.matches = 0;
        replace(item(Items.poisonous_potato, 1), item(Items.fermented_spider_eye, 8));
        require(counter.matches == (BASELINE ? 5 : 1), "replacement matches " + counter.matches);
        checkResult(Items.carrot, 2);
        report.append("five-slot substitution matches=")
            .append(counter.matches)
            .append('\n');
        counter.matches = 0;
        replace(item(Items.poisonous_potato, 1), item(Items.paper, 1));
        IAEStack<?> current = item(Items.fermented_spider_eye, 1);
        replace(null, item(Items.paper, 1));
        replace(current, null);
        replace(current, item(Items.paper, 0));
        replace(current, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 10)));
        require(counter.matches == 0, "invalid or absent replacement recomputed crafting");
        checkResult(Items.carrot, 2);
        switchMode(false);
        require(
            container.outputsSync.get()
                .getAEStackInSlot(0)
                .isSameType((Object) item(Items.carrot, 2)),
            "lost result in processing mode");
        counter.matches = 0;
        switchMode(true);
        require(counter.matches == (BASELINE ? 2 : 1), "mode switch matches " + counter.matches);
        checkResult(Items.carrot, 2);
        for (int i = 0; i < 9; i++) {
            checkStack(
                container.inputsSync.get()
                    .getAEStackInSlot(i),
                i % 2 == 0 ? item(Items.fermented_spider_eye, 1) : null,
                i);
        }
    }

    private void checkFirstTransfer() throws IOException {
        // AE2 flushes predicted slot deltas before sending the NEI transfer action. Exercise both receivers.
        IAEStack<?>[] shaped = new IAEStack<?>[SIZE];
        ByteBuf delta = Unpooled.buffer();
        counter.matches = 0;
        try {
            delta.writeInt(5);
            for (int i = 0; i < 9; i += 2) {
                shaped[i] = item(Items.poisonous_potato, 1);
                delta.writeInt(i);
                IAEStack.writeToPacketGeneric(delta, shaped[i]);
            }
            container.inputsSync.readIncoming(SyncEndpoint.CLIENT, SyncMode.DELTA, delta);
            require(!delta.isReadable() && counter.matches == 1, "initial AE inventory delta");
        } finally {
            delta.release();
        }
        transfer(new RecipeTransferPayload(true, false, 4, false, shaped, null));
        require(counter.matches == (BASELINE ? SIZE + 2 : 2), "initial delta + action " + counter.matches);
        report.append("first crafting delta + action matches=")
            .append(counter.matches)
            .append('\n');
        checkResult(Items.apple, 3);
        checkGrid(shaped, new IAEStack<?>[SIZE]);

        container.updateVirtualSlot(StorageName.CRAFTING_INPUT, 8, null);
        require(resultSlot.getStack() == null, "empty cell kept a stale result");
        container.updateVirtualSlot(StorageName.CRAFTING_INPUT, 8, item(Items.poisonous_potato, 32));
        checkResult(Items.apple, 3);
        checkGrid(shaped, new IAEStack<?>[SIZE]);
        transfer(new RecipeTransferPayload(true, false, 4, false, null, null));
        require(resultSlot.getStack() == null, "empty transfer kept a stale result");
        checkGrid(new IAEStack<?>[SIZE], new IAEStack<?>[SIZE]);
    }

    private void checkProcessing() throws IOException {
        IAEStack<?>[] inputs = new IAEStack<?>[SIZE];
        IAEStack<?>[] outputs = new IAEStack<?>[SIZE];
        for (int i = 0; i < SIZE; i++) {
            inputs[i] = i % 2 == 0 ? item(Items.paper, i + 1)
                : AEFluidStack.create(new FluidStack(FluidRegistry.WATER, i + 500));
            outputs[i] = item(Items.coal, SIZE - i);
        }
        tag.writes = 0;
        transfer(new RecipeTransferPayload(false, false, 4, true, inputs, outputs));
        require(
            terminal.isInverted() && terminal.getActivePage() == 0 && !terminal.isCraftingRecipe(),
            "processing state");
        require(tag.writes > 0 && (BASELINE || tag.writes <= 4), "processing NBT writes " + tag.writes);
        report.append("processing 256+256 writes=")
            .append(tag.writes)
            .append('\n');
        checkGrid(inputs, outputs);
        fullTerminal = terminal.getItemStack()
            .copy();
        container.setCraftingMode(true);
        container.setCraftingMode(false);
        checkGrid(inputs, outputs);
        replace(item(Items.paper, 1), item(Items.feather, 7));
        for (int i = 0; i < SIZE; i += 2) inputs[i] = item(Items.feather, 7);
        checkGrid(inputs, outputs);
        IAEStack<?>[] sparse = new IAEStack<?>[SIZE];
        sparse[255] = item(Items.paper, 64);
        Arrays.fill(outputs, null);
        outputs[255] = item(Items.coal, 1);
        transfer(new RecipeTransferPayload(false, false, 4, false, sparse, outputs, null, "qa.quick"));
        checkGrid(sparse, outputs);
        require("qa.quick".equals(terminal.getRecipeMapName()), "missing transfer category");
        replace(item(Items.paper, 1), item(Items.flint, 2));
        require("qa.quick".equals(terminal.getRecipeMapName()), "lost replacement category");
        checkStack(terminal.getPatternSnapshotInputs(false, SIZE)[255], item(Items.flint, 2), 255);
        checkStack(terminal.getPatternSnapshotOutputs(false, SIZE)[255], outputs[255], 255);
        tag.writes = 0;
        container.clearAction.readIncoming(SyncEndpoint.CLIENT, SyncMode.FULL, Unpooled.EMPTY_BUFFER);
        require(terminal.getRecipeMapName() == null && !terminal.hasArcaneLayout(), "clear left metadata");
        require(tag.writes == (BASELINE ? 2 * SIZE : 1), "processing clear writes " + tag.writes);
        report.append("processing clear writes=")
            .append(tag.writes)
            .append('\n');
        checkGrid(new IAEStack<?>[SIZE], new IAEStack<?>[SIZE]);
        transfer(
            new RecipeTransferPayload(
                false,
                false,
                4,
                false,
                sparse,
                outputs,
                null,
                null,
                PackagedRecipeType.CRUCIBLE));
        require(terminal.getPackagedRecipe() == PackagedRecipeType.CRUCIBLE, "lost packaged recipe source");
        replace(item(Items.paper, 1), item(Items.flint, 2));
        require(
            terminal.getPackagedRecipe() == PackagedRecipeType.CRUCIBLE,
            "replacing a packaged ingredient lost its source");
    }

    private void checkArcane() throws IOException {
        NBTTagList layout = new NBTTagList();
        IAEStack<?>[] inputs = new IAEStack<?>[SIZE];
        IAEStack<?>[] outputs = new IAEStack<?>[SIZE];
        outputs[0] = item(Items.book, 1);
        for (int i = 0; i < 9; i++) {
            NBTTagCompound stack = new NBTTagCompound();
            if (i == 1 || i == 7) {
                inputs[i] = item(Items.paper, 1);
                new ItemStack(Items.paper).writeToNBT(stack);
            }
            layout.appendTag(stack);
        }
        transfer(new RecipeTransferPayload(false, false, 4, false, inputs, outputs, layout));
        require(terminal.getPackagedRecipe() == null, "packaged recipe source leaked into arcane transfer");
        replace(item(Items.paper, 1), item(Items.feather, 12));
        for (int i : new int[] { 1, 7 }) {
            inputs[i] = item(Items.feather, 1);
            ItemStack entry = ItemStack.loadItemStackFromNBT(
                terminal.getArcaneLayout()
                    .getCompoundTagAt(i));
            require(entry != null && entry.getItem() == Items.feather && entry.stackSize == 1, "arcane replacement");
        }
        checkGrid(inputs, outputs);
        report.append("arcane layout and replacement amounts passed\n");
    }

    private void checkEncoding() throws IOException {
        counter.matches = 0;
        transfer(crafting(false));
        require(!terminal.hasArcaneLayout(), "arcane layout leaked into crafting");
        require(counter.matches == (BASELINE ? SIZE + 2 : 1), "full switch matches " + counter.matches);
        checkResult(Items.apple, 3);
        for (int i = 9; i < SIZE; i++) checkStack(
            container.inputsSync.get()
                .getAEStackInSlot(i),
            null,
            i);
        require(
            container.outputsSync.get()
                .isEmpty(),
            "stale processing output");
        var patterns = terminal.getInventoryByName("pattern");
        patterns.setInventorySlotContents(
            0,
            AEApi.instance()
                .definitions()
                .materials()
                .blankPattern()
                .maybeStack(3)
                .get());
        transfer(crafting(true));
        ItemStack encoded = container.getEncodedPatternOutput();
        require(encoded != null && patterns.getStackInSlot(0).stackSize == 2, "automatic encoding");
        NBTTagCompound nbt = encoded.getTagCompound();
        require(
            nbt.getBoolean("crafting") && nbt.getTagList("in", 10)
                .tagCount() == 9,
            "encoded shape");
        checkStack(
            IAEStack.fromNBTGeneric(
                nbt.getTagList("out", 10)
                    .getCompoundTagAt(0)),
            item(Items.apple, 3),
            0);
        require(
            container.inputsSync.get()
                .getSizeInventory() == SIZE
                && container.outputsSync.get()
                    .getSizeInventory() == SIZE,
            "logical size leaked");
        container.detectAndSendChanges();
        report.append("mode switches, high slots, fluids, category, auto-encode and restored sync size passed\n");
    }

    private void checkResult(Item item, int size) {
        ItemStack result = resultSlot.getStack();
        require(
            result != null && result.getItem() == item && result.stackSize == size,
            "unexpected crafting result " + result);
    }

    private void checkGrid(IAEStack<?>[] inputs, IAEStack<?>[] outputs) {
        NBTTagCompound persisted = tag.getCompoundTag("pattern_ex");
        IAEStackInventory savedInputs = new IAEStackInventory(null, SIZE, StorageName.CRAFTING_INPUT);
        IAEStackInventory savedOutputs = new IAEStackInventory(null, SIZE, StorageName.CRAFTING_OUTPUT);
        savedInputs.readFromNBT(persisted, "craftingGrid");
        savedOutputs.readFromNBT(persisted, "outputList");
        for (int slot = 0; slot < SIZE; slot++) {
            checkStack(
                container.inputsSync.get()
                    .getAEStackInSlot(slot),
                inputs[slot],
                slot);
            checkStack(
                container.outputsSync.get()
                    .getAEStackInSlot(slot),
                outputs[slot],
                slot);
            checkStack(savedInputs.getAEStackInSlot(slot), inputs[slot], slot);
            checkStack(savedOutputs.getAEStackInSlot(slot), outputs[slot], slot);
        }
    }

    private static void checkStack(IAEStack<?> actual, IAEStack<?> expected, int slot) {
        require(
            actual == null ? expected == null
                : expected != null && actual.isSameType((Object) expected)
                    && actual.getStackSize() == expected.getStackSize(),
            "stack or amount mismatch at " + slot);
    }

    private static RecipeTransferPayload crafting(boolean encode) {
        IAEStack<?>[] inputs = new IAEStack<?>[9];
        for (int i = 0; i < 9; i += 2) inputs[i] = item(Items.poisonous_potato, 12);
        return new RecipeTransferPayload(true, encode, 4, false, inputs, null);
    }

    private static IAEStack<?> item(Item item, int count) {
        return AEItemStack.create(new ItemStack(item, count));
    }

    private void transfer(RecipeTransferPayload payload) throws IOException {
        send(container.transferRecipeAction, RecipeTransferPayload.CODEC, payload);
    }

    private void switchMode(boolean crafting) throws IOException {
        ByteBuf packet = Unpooled.buffer(1);
        try {
            packet.writeBoolean(crafting);
            container.craftingModeSync.readIncoming(SyncEndpoint.CLIENT, SyncMode.FULL, packet);
            require(container.isCraftingMode() == crafting && terminal.isCraftingRecipe() == crafting, "mode sync");
        } finally {
            packet.release();
        }
    }

    private void replace(IAEStack<?> from, IAEStack<?> to) throws IOException {
        send(
            container.replaceRecipeIngredientAction,
            RecipeIngredientReplacement.CODEC,
            new RecipeIngredientReplacement(from, to));
    }

    private static <T> void send(ActionHandler<T> action, StreamCodec<T> codec, T value) throws IOException {
        ByteBuf packet = Unpooled.buffer();
        try {
            codec.write(packet, value);
            action.readIncoming(SyncEndpoint.CLIENT, SyncMode.FULL, packet);
            require(!packet.isReadable(), "unread action payload");
        } finally {
            packet.release();
        }
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    private static final class CountingTag extends NBTTagCompound {

        private int writes;

        @Override
        public void setTag(String key, NBTBase value) {
            if ("pattern_ex".equals(key)) writes++;
            super.setTag(key, value);
        }
    }

    // In AE2 1104 getAndUpdateOutput writes cOut exactly once after each CraftingManager lookup.
    private static final class OutputCounter implements IAEAppEngInventory {

        private int matches;

        @Override
        public void saveChanges() {}

        @Override
        public void onChangeInventory(IInventory inv, int slot, InvOperation op, ItemStack oldStack,
            ItemStack newStack) {
            if (op == InvOperation.setInventorySlotContents) matches++;
        }
    }
}
