package com.xyp.gtneverreset.qa;

import java.io.File;
import java.lang.reflect.Field;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Future;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.api.mixinHelper.CraftingMonitorScreen;
import com.xyp.gtneverreset.client.gui.crafting.CraftingMonitorTooltip;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.crafting.batch.BatchDispatchState;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchLimit;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchRequirement;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.LimitingFactor;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.MediumStrategy;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlannerImpl;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.Machine;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.MachineDetails;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.Position;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.Result;
import com.xyp.gtneverreset.common.packet.CraftingMonitorSnapshotPacket.StatusDetails;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.client.gui.implementations.GuiCraftingCPU;
import appeng.container.implementations.CraftingCpuEntry;
import appeng.core.sync.GuiBridge;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.IGridProxyable;
import appeng.tile.crafting.TileCraftingTile;
import appeng.tile.misc.TileInterface;
import appeng.tile.storage.TileDrive;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;
import io.netty.buffer.Unpooled;

@Mod(
    modid = "gtnrcraftingmonitorqa",
    name = "GTNR Crafting Monitor QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class CraftingMonitorChecks {

    private static final int YIELD = 6;
    private static final int DURATION = 1_200;
    private static final int ASSEMBLY_CRAFTS = 16;

    private volatile Phase phase = Phase.PREPARE;
    private volatile Throwable failure;
    private TileCraftingTile cpuTile;
    private TileInterface provider;
    private BaseMetaTileEntity assemblyTile;
    private Assembly assembly = Assembly.SUPER;
    private int assemblyTicks;
    private volatile String assemblyClient = "";
    private BaseMetaTileEntity machineTile;
    private MTEBasicMachine machine;
    private ICraftingCPU cpu;
    private ICraftingGrid crafting;
    private IMEMonitor<IAEItemStack> storage;
    private Future<ICraftingJob> plan;
    private ICraftingLink link;
    private boolean launched;
    private boolean finished;
    private int clientTicks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!Boolean.getBoolean("gtnr.crafting.monitor.qa")) return;
        checkBatchLimits();
        checkSnapshotCodec();
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null || !GregTechAPI.sFullLoadFinished) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            switch (phase) {
                case PREPARE -> prepare(player);
                case DISPATCH -> dispatch(player);
                case RUNNING -> machineTile.setStoredEU(machine.maxEUStore());
                case PAUSE -> pauseMachine();
                case DISABLED -> machineTile.setStoredEU(machine.maxEUStore());
                case COMPLETE_BATCH -> completeBatch();
                case PREPARE_ASSEMBLY -> prepareAssembly(player);
                case SUBMIT_ASSEMBLY -> submitAssembly(player);
                case ENABLE_ASSEMBLY -> enableAssembly();
                case ASSEMBLY_BLOCKED, ASSEMBLY_ACCEPTED -> watchAssembly(player);
                case SWITCH_ASSEMBLY -> switchAssembly();
                default -> {}
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (!launched
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen != null && mc.currentScreen.getClass()
                    .getName()
                    .equals("galaxyspace.core.gui.GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "crafting-monitor-" + System.currentTimeMillis(),
                    "Crafting Monitor QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (failure != null) throw new AssertionError("server fixture failed", failure);
            if (mc.thePlayer != null) require(++clientTicks < 2_400, "client fixture timed out at " + phase);
            else require(clientTicks == 0, "client disconnected at " + phase);
            if ((phase == Phase.ASSEMBLY_BLOCKED || phase == Phase.ASSEMBLY_ACCEPTED) && clientTicks % 80 == 0)
                report("client " + phase + ", screen " + mc.currentScreen + ", " + assemblyClient);
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void draw(GuiScreenEvent.DrawScreenEvent.Pre event) {
        Phase drawing = phase;
        if (finished || !(event.gui instanceof GuiCraftingCPU gui) || !(gui instanceof CraftingMonitorScreen screen))
            return;
        ItemStack hovered = switch (drawing) {
            case RUNNING, DISABLED -> new ItemStack(Items.book);
            case BLOCKED -> new ItemStack(Items.leather);
            case ASSEMBLY_BLOCKED, ASSEMBLY_ACCEPTED -> assemblyOutput().getItemStack();
            default -> null;
        };
        if (hovered == null) return;
        try {
            // Supply native cell coordinates to the real draw path without moving the desktop cursor.
            int visibleIndex = visibleIndex(gui, hovered);
            boolean tracing = drawing == Phase.ASSEMBLY_BLOCKED || drawing == Phase.ASSEMBLY_ACCEPTED;
            if (tracing) assemblyClient = "visibleIndex " + visibleIndex;
            if (visibleIndex < 0) return;
            event.setCanceled(true);
            int columns = intField(null, GuiCraftingCPU.class, "ITEMS_PER_ROW");
            int cellWidth = intField(null, GuiCraftingCPU.class, "SECTION_LENGTH") + 1;
            int cellHeight = intField(null, GuiCraftingCPU.class, "SECTION_HEIGHT");
            int hoverX = intField(gui, GuiContainer.class, "guiLeft") + 26 + (visibleIndex % columns) * cellWidth;
            int hoverY = intField(gui, GuiContainer.class, "guiTop") + 26 + (visibleIndex / columns) * cellHeight;
            gui.drawScreen(hoverX, hoverY, event.renderPartialTicks);
            CraftingMonitorTooltip monitor = screen.gtnr$craftingMonitor();
            var status = (StatusDetails) field(monitor, CraftingMonitorTooltip.class, "statusDetails");
            if (tracing) assemblyClient += ", status " + status
                + ", rows "
                + field(monitor, CraftingMonitorTooltip.class, "machines");
            if (field(monitor, CraftingMonitorTooltip.class, "card") == null) return;
            if (drawing == Phase.BLOCKED) {
                if (status == null || status.dispatchReason() != Reason.NO_TARGETS) return;
                require(
                    status.jobPercent() > 0 && status.jobPercent() < 100,
                    "CPU counted delivered intermediate output");
                screenshot("crafting-monitor-blocked.png");
                phase = Phase.PREPARE_ASSEMBLY;
                return;
            }
            if (drawing == Phase.ASSEMBLY_BLOCKED) {
                if (status == null || status.dispatchReason() != Reason.PROVIDER_DISABLED) return;
                require(status.batchLimit() == null, "a refused handoff must not report a batch");
                screenshot(assemblyScreenshot("disabled"));
                phase = Phase.ENABLE_ASSEMBLY;
                return;
            }
            if (drawing == Phase.ASSEMBLY_ACCEPTED) {
                if (status == null || status.dispatchReason() != null) return;
                if (assembly == Assembly.SUPER) {
                    if (status.batchLimit() == null) return;
                    require(
                        status.batchLimit()
                            .equals(new BatchLimit(1, ASSEMBLY_CRAFTS, LimitingFactor.Medium)),
                        "one native handoff must include all requested crafts");
                } else require(status.batchLimit() == null, "a one-craft job has no batch constraint");
                for (Object value : (List<?>) field(monitor, CraftingMonitorTooltip.class, "machines")) {
                    if (!(value instanceof Machine row) || row.provider() == null
                        || row.provider()
                            .x() != assemblyTile.xCoord
                        || row.provider()
                            .y() != assemblyTile.yCoord
                        || row.provider()
                            .z() != assemblyTile.zCoord
                        || row.machine() != null
                        || row.active()
                        || row.duration() != 0
                        || !row.details()
                            .hatchControllerUnavailable())
                        continue;
                    screenshot(assemblyScreenshot("accepted"));
                    if (assembly == Assembly.CROSS_RECIPE) finish(null);
                    else phase = Phase.SWITCH_ASSEMBLY;
                    return;
                }
                return;
            }
            for (Object value : (List<?>) field(monitor, CraftingMonitorTooltip.class, "machines")) {
                if (!(value instanceof Machine row) || row.machine() == null) continue;
                require(row.provider() != null, "real provider coordinates reached the client");
                require(
                    row.machine()
                        .x()
                        == row.provider()
                            .x() + 1,
                    "machine is the provider's real east neighbor");
                if (drawing == Phase.RUNNING && row.active() && row.progress() > 0 && row.duration() > 0) {
                    require(
                        BigInteger.valueOf(YIELD)
                            .equals(
                                row.details()
                                    .cycleOutput()),
                        "actual macerator batch yield in client snapshot: " + row.details());
                    screenshot("crafting-monitor-running.png");
                    phase = Phase.PAUSE;
                    return;
                }
                if (drawing == Phase.DISABLED && row.details()
                    .workDisabled()) {
                    screenshot("crafting-monitor-disabled.png");
                    phase = Phase.COMPLETE_BATCH;
                    return;
                }
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void prepare(EntityPlayerMP player) {
        if (provider == null) {
            buildNetwork(player);
            return;
        }
        var node = provider.getActionableNode();
        IGrid grid = node == null ? null : node.getGrid();
        if (grid == null || !provider.getProxy()
            .isActive()) return;
        crafting = grid.getCache(ICraftingGrid.class);
        if (crafting.getCpus()
            .isEmpty()) return;
        IAEItemStack output = AEItemStack.create(new ItemStack(Items.book, YIELD));
        if (crafting.getCraftingFor(output, null, 0, player.worldObj)
            .isEmpty()) {
            provider.getInterfaceDuality()
                .updateCraftingList();
            return;
        }
        IAEItemStack finalOutput = AEItemStack.create(new ItemStack(Items.leather));
        if (crafting.getCraftingFor(finalOutput, null, 0, player.worldObj)
            .isEmpty()) return;
        cpu = crafting.getCpus()
            .iterator()
            .next();
        storage = grid.<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        require(
            storage.injectItems(
                AEItemStack.create(new ItemStack(Items.name_tag)),
                Actionable.MODULATE,
                new MachineSource(provider)) == null,
            "real storage accepted recipe input");
        plan = crafting.beginCraftingJob(player.worldObj, grid, new PlayerSource(player, provider), finalOutput, null);
        phase = Phase.DISPATCH;
    }

    private void buildNetwork(EntityPlayerMP player) {
        int x = MathHelper.floor_double(player.posX) + 1;
        int y = MathHelper.floor_double(player.posY) + 1;
        int z = MathHelper.floor_double(player.posZ);
        World world = player.worldObj;
        var definitions = AEApi.instance()
            .definitions();
        var blocks = definitions.blocks();
        place(world, x, y, z, blocks.energyCellCreative());
        place(world, x + 1, y, z, blocks.drive());
        TileDrive drive = (TileDrive) world.getTileEntity(x + 1, y, z);
        drive.getInternalInventory()
            .setInventorySlotContents(
                0,
                definitions.items()
                    .cell1k()
                    .maybeStack(1)
                    .get());
        place(world, x + 2, y, z, blocks.craftingStorage1k());
        cpuTile = (TileCraftingTile) world.getTileEntity(x + 2, y, z);
        place(world, x + 3, y, z, blocks.iface());
        provider = (TileInterface) world.getTileEntity(x + 3, y, z);
        provider.setSide(ForgeDirection.WEST);
        world.setBlock(x + 4, y, z, GregTechAPI.sBlockMachines, 0, 3);
        machineTile = (BaseMetaTileEntity) world.getTileEntity(x + 4, y, z);
        machineTile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Machine_LV_Macerator.get(1)
                .getItemDamage());
        machineTile.setFrontFacing(ForgeDirection.NORTH);
        machineTile.enableWorking();
        machine = (MTEBasicMachine) machineTile.getMetaTileEntity();
        GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.name_tag))
            .itemOutputs(new ItemStack(Items.book, YIELD))
            .duration(DURATION)
            .eut(2)
            .addTo(RecipeMaps.maceratorRecipes);
        provider.getPatterns()
            .setInventorySlotContents(
                0,
                processingPattern(new ItemStack(Items.name_tag), new ItemStack(Items.book, YIELD)));
        ItemStack overloaded = GTNRItemList.OverloadedWirelessPatternProvider.get(1);
        world.setBlock(x + 1, y, z + 1, Block.getBlockFromItem(overloaded.getItem()), overloaded.getItemDamage(), 3);
        var storageProvider = (TileEntityOverloadedProvider) world.getTileEntity(x + 1, y, z + 1);
        storageProvider.setInventorySlotContents(
            0,
            processingPattern(new ItemStack(Items.book, YIELD), new ItemStack(Items.leather)));
    }

    private void dispatch(EntityPlayerMP player) throws Exception {
        machineTile.setStoredEU(machine.maxEUStore());
        if (link == null) {
            if (!plan.isDone()) return;
            ICraftingJob job = plan.get();
            require(!job.isSimulation(), "native AE CPU calculated a real plan");
            link = crafting.submitJob(job, null, cpu, false, new PlayerSource(player, provider));
            require(link != null, "native AE CPU accepted the plan");
            return;
        }
        require(!link.isCanceled(), "native AE job was canceled");
        if (!machineTile.isActive() || machineTile.getProgress() <= 0 || machineTile.getMaxProgress() <= 0) return;
        // Start the live screen part at a visible fraction of the already-running real recipe.
        machine.mProgresstime = machineTile.getMaxProgress() / 3;
        Platform.openGUI(player, cpuTile, ForgeDirection.UP, GuiBridge.GUI_CRAFTING_CPU);
        phase = Phase.RUNNING;
    }

    private void pauseMachine() {
        machineTile.disableWorking();
        phase = Phase.DISABLED;
    }

    private void completeBatch() {
        machineTile.enableWorking();
        machineTile.setStoredEU(machine.maxEUStore());
        if (machine.mMaxProgresstime > 0) {
            machine.mProgresstime = machine.mMaxProgresstime - 1;
            return;
        }
        int slot = machine.getOutputSlot();
        ItemStack product = machineTile.getStackInSlot(slot);
        if (product == null) return;
        require(product.getItem() == Items.book && product.stackSize == YIELD, "real macerator completed its batch");
        require(
            storage.injectItems(AEItemStack.create(product), Actionable.MODULATE, new MachineSource(provider)) == null,
            "ME network accepted the actual GT intermediate output");
        machineTile.setInventorySlotContents(slot, null);
        phase = Phase.BLOCKED;
    }

    private void prepareAssembly(EntityPlayerMP player) {
        if (assemblyTile == null) {
            ((CraftingCPUCluster) cpu).cancel();
            buildAssembly(player.worldObj);
            return;
        }
        IAEItemStack output = assemblyOutput();
        var proxy = ((IGridProxyable) assemblyTile.getMetaTileEntity()).getProxy();
        var node = proxy.getNode();
        IGrid grid = provider.getActionableNode()
            .getGrid();
        boolean onGrid = node != null && node.getGrid() == grid;
        boolean published = !crafting.getCraftingFor(output, null, 0, player.worldObj)
            .isEmpty();
        if (cpu.isBusy() || !onGrid || !proxy.isActive() || !published) {
            if (assemblyTicks++ % 80 == 0) report(
                assembly + " setup, busy "
                    + cpu.isBusy()
                    + ", same grid "
                    + onGrid
                    + ", active "
                    + proxy.isActive()
                    + ", published "
                    + published);
            require(assemblyTicks < 240, "assembly did not publish on the fixture grid: " + assembly);
            return;
        }
        assemblyTile.disableWorking();
        IAEItemStack input = AEItemStack.create(assemblyInput());
        if (assembly == Assembly.SUPER) {
            input.setStackSize(ASSEMBLY_CRAFTS);
            output.setStackSize(ASSEMBLY_CRAFTS);
        }
        require(
            storage.injectItems(input, Actionable.MODULATE, new MachineSource(provider)) == null,
            "real storage accepted the assembly pattern input");
        plan = crafting.beginCraftingJob(
            player.worldObj,
            provider.getActionableNode()
                .getGrid(),
            new PlayerSource(player, provider),
            output,
            null);
        phase = Phase.SUBMIT_ASSEMBLY;
    }

    private void buildAssembly(World world) {
        int x = cpuTile.xCoord - 2;
        int y = cpuTile.yCoord;
        int z = cpuTile.zCoord + 1;
        ItemStack hatch = switch (assembly) {
            case SUPER -> GTNRItemList.SuperMTEHatchCraftingInputME.get(1);
            case NATIVE -> ItemList.Hatch_CraftingInput_Bus_ME_ItemOnly.get(1);
            case CIRCUIT -> GTNRItemList.CircuitMEPatternBuffer.get(1);
            case CROSS_RECIPE -> GTNRItemList.CrossRecipeMEPatternBuffer.get(1);
        };
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        assemblyTile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        assemblyTile.setInitialValuesAsNBT(null, (short) hatch.getItemDamage());
        assemblyTile.setFrontFacing(ForgeDirection.NORTH);
        assemblyTile.enableWorking();
        ItemStack pattern = processingPattern(assemblyInput(), assemblyOutput().getItemStack());
        if (assembly == Assembly.CIRCUIT) pattern.getTagCompound()
            .setInteger(CircuitPatternCodec.CIRCUIT, 4);
        if (assembly == Assembly.CROSS_RECIPE)
            PatternRecipeMap.write(pattern, RecipeMaps.maceratorRecipes.unlocalizedName);
        if (assemblyTile.getMetaTileEntity() instanceof SuperMTEHatchCraftingInputME superAssembly) {
            superAssembly.getPatterns()
                .setInventorySlotContents(0, pattern);
        } else {
            ((MTEHatchCraftingInputME) assemblyTile.getMetaTileEntity()).getPatterns()
                .setInventorySlotContents(0, pattern);
        }
    }

    private void submitAssembly(EntityPlayerMP player) throws Exception {
        if (!plan.isDone()) return;
        ICraftingJob job = plan.get();
        require(!job.isSimulation(), "native AE CPU calculated the assembly job");
        link = crafting.submitJob(job, null, cpu, false, new PlayerSource(player, provider));
        require(link != null, "native AE CPU accepted the assembly job");
        Platform.openGUI(player, cpuTile, ForgeDirection.UP, GuiBridge.GUI_CRAFTING_CPU);
        assemblyTicks = 0;
        report("submitted " + assembly + " with CPU job " + link.getCraftingID());
        phase = Phase.ASSEMBLY_BLOCKED;
    }

    private void enableAssembly() {
        var cluster = (CraftingCPUCluster) cpu;
        IAEItemStack output = assemblyOutput();
        if (!assemblyTile.isAllowedToWork()) {
            require(
                cluster.getStackAmount(output, CraftingItemList.ACTIVE) == 0,
                "disabled hatch has not accepted input");
            assemblyTile.enableWorking();
            return;
        }
        if (cluster.getStackAmount(output, CraftingItemList.ACTIVE) == 0) return;
        require(CraftingDispatchDiagnostics.find(cluster, output) == null, "assembly acceptance clears rejection");
        if (assembly == Assembly.SUPER) {
            // Keep the first real handoff visible until the client's next status request.
            cluster.setSuspended(true);
            require(
                new BatchLimit(1, ASSEMBLY_CRAFTS, LimitingFactor.Medium)
                    .equals(CraftingDispatchDiagnostics.findLimit(cluster, output)),
                "single-copy dispatch uses the original pending quantity");
            require(
                CraftingDispatchDiagnostics.findLimit(cluster, AEItemStack.create(assemblyInput())) == null,
                "another item cannot inherit the output's batch limit");
        }
        ItemStack expected = assemblyInput();
        int buffered = 0;
        var inventories = ((IDualInputHatch) assemblyTile.getMetaTileEntity()).inventories();
        while (inventories.hasNext()) {
            for (ItemStack stack : inventories.next()
                .getItemInputs()) {
                if (stack != null && expected.isItemEqual(stack)) buffered += stack.stackSize;
            }
        }
        require(buffered == 1, "real assembly buffered exactly one delivered input");
        assemblyTicks = 0;
        report(assembly + " received one input and cleared rejection");
        phase = Phase.ASSEMBLY_ACCEPTED;
    }

    private void watchAssembly(EntityPlayerMP player) {
        if (assemblyTicks++ % 80 == 0) {
            var cluster = (CraftingCPUCluster) cpu;
            IAEItemStack output = assemblyOutput();
            report(
                assembly + " "
                    + phase
                    + ", allowed "
                    + assemblyTile.isAllowedToWork()
                    + ", same link "
                    + (cluster.getLastCraftingLink() == link)
                    + ", pending "
                    + cluster.getStackAmount(output, CraftingItemList.PENDING)
                    + ", active "
                    + cluster.getStackAmount(output, CraftingItemList.ACTIVE)
                    + ", rejection "
                    + CraftingDispatchDiagnostics.find(cluster, output)
                    + ", container "
                    + player.openContainer.getClass()
                        .getSimpleName());
        }
        require(assemblyTicks < 240, "assembly tooltip did not settle: " + assembly + " " + assemblyClient);
    }

    private void switchAssembly() {
        var cluster = (CraftingCPUCluster) cpu;
        cluster.cancel();
        require(CraftingDispatchDiagnostics.findLimit(cluster, assemblyOutput()) == null, "cancel clears batch hints");
        cluster.setSuspended(false);
        assemblyTile.getWorldObj()
            .setBlockToAir(assemblyTile.xCoord, assemblyTile.yCoord, assemblyTile.zCoord);
        assembly = Assembly.values()[assembly.ordinal() + 1];
        assemblyTile = null;
        assemblyTicks = 0;
        phase = Phase.PREPARE_ASSEMBLY;
    }

    private ItemStack assemblyInput() {
        return new ItemStack(switch (assembly) {
            case SUPER -> Items.stick;
            case NATIVE -> Items.flint;
            case CIRCUIT -> Items.paper;
            case CROSS_RECIPE -> Items.snowball;
        });
    }

    private IAEItemStack assemblyOutput() {
        return AEItemStack.create(new ItemStack(switch (assembly) {
            case SUPER -> Items.blaze_powder;
            case NATIVE -> Items.arrow;
            case CIRCUIT -> Items.feather;
            case CROSS_RECIPE -> Items.clay_ball;
        }));
    }

    private String assemblyScreenshot(String state) {
        return "crafting-monitor-" + assembly.name()
            .toLowerCase(java.util.Locale.ROOT)
            .replace('_', '-') + "-assembly-" + state + ".png";
    }

    private static void report(String message) {
        System.out.println("[crafting-monitor-qa] " + message);
    }

    private static int visibleIndex(GuiCraftingCPU gui, ItemStack target) throws ReflectiveOperationException {
        Object state = field(gui, GuiCraftingCPU.class, "visualState");
        List<?> entries = (List<?>) field(state, state.getClass(), "filteredEntries");
        for (int index = 0; index < entries.size(); index++) {
            if (entries.get(index) instanceof CraftingCpuEntry entry && entry.getStack() instanceof IAEItemStack item
                && target.isItemEqual(item.getItemStack())) return index;
        }
        return -1;
    }

    private static ItemStack processingPattern(ItemStack input, ItemStack output) {
        ItemStack pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        NBTTagCompound data = new NBTTagCompound();
        NBTTagList inputs = new NBTTagList();
        NBTTagList outputs = new NBTTagList();
        inputs.appendTag(
            AEItemStack.create(input)
                .toNBTGeneric());
        outputs.appendTag(
            AEItemStack.create(output)
                .toNBTGeneric());
        data.setTag("in", inputs);
        data.setTag("out", outputs);
        data.setBoolean("crafting", false);
        pattern.setTagCompound(data);
        return pattern;
    }

    private static void place(World world, int x, int y, int z, ITileDefinition definition) {
        ItemStack stack = definition.maybeStack(1)
            .get();
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private static int intField(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
        return (Integer) field(owner, type, name);
    }

    private static Object field(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static void screenshot(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", name)), "monitor screenshot was written");
    }

    private static void checkBatchLimits() {
        checkBatch(16, 16, 16, 16, null);
        checkBatch(4, 4, 16, 16, new BatchLimit(4, 16, LimitingFactor.PhysicalInput));
        checkBatch(4, 1, 16, 16, new BatchLimit(1, 16, LimitingFactor.Operations));
        checkBatch(12, 10, 3, 8, new BatchLimit(3, 16, LimitingFactor.Material));
        checkBatch(12, 10, 8, 2, new BatchLimit(2, 16, LimitingFactor.Energy));
        long[] remaining = { 2 };
        var nativeState = new BatchDispatchState(null, () -> remaining[0], null, MediumStrategy.Native);
        require(
            new BatchLimit(1, 2, LimitingFactor.Medium).equals(nativeState.acceptedLimit()),
            "native dispatch without expanded inputs");
        remaining[0]--;
        require(nativeState.acceptedLimit() == null, "the last native craft has no limitation");
    }

    private static void checkBatch(long physical, int operations, long stock, int power, BatchLimit expected) {
        long[] remaining = { 16 };
        var planner = new CraftingBatchPlannerImpl();
        var state = new BatchDispatchState(
            null,
            () -> remaining[0],
            value -> remaining[0] = value,
            MediumStrategy.Batch);
        long requested = Math.min(physical, operations);
        var plan = planner.planRequirements(
            requested,
            MediumStrategy.Batch,
            List.of(new BatchRequirement("test", 1, stock, 1)),
            new long[] { 6 },
            amount -> Math.min(amount, power));
        state.resetForPlan(plan, physical, requested);
        if (plan.isBatched()) {
            require(state.acceptedLimit() == null, "cannot report an uncommitted batch");
            state.complete(planner.commit(plan, true, remaining[0], operations));
        }
        require(java.util.Objects.equals(expected, state.acceptedLimit()), "batch reason " + expected);
        state.reject();
        require(state.acceptedLimit() == null, "cannot report a rejected batch");
    }

    private static void checkSnapshotCodec() {
        Position location = new Position(0, 1, 2, 3);
        Machine old = new Machine("Machine", location, location, 30, 90, 3, "", true, true, true);
        var details = new MachineDetails(
            BigInteger.ONE.shiftLeft(80),
            BigInteger.ONE.shiftLeft(70),
            3,
            2,
            true,
            true,
            true);
        Machine modern = new Machine("Machine", location, location, 30, 90, 3, "", true, true, true, details);
        var status = new StatusDetails(58, Reason.NO_TARGETS);
        var buffer = Unpooled.buffer();
        try {
            new CraftingMonitorSnapshotPacket(5, 8, List.of(old), Result.STATUS, null).toBytes(buffer);
            var decoded = new CraftingMonitorSnapshotPacket();
            decoded.fromBytes(buffer);
            require(
                decoded.details() == null && decoded.machines()
                    .equals(List.of(old)),
                "legacy snapshot round trip");
            buffer.clear();
            new CraftingMonitorSnapshotPacket(5, 8, List.of(modern), status).toBytes(buffer);
            decoded.fromBytes(buffer);
            require(
                status.equals(decoded.details()) && decoded.machines()
                    .equals(List.of(modern)),
                "extended snapshot round trip with huge quantities, machine states and dispatch cause");
            buffer.clear();
            var both = new StatusDetails(
                75,
                Reason.WORK_QUEUE_FULL,
                new BatchLimit(31, Long.MAX_VALUE, LimitingFactor.Energy));
            new CraftingMonitorSnapshotPacket(5, 9, List.of(), both).toBytes(buffer);
            decoded.fromBytes(buffer);
            require(both.equals(decoded.details()), "a later rejection and the last accepted batch can coexist");
            buffer.setLong(buffer.writerIndex() - Long.BYTES, 31);
            buffer.readerIndex(0);
            try {
                decoded.fromBytes(buffer);
                throw new AssertionError("accepted an invalid batch size");
            } catch (IllegalArgumentException expected) {}
        } finally {
            buffer.release();
        }
    }

    private static void require(boolean check, String message) {
        if (!check) throw new AssertionError(message);
    }

    private void finish(Throwable error) {
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("result.txt"), error == null ? "PASS" : "FAIL " + phase + " " + error);
            Field running = Minecraft.class.getDeclaredField("running");
            running.setAccessible(true);
            running.setBoolean(Minecraft.getMinecraft(), false);
        } catch (Exception secondary) {
            secondary.printStackTrace();
            FMLCommonHandler.instance()
                .exitJava(1, true);
        }
    }

    private enum Phase {
        PREPARE,
        DISPATCH,
        RUNNING,
        PAUSE,
        DISABLED,
        COMPLETE_BATCH,
        BLOCKED,
        PREPARE_ASSEMBLY,
        SUBMIT_ASSEMBLY,
        ASSEMBLY_BLOCKED,
        ENABLE_ASSEMBLY,
        ASSEMBLY_ACCEPTED,
        SWITCH_ASSEMBLY
    }

    private enum Assembly {
        SUPER,
        NATIVE,
        CIRCUIT,
        CROSS_RECIPE
    }
}
