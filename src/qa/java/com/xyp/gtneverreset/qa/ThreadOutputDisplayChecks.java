package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.GuiContainerWrapper;
import com.cleanroommc.modularui.widgets.DynamicSyncedWidget;
import com.cleanroommc.modularui.widgets.FluidDisplayWidget;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.util.GTUtility;

@Mod(
    modid = "gtnrthreadoutputqa",
    name = "Thread output display QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ThreadOutputDisplayChecks {

    private static final int Y = 80;
    private static final int DURATION = 1_000_000;
    private static final long T = 1_000_000_000_000L;
    private static final String SYNC_CLASS = "com.xyp.gtneverreset.common.gui.modularui.multiblock.RecipeThreadOutputSync";
    private static final long[][] EXPECTED = { { 1_234 * T, 12 * T, 7 * T, 42 }, { 2_500 * T, 32 * T, 9 * T, 19 } };
    private static final int ITEM_TYPES = 96;
    private static final int FLUID_TYPES = 48;
    private static final int TOTAL = ITEM_TYPES + FLUID_TYPES;
    private static final int TAG_BYTES = 704;
    private static final int PACKET_LIMIT = 24 * 1024;

    private final StringBuilder report = new StringBuilder();
    private volatile boolean ready, requestDense, captured, done;
    private boolean launched, injected, dense;
    private int serverTicks, clientTicks, frames, stage;
    private UniversalJointFactory factory;
    private BaseMetaTileEntity controller, energy, output;
    private List<NBTTagCompound> original;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END || !GregTechAPI.sFullLoadFinished) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (controller == null) prepare(player);
            if (++serverTicks > 1200) throw new AssertionError("timeout at scrolling stage " + stage);
            energy.setStoredEU(((MTEHatchEnergy) energy.getMetaTileEntity()).maxEUStore());
            if (serverTicks < 120) return;
            if (!injected) {
                var tasks = outputs();
                checkCodec(tasks);
                load(tasks);
                injected = true;
                return;
            }
            var tasks = factory.getRecipeThreadTasks();
            // Even the shorter job has >500,000 ticks left, far beyond this fixture's timeout.
            if (tasks.size() != 2 || tasks.stream()
                .anyMatch(RecipeThreadTask::isFinished))
                throw new AssertionError("fixture jobs changed or reached delivery");
            if (!ready && tasks.get(0)
                .getProgress() > 250_000) {
                require(factory.onRightclick(controller, player), "opened live Universal Joint Factory GUI");
                ready = true;
            } else if (requestDense && !dense) {
                require(original.equals(ledger()), "compact display left live ledgers unchanged");
                var stress = stressOutputs();
                checkDenseCodec(stress);
                load(stress);
                dense = true;
            } else if (captured) {
                controller.disableWorking();
                require(original.equals(ledger()), "scrolling did not alter live output ledgers");
                for (int slot = 0; slot < output.getSizeInventory(); slot++) {
                    if (output.getStackInSlot(slot) != null) throw new AssertionError("unexpected item output");
                }
                require(true, "jobs remain unfinished and output bus is empty");
                finish(null);
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void load(List<RecipeThreadTask> tasks) {
        controller.disableWorking();
        var state = new NBTTagCompound();
        factory.saveNBTData(state);
        var list = new NBTTagList();
        for (var task : tasks) list.appendTag(task.save());
        state.setTag("gtnrRecipeThreads", list);
        factory.loadNBTData(state);
        require(factory.checkStructure(true, controller), "factory remains formed after loading jobs");
        original = ledger();
        require(
            original.equals(
                tasks.stream()
                    .map(
                        t -> t.getOutputs()
                            .save())
                    .toList()),
            "loaded exact output ledgers");
        controller.enableWorking();
    }

    private List<NBTTagCompound> ledger() {
        return factory.getRecipeThreadTasks()
            .stream()
            .map(
                t -> t.getOutputs()
                    .save())
            .toList();
    }

    private void prepare(EntityPlayerMP player) {
        var world = player.worldObj;
        player.capabilities.allowFlying = player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(.5, Y, -3.5, 0, 0);
        controller = place(world, new int[3], GTNRMachineID.UniversalJointFactory.id);
        controller.setOwnerName(player.getCommandSenderName());
        controller.setOwnerUuid(player.getUniqueID());
        controller.disableWorking();
        factory = (UniversalJointFactory) controller.getMetaTileEntity();
        factory.fixAllIssues();
        factory.construct(new ItemStack(Items.stick), false);
        var ports = new ArrayList<int[]>();
        String[][] shape = MultiblockStructureLoader.load("universal_joint_factory");
        for (int z = 0; z < shape[0].length && ports.size() < 4; z++) {
            for (int y = shape.length - 1; y >= 0 && ports.size() < 4; y--) {
                String row = shape[y][z];
                for (int x = 0; x < row.length() && ports.size() < 4; x++) {
                    if (row.charAt(x) != 'X' && row.charAt(x) != 'Q') continue;
                    int[] position = new int[3];
                    factory.getExtendedFacing()
                        .getWorldOffset(new int[] { x - 24, y - 15, z }, position);
                    ports.add(position);
                }
            }
        }
        energy = place(
            world,
            ports.get(0),
            ItemList.Hatch_Energy_HV.get(1)
                .getItemDamage());
        place(
            world,
            ports.get(1),
            ItemList.Hatch_Input_Bus_LV.get(1)
                .getItemDamage());
        output = place(
            world,
            ports.get(2),
            ItemList.Hatch_Output_Bus_HV.get(1)
                .getItemDamage());
        place(
            world,
            ports.get(3),
            ItemList.Hatch_Maintenance.get(1)
                .getItemDamage());
        require(factory.checkStructure(true, controller), "physical Universal Joint Factory formed");
    }

    private static BaseMetaTileEntity place(World world, int[] at, int id) {
        int x = at[0], y = Y + at[1], z = at[2];
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private static ItemStack ingot(String name) {
        return new ItemStack(Items.iron_ingot).setStackDisplayName(name);
    }

    private static FluidStack water(String label) {
        var stack = new FluidStack(FluidRegistry.WATER, 1);
        if (label != null) {
            stack.tag = new NBTTagCompound();
            stack.tag.setString("variant", label);
        }
        return stack;
    }

    private static List<RecipeThreadTask> outputs() {
        var a = RecipeThreadOutputs.scaled(
            new ItemStack[] { new ItemStack(Items.diamond), ingot("Iron A"), ingot("Iron B"),
                new ItemStack(Items.redstone) },
            new long[] { 1_000 * T, 10 * T, 7 * T, 42 },
            new FluidStack[] { water(null), new FluidStack(FluidRegistry.LAVA, 1), water("A"), water("B") },
            new long[] { 2_000 * T, 30 * T, 4 * T, 19 },
            1);
        var b = RecipeThreadOutputs.scaled(
            new ItemStack[] { new ItemStack(Items.diamond), ingot("Iron A") },
            new long[] { 234 * T, 2 * T },
            new FluidStack[] { water(null), new FluidStack(FluidRegistry.LAVA, 1), water("A") },
            new long[] { 500 * T, 2 * T, 5 * T },
            1);
        return List.of(
            new RecipeThreadTask(0, 16, DURATION, 1, a, 250_000),
            new RecipeThreadTask(1, 24, 2 * DURATION, 1, b, 345_678));
    }

    private static List<RecipeThreadTask> stressOutputs() {
        var items = new ItemStack[ITEM_TYPES];
        var amounts = new long[ITEM_TYPES];
        var fluids = new FluidStack[FLUID_TYPES];
        var volumes = new long[FLUID_TYPES];
        for (int i = 0; i < ITEM_TYPES; i++) {
            items[i] = new ItemStack(Blocks.wool, 1, i % 16);
            items[i].setTagCompound(stressTag(i));
            amounts[i] = (i + 1) * T;
        }
        for (int i = 0; i < FLUID_TYPES; i++) {
            fluids[i] = new FluidStack(
                i % 2 == 0 ? FluidRegistry.WATER : FluidRegistry.LAVA,
                1,
                stressTag(ITEM_TYPES + i));
            volumes[i] = (ITEM_TYPES + i + 1) * T;
        }
        return List.of(
            new RecipeThreadTask(
                0,
                16,
                DURATION,
                1,
                RecipeThreadOutputs.scaled(items, amounts, new FluidStack[0], new long[0], 1),
                250_000),
            new RecipeThreadTask(
                1,
                24,
                DURATION,
                1,
                RecipeThreadOutputs.scaled(new ItemStack[0], new long[0], fluids, volumes, 1),
                345_678));
    }

    private static NBTTagCompound stressTag(int variant) {
        var tag = new NBTTagCompound();
        var noise = new byte[TAG_BYTES];
        new Random(0x6d55 + variant).nextBytes(noise);
        tag.setInteger("variant", variant);
        tag.setByteArray("noise", noise);
        return tag;
    }

    private void checkDenseCodec(List<RecipeThreadTask> tasks) throws Exception {
        var type = Class.forName(SYNC_CLASS);
        var encode = type.getDeclaredMethod("encode", List.class, int.class, int.class);
        var decode = type.getDeclaredMethod("decode", byte[].class);
        encode.setAccessible(true);
        decode.setAccessible(true);
        var limit = type.getDeclaredField("PACKET_LIMIT");
        limit.setAccessible(true);
        require(limit.getInt(null) == PACKET_LIMIT, "24 KiB fragment limit under Forge 32 KiB ceiling");
        var payload = (byte[]) encode.invoke(null, tasks, 1, Integer.MAX_VALUE);
        int fragments = (payload.length + PACKET_LIMIT - 1) / PACKET_LIMIT;
        require(
            payload.length > 50 * 1024,
            "one complete output list requires " + fragments + " packets for " + payload.length + " bytes");
        verifyDense((List<?>) decode.invoke(null, (Object) payload));
    }

    private void checkCodec(List<RecipeThreadTask> tasks) throws Exception {
        Class<?> type = Class.forName(SYNC_CLASS);
        var encode = type.getDeclaredMethod("encode", List.class, int.class, int.class);
        var decode = type.getDeclaredMethod("decode", byte[].class);
        encode.setAccessible(true);
        decode.setAccessible(true);
        verifyCompact((List<?>) decode.invoke(null, (Object) bytes(encode, tasks)));
        byte[] noise = new byte[48 * 1024];
        new Random(0x51a7).nextBytes(noise);
        var item = new ItemStack(Items.emerald);
        item.setTagCompound(new NBTTagCompound());
        item.getTagCompound()
            .setByteArray("large", noise);
        var fluid = water("heavy");
        fluid.tag.setByteArray("large", noise);
        var big = RecipeThreadOutputs.scaled(
            new ItemStack[] { item },
            new long[] { Long.MAX_VALUE },
            new FluidStack[] { fluid },
            new long[] { Long.MAX_VALUE },
            4);
        var before = big.save();
        var encoded = bytes(encode, List.of(new RecipeThreadTask(0, 1, DURATION, 1, big)));
        List<?> rows = (List<?>) decode.invoke(null, (Object) encoded);
        require(rows.size() == 2, "both oversized NBT icons represented");
        for (var row : rows) {
            require(
                Boolean.TRUE.equals(field(row, "stripped")) && BigInteger.valueOf(Long.MAX_VALUE)
                    .shiftLeft(2)
                    .equals(field(row, "amount")),
                "oversized NBT downgraded without changing amount");
        }
        require(before.equals(big.save()), "oversized NBT and quantities unchanged on server");
    }

    private byte[] bytes(Method encode, List<RecipeThreadTask> tasks) throws Exception {
        byte[] bytes = (byte[]) encode.invoke(null, tasks, 1, Integer.MAX_VALUE);
        require(
            bytes.length > 0 && bytes.length <= PACKET_LIMIT,
            "sync payload below Forge 32 KiB limit: " + bytes.length + " bytes");
        return bytes;
    }

    private static Object field(Object owner, String name) throws Exception {
        var field = owner.getClass()
            .getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private void verifyCompact(List<?> rows) throws Exception {
        require(rows.size() == 8, "eight outputs in one continuous list");
        double diamondRate = 1_000 * T * 20.0 / DURATION + 234 * T * 20.0 / (2 * DURATION);
        double waterRate = 2_000 * T * 20.0 / DURATION + 500 * T * 20.0 / (2 * DURATION);
        var items = List
            .of(new ItemStack(Items.diamond), ingot("Iron A"), ingot("Iron B"), new ItemStack(Items.redstone));
        var fluids = List.of(water(null), new FluidStack(FluidRegistry.LAVA, 1), water("A"), water("B"));
        boolean[] seen = new boolean[8];
        for (Object row : rows) {
            ItemStack item = (ItemStack) field(row, "item");
            FluidStack fluid = (FluidStack) field(row, "fluid");
            int slot = -1;
            for (int i = 0; i < 4; i++) {
                if (item != null && fluid == null && ItemStack.areItemStacksEqual(item, items.get(i))) slot = i;
                if (fluid != null && item == null && fluid.amount == 1 && fluid.isFluidEqual(fluids.get(i)))
                    slot = i + 4;
            }
            if (slot < 0 || seen[slot]) throw new AssertionError("unknown or duplicate item/fluid row " + row);
            seen[slot] = true;
            if (!BigInteger.valueOf(EXPECTED[slot / 4][slot % 4])
                .equals(field(row, "amount")))
                throw new AssertionError("amount mismatch at slot " + slot + ": " + field(row, "amount"));
            if (slot == 0) verifyRate(row, diamondRate);
            if (slot == 4) verifyRate(row, waterRate);
        }
        require(true, "different-duration rates added: diamonds " + diamondRate + "/s, water " + waterRate + " L/s");
        require(true, "identical outputs merged while distinct NBT remains separate");
    }

    private static void verifyRate(Object row, double expected) throws Exception {
        double actual = (double) field(row, "rate");
        if (!Double.isFinite(actual) || Math.abs(actual - expected) > expected * 1e-10)
            throw new AssertionError("expected rate " + expected + " but got " + actual);
    }

    private void verifyDense(List<?> rows) throws Exception {
        require(rows.size() == TOTAL, "all " + TOTAL + " output types received together");
        boolean[] seen = new boolean[TOTAL];
        for (var row : rows) {
            ItemStack item = (ItemStack) field(row, "item");
            FluidStack fluid = (FluidStack) field(row, "fluid");
            var tag = item == null ? fluid.tag : item.getTagCompound();
            if (tag == null || !tag.hasKey("variant")) throw new AssertionError("missing NBT variant");
            int variant = tag.getInteger("variant");
            if (variant < 0 || variant >= TOTAL || seen[variant])
                throw new AssertionError("invalid or duplicate variant " + variant);
            seen[variant] = true;
            if (variant < ITEM_TYPES
                && (item == null || item.stackSize != 1 || item.getItemDamage() != variant % 16 || fluid != null))
                throw new AssertionError("lost item " + variant);
            if (variant >= ITEM_TYPES && (fluid == null || fluid.amount != 1
                || fluid.getFluid() != (variant % 2 == 0 ? FluidRegistry.WATER : FluidRegistry.LAVA)
                || item != null)) throw new AssertionError("lost fluid " + variant);
            long amount = (variant + 1) * T;
            if (!stressTag(variant).equals(tag) || !BigInteger.valueOf(amount)
                .equals(field(row, "amount")) || Boolean.TRUE.equals(field(row, "stripped")))
                throw new AssertionError("lost data at " + variant);
            verifyRate(row, amount * 20.0 / DURATION);
        }
        require(true, "verified all NBT, quantities and rates");
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (done) {
            mc.shutdown();
            return;
        }
        try {
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "thread-display-" + System.currentTimeMillis(),
                    "Thread output QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (launched && ++clientTicks > 3600) throw new AssertionError("client timeout " + stage);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (done || !ready || captured || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiContainerWrapper gui) || ++frames < 35) return;
        try {
            var screen = gui.getScreen();
            var panel = screen.getMainPanel();
            var outputWidget = findOutputs(panel);
            if (outputWidget == null) return;
            var rows = (List<?>) field(outputWidget.getSyncHandler(), "current");
            boolean stress = stage >= 3;
            int total = stress ? TOTAL : 8;
            if (rows == null || rows.size() != total) return;
            var icons = new ArrayList<IWidget>();
            var text = new ArrayList<String>();
            collect(outputWidget, icons, text);
            if (icons.size() != total || text.size() < total * 2
                || icons.get(total - 1)
                    .getArea()
                    .isEmpty())
                return;
            icons.sort(java.util.Comparator.comparingInt(icon -> icon.getArea().y));
            var viewport = outputList(icons.get(0)).getScrollArea();
            var scroll = viewport.getScrollY();
            if (scroll == null || scroll.getScrollSize() <= viewport.height) return;
            int first = icons.get(0)
                .getArea().y - viewport.y;
            int last = icons.get(total - 1)
                .getArea().y - viewport.y;
            switch (stage) {
                case 0 -> {
                    verifyCompact(rows);
                    verifyWidgets(panel, icons, text, 4, 4);
                    var labels = String.join(" ", text);
                    report.append("Displayed labels: ")
                        .append(labels)
                        .append('\n');
                    require(
                        labels.contains(GTUtility.formatShortenedLong(1_234 * T))
                            && labels.contains(GTUtility.formatShortenedLong(12 * T)),
                        "GT shortened P and T labels");
                    require(
                        labels.contains("Iron A") && labels.contains("Iron B")
                            && labels.contains(GTUtility.appendRate(false, EXPECTED[0][2], true, DURATION)),
                        "native names and rates visible");
                    capture(mc, "compact");
                    scroll.scrollTo(viewport, first);
                }
                case 1 -> {
                    require(first == scroll.getScroll(), "first item at top of native listing");
                    capture(mc, "items");
                    scroll.scrollTo(viewport, scroll.getScrollSize());
                }
                case 2 -> {
                    require(
                        scroll.getScroll() > 0 && last - scroll.getScroll() < viewport.height
                            && last >= scroll.getScroll(),
                        "last fluid icon visible");
                    capture(mc, "fluids");
                    scroll.scrollTo(viewport, 0);
                    requestDense = true;
                }
                case 3 -> {
                    verifyDense(rows);
                    verifyWidgets(panel, icons, text, ITEM_TYPES, FLUID_TYPES);
                    require(first < viewport.height && last > viewport.height, "beginning of dense list visible");
                    capture(mc, "dense");
                    scroll.scrollTo(
                        viewport,
                        icons.get(TOTAL / 2)
                            .getArea().y - viewport.y);
                }
                case 4 -> {
                    require(
                        icons.get(TOTAL / 2)
                            .getArea().y - viewport.y == scroll.getScroll(),
                        "middle output at top of native listing");
                    capture(mc, "middle");
                    scroll.scrollTo(viewport, scroll.getScrollSize());
                }
                case 5 -> {
                    verifyDense(rows);
                    require(
                        last - scroll.getScroll() < viewport.height && last >= scroll.getScroll(),
                        "last row visible in native GT viewport");
                    capture(mc, "bottom");
                    scroll.scrollTo(viewport, 0);
                }
                case 6 -> {
                    require(scroll.getScroll() == 0 && first < viewport.height, "native list returned to top");
                    verifyDense(rows);
                    capture(mc, "return");
                    captured = true;
                }
                default -> throw new AssertionError("bad stage " + stage);
            }
            stage++;
            frames = 0;
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void capture(Minecraft mc, String view) {
        String file = "thread-outputs-" + view + ".png";
        ScreenShotHelper.saveScreenshot(new File("."), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", file)), "captured " + file);
    }

    private static ListWidget<?, ?> outputList(IWidget icon) {
        for (var widget = icon; widget != null; widget = widget.getParent()) {
            if (widget instanceof ListWidget<?, ?>list) return list;
        }
        throw new AssertionError("missing native scrollable terminal");
    }

    private static DynamicSyncedWidget<?> findOutputs(IWidget widget) {
        if (widget instanceof DynamicSyncedWidget<?>dynamic && dynamic.isSynced()
            && dynamic.getSyncHandler()
                .getClass()
                .getName()
                .equals(SYNC_CLASS))
            return dynamic;
        for (var child : widget.getChildren()) {
            var match = findOutputs(child);
            if (match != null) return match;
        }
        return null;
    }

    private static void collect(IWidget widget, List<IWidget> icons, List<String> labels) {
        if (widget instanceof ItemDisplayWidget || widget instanceof FluidDisplayWidget) icons.add(widget);
        if (widget instanceof TextWidget<?>label) labels.add(
            label.getKey()
                .get());
        for (var child : widget.getChildren()) collect(child, icons, labels);
    }

    private void verifyWidgets(IWidget panel, List<IWidget> icons, List<String> text, int items, int fluids) {
        require(
            icons.stream()
                .filter(ItemDisplayWidget.class::isInstance)
                .count() == items
                && icons.stream()
                    .filter(FluidDisplayWidget.class::isInstance)
                    .count() == fluids
                && text.size() == (items + fluids) * 2,
            "native GT widget counts: " + items + " items, " + fluids + " fluids, " + text.size() + " labels");
        require(
            find(panel, "gtnrOutputNext") == null && find(panel, "gtnrOutputPrev") == null
                && find(panel, "gtnrThreadOutputList") == null
                && find(panel, "gtnrOutput0") == null,
            "no custom grid, list or page controls");
        for (int i = 1; i < icons.size(); i++) {
            if (icons.get(i)
                .getArea().y
                <= icons.get(i - 1)
                    .getArea().y)
                throw new AssertionError("icons are not in a single vertical list at " + i);
        }
    }

    private static IWidget find(IWidget widget, String name) {
        if (name.equals(widget.getName())) return widget;
        for (IWidget child : widget.getChildren()) {
            var found = find(child, name);
            if (found != null) return found;
        }
        return null;
    }

    private void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        report.append("PASS ")
            .append(message)
            .append('\n');
        System.out.println("[thread-output-display] " + message);
    }

    private synchronized void finish(Throwable failure) {
        if (done) return;
        try {
            var trace = new StringWriter();
            if (failure != null) failure.printStackTrace(new PrintWriter(trace));
            Files.writeString(Path.of("verification-report.txt"), report + trace.toString());
            Files.writeString(Path.of("result.txt"), failure == null ? "PASS" : trace.toString());
        } catch (Exception error) {
            throw new RuntimeException(error);
        }
        done = true;
    }
}
