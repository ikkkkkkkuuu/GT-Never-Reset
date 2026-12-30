package com.xyp.gtneverreset.qa;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;

import javax.imageio.ImageIO;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import org.lwjgl.input.Keyboard;

import com.dreammaster.recipes.ShapedUniversalRecipe;
import com.glodblock.github.loader.ItemAndBlockHolder;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.client.gui.PatternRoutingPanel;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;
import com.xyp.gtneverreset.client.gui.QuickTerminalButtonTextures;
import com.xyp.gtneverreset.client.terminal.WirelessTerminalInputHandler;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.machine.multiblock.HadronCatalyticRefinery;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.me.AssemblerMatrixPatternState;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.CapacityCards;
import com.xyp.gtneverreset.common.me.routing.ProviderScore;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingSearch;
import com.xyp.gtneverreset.common.me.routing.RememberedChoices;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.ae2.Patterns;
import com.xyp.gtneverreset.common.me.routing.ae2.ProviderCompat;
import com.xyp.gtneverreset.common.me.routing.recipe.PatternContents;
import com.xyp.gtneverreset.common.packet.InterfacePatternTarget;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches;
import com.xyp.gtneverreset.common.terminal.TerminalPatternUpload;
import com.xyp.gtneverreset.common.terminal.WirelessTerminalSession;
import com.xyp.gtneverreset.compat.nei.TerminalNeiCrafting;
import com.xyp.gtneverreset.compat.thaumcraft.ArcaneWorkbenchPatterns;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;
import com.xyp.gtnrlib.client.input.KeyInjector;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SearchBoxMode;
import appeng.api.config.Settings;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.implementations.tiles.IWirelessAccessPoint;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IAEStackType;
import appeng.api.util.AEColor;
import appeng.api.util.IInterfaceViewable;
import appeng.client.gui.AEBaseGui;
import appeng.client.gui.IInterfaceTerminalPostUpdate;
import appeng.client.gui.implementations.GuiInterfaceTerminal;
import appeng.client.gui.implementations.GuiMEMonitorable;
import appeng.client.gui.implementations.GuiPatternTerm;
import appeng.client.gui.slots.VirtualMEMonitorableSlot;
import appeng.client.gui.slots.VirtualMEPinSlot;
import appeng.client.gui.widgets.GuiScrollbar;
import appeng.client.gui.widgets.MEGuiTextField;
import appeng.container.implementations.ContainerInterfaceTerminal;
import appeng.container.slot.AppEngSlot;
import appeng.container.slot.SlotRestrictedInput;
import appeng.core.AEConfig;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate.PacketEntry;
import appeng.crafting.v2.CraftingContext;
import appeng.helpers.InventoryAction;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.parts.PartPlacement;
import appeng.parts.misc.PartPatternRepeater;
import appeng.parts.p2p.PartP2PInterface;
import appeng.tile.crafting.TileMolecularAssembler;
import appeng.tile.misc.TileInterface;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.tile.networking.TileWireless;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import bartworks.API.recipe.BartWorksRecipeMaps;
import codechicken.nei.BookmarkContainerInfo;
import codechicken.nei.ItemPanels;
import codechicken.nei.NEIClientConfig;
import codechicken.nei.PositionedStack;
import codechicken.nei.bookmark.BookmarkItem;
import codechicken.nei.bookmark.BookmarkItem.BookmarkItemType;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiOverlayButton;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.Recipe;
import codechicken.nei.recipe.RecipePageManager;
import codechicken.nei.recipe.chain.RecipeChainMath;
import codechicken.nei.recipe.widget.RecipeWidget;
import codechicken.nei.scroll.ScrollContainer;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.common.items.ItemFluidDisplay;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;
import gregtech.common.tileentities.machines.multi.MTEElectricBlastFurnace;
import gregtech.nei.GTNEIDefaultHandler;

@Mod(
    modid = "quickterminalrenderqa",
    name = "Quick Terminal Render QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class QuickTerminalRenderChecks {

    private static final int SCROLL_MODE = 8;
    private static final int RECIPE_POOL_MODE = 9;
    private static final int FLUID_PROVIDER_MODE = 10;
    private static final int PANEL_LAYOUT_MODE = 11;
    private static final int NEI_RECIPE_BADGE_MODE = 12;
    private static final int FURNACE_PROVIDER_MODE = 13;
    private static final int PIN_SYNC_MODE = 14;
    private static final int PATTERN_REPLACEMENT_MODE = 15;
    private static final int BOOKMARK_MODE = 16;
    private static final int SEARCH_FOCUS_MODE = 17;
    private static final int ARCANE_PROVIDER_MODE = 18;
    private static final int AE2THING_FLUID_MODE = 19;
    private static final int GTNR_FLUID_MODE = 20;
    private static final int MATRIX_FLUID_MODE = 21;
    private static final String AE2THING_BUTTON = "com.asdflj.ae2thing.client.gui.widget.FluidSubstitutionButton";
    private static final String GTNR_BUTTON = "com.xyp.gtneverreset.client.terminal.FluidSubstitutionButton";
    private static final String ARCANE_TITLE = "有序奥术合成";
    private static final int RECIPE_POOL_TARGETS = 6;
    private static final String REMEMBERED_CHAMBER = "QA Remembered Chamber";
    private static final String BACKUP_SUFFIX = " - QA Backup";
    private static final String ALIASED_CHAMBER = "QA Chamber Alias";
    private static final int SCROLL_ENTRIES = 48;
    private static final int SLOTS_PER_ROW = 9;
    private static final boolean NEO_ECO_QA = Boolean.getBoolean("gtnr.quick.terminal.neoeco.qa");
    private static final String NEO_ECO_UPLOAD_BUTTON = "cn.dancingsnow.neoecoae.platform.ui.upload.PatternUploadButton";
    private static SuperMTEHatchCraftingInputME provider;
    private volatile List<List<PacketEntry>> updates;
    private volatile Throwable failure;
    private volatile int recipePoolFixtureStep;
    private volatile boolean checkedBloodAlchemy;
    private boolean missingArcaneCoreWarning;
    private boolean triedStaleUpload;
    private boolean triedStaleExtraction;
    private RecipePoolMatches matchesBeforeActionTimeout;
    private volatile int panelLayoutFixtureStep;
    private Future<ICraftingJob> pinPlan;
    private ICraftingCPU pinCpu;
    private int pinLayoutVersion;
    private int originalCraftingLimit;
    private TileWireless recipePoolAccess;
    private final List<PartP2PInterface> recipePoolTunnels = new ArrayList<>();
    private PartPatternRepeater providerRepeater;
    private PartPatternRepeater accessorRepeater;
    private TileDrive panelLayoutDrive;
    private TileInterface panelLayoutInterface;
    private TileMolecularAssembler fluidAssembler;
    private AssemblerMatrix fluidMatrix;
    private Future<ICraftingJob> fluidPlan;
    private ICraftingCPU fluidCpu;
    private TileInterface recipeBadgeInterface;
    private RecipeBadgePixels terminalBadgePixels;
    private PanelLayout savedItemLayout;
    private PanelLayout savedPatternLayout;
    private final List<TileEntityPackagedProvider> packagedProviders = new ArrayList<>();
    private TileEntityOverloadedProvider overloadedProvider;
    private TileEntityOverloadedProvider spareProvider;
    private final List<TileInterface> matchingInterfaces = new ArrayList<>();
    private TileInterface otherPoolInterface;
    private TileDrive capacityCardDrive;
    private BaseMetaTileEntity recipePoolBlastFurnace;
    private MTEHatchCraftingInputME recipePoolPatternBus;
    private final List<CrossRecipeMEPatternBuffer> namedChambers = new ArrayList<>();
    private final List<CrossRecipeMEPatternBuffer> hadronChambers = new ArrayList<>();
    private ItemStack namedRoutingPattern;
    private String exactChamberName;
    private int expectedUploadZ;
    private ItemStack expectedUploadedPattern;
    private ItemStack expectedExtractedPattern;
    private ItemStack duplicateScopeAlternative;
    private GuiInterfaceTerminal interfaceListBeforeRouting;
    private ItemStack expectedRecipeOutput;
    private boolean dismissedOldSidebar;
    private int uploadToolbarStep;
    private volatile boolean checked;
    private boolean launched, finished;
    private int ticks, networkTicks, step, frames;
    private int mode = Integer.getInteger("gtnr.quick.terminal.render.mode", 0);
    private int bottomScroll;
    private AEBaseGui gui;
    private List<GuiButton> neoEcoButtonsBeforeFiltering;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        if (NEO_ECO_QA || mode == ARCANE_PROVIDER_MODE) MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void checkCoreWarning(ClientChatReceivedEvent event) {
        if (event.message instanceof ChatComponentTranslation message
            && "gtnr.terminal.routing.arcane_core".equals(message.getKey())) missingArcaneCoreWarning = true;
    }

    @Mod.EventHandler
    public void addFixtureRecipes(FMLLoadCompleteEvent event) {
        if (mode == NEI_RECIPE_BADGE_MODE) {
            GameRegistry.addShapedRecipe(
                new ItemStack(Items.item_frame),
                "SSS",
                "SLS",
                "SSS",
                'S',
                Items.stick,
                'L',
                Items.leather);
        } else if (mode == MATRIX_FLUID_MODE) {
            // ScriptMinecraft requires mods outside the isolated runtime. Use its paper recipe and recipe class.
            GameRegistry.addRecipe(
                new ShapedUniversalRecipe(
                    new ItemStack(Items.paper, 2),
                    "DDD",
                    "DWD",
                    "DDD",
                    'D',
                    "dustWood",
                    'W',
                    new ItemStack(Items.water_bucket)));
        } else if (isFluidSubstitutionTest()) {
            GameRegistry
                .addShapedRecipe(new ItemStack(Items.slime_ball), "W F", 'W', Items.water_bucket, 'F', Items.flint);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void captureUploadButtons(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiPatternTerm) {
            neoEcoButtonsBeforeFiltering = uploadButtons(event.buttonList);
        }
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || checked || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        try {
            EntityPlayerMP player = (EntityPlayerMP) players.get(0);
            if (NEO_ECO_QA) {
                checkNeoEcoServer(player);
                return;
            }
            if (mode == RECIPE_POOL_MODE) {
                checkRecipePoolServer(player);
                return;
            }
            if (mode == FLUID_PROVIDER_MODE || mode == ARCANE_PROVIDER_MODE) {
                checkPackagedProviderServer(player);
                return;
            }
            if (mode == FURNACE_PROVIDER_MODE || mode == PATTERN_REPLACEMENT_MODE) {
                checkFurnaceProviderServer(player);
                return;
            }
            if (mode == PANEL_LAYOUT_MODE || mode == PIN_SYNC_MODE
                || mode == BOOKMARK_MODE
                || isFluidSubstitutionTest()
                || mode == SEARCH_FOCUS_MODE) {
                checkPanelLayoutServer(player);
                return;
            }
            if (mode == NEI_RECIPE_BADGE_MODE) {
                prepareNeiRecipeBadgeNetwork(player);
                return;
            }
            if (provider == null) {
                var tile = new BaseMetaTileEntity();
                tile.setWorldObj(player.worldObj);
                tile.xCoord = (int) player.posX;
                tile.yCoord = 100;
                tile.zCoord = (int) player.posZ;
                tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.SuperCraftingInputME.id);
                provider = (SuperMTEHatchCraftingInputME) tile.getMetaTileEntity();
                provider.setCustomName("QA Assembly");
                if (!provider.shouldDisplay()) provider.toggleTerminalVisibility();
                provider.getProxy()
                    .onReady();
                var power = new TileCreativeEnergyCell();
                power.setWorldObj(player.worldObj);
                power.xCoord = tile.xCoord + 1;
                power.yCoord = tile.yCoord;
                power.zCoord = tile.zCoord;
                power.getProxy()
                    .onReady();
                AEApi.instance()
                    .createGridConnection(
                        provider.getProxy()
                            .getNode(),
                        power.getProxy()
                            .getNode());
                return;
            }
            if (!provider.getProxy()
                .isActive()) {
                if (++networkTicks > 200) throw new AssertionError("ME network did not become active");
                return;
            }
            checked = true;
            var container = new ContainerInterfaceTerminal(player.inventory, terminal(player));
            Map<?, ?> tracked = (Map<?, ?>) field(ContainerInterfaceTerminal.class, "tracked").get(container);
            Object tracker = tracked.get(provider);
            if (tracker == null) throw new AssertionError("assembly missing from interface terminal");
            long id = field(tracker.getClass(), "id").getLong(tracker);
            var packets = new ArrayList<List<PacketEntry>>();
            captureDirty(container, packets);
            for (int slot : new int[] { 0, 8, 17, 26, 35, 35, 26, 17, 8, 0 }) {
                player.inventory.setItemStack(
                    provider.getPatterns()
                        .getStackInSlot(slot) == null ? pattern(slot + 1) : null);
                boolean inserting = player.inventory.getItemStack() != null;
                container.doAction(player, InventoryAction.PICKUP_OR_SET_DOWN, slot, id);
                if ((provider.getPatterns()
                    .getStackInSlot(slot) != null) != inserting) {
                    throw new AssertionError("assembly pattern click failed at slot " + slot);
                }
                captureDirty(container, packets);
                Method update = ContainerInterfaceTerminal.class.getDeclaredMethod("updateList");
                update.setAccessible(true);
                var packet = (PacketInterfaceTerminalUpdate) update.invoke(container);
                if (packet != null) packets.add(commands(packet));
                System.out.println("[quick-terminal-render-qa] server slot=" + slot + " rows=" + provider.rows());
            }
            player.inventory.setItemStack(null);
            updates = packets;
        } catch (Throwable error) {
            checked = true;
            failure = error;
        }
    }

    private static void captureDirty(ContainerInterfaceTerminal container, List<List<PacketEntry>> packets)
        throws Exception {
        var packet = (PacketInterfaceTerminalUpdate) field(ContainerInterfaceTerminal.class, "dirty").get(container);
        packets.add(commands(packet));
        field(ContainerInterfaceTerminal.class, "dirty").set(container, new PacketInterfaceTerminalUpdate());
        field(ContainerInterfaceTerminal.class, "isDirty").setBoolean(container, false);
    }

    @SuppressWarnings("unchecked")
    private static List<PacketEntry> commands(PacketInterfaceTerminalUpdate packet) throws Exception {
        return new ArrayList<>((List<PacketEntry>) field(PacketInterfaceTerminalUpdate.class, "commands").get(packet));
    }

    private static ItemStack pattern(int count) {
        ItemStack pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList inputs = new NBTTagList();
        inputs.appendTag(new ItemStack(Items.iron_ingot).writeToNBT(new NBTTagCompound()));
        NBTTagList outputs = new NBTTagList();
        outputs.appendTag(new ItemStack(Items.stick, count).writeToNBT(new NBTTagCompound()));
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        tag.setBoolean("crafting", false);
        pattern.setTagCompound(tag);
        return pattern;
    }

    private static DualTerminalGuiObject terminal(EntityPlayer player) throws Exception {
        ItemStack stack = GTNRItemList.WirelessDualInterfaceTerminal.get(1);
        stack.setTagCompound(new NBTTagCompound());
        player.inventory.setInventorySlotContents(0, stack);
        var terminal = new DualTerminalGuiObject(
            (IWirelessTermHandler) stack.getItem(),
            stack,
            player,
            player.worldObj,
            0);
        terminal.setInventorySize(256, 256);
        terminal.readInventory();
        terminal.setCraftingRecipe(false);
        if (!player.worldObj.isRemote) {
            var accessPoint = Proxy.newProxyInstance(
                IWirelessAccessPoint.class.getClassLoader(),
                new Class<?>[] { IWirelessAccessPoint.class },
                (proxy, method, args) -> provider.getProxy()
                    .getNode());
            field(WirelessTerminalGuiObject.class, "myWap").set(terminal, accessPoint);
        }
        return terminal;
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws Exception {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getName()
                    .equals("galaxyspace.core.gui.GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "terminal-" + System.currentTimeMillis(),
                    "Quick Terminal Render QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (failure != null) throw new AssertionError("Server checks failed", failure);
            if (mc.thePlayer == null) return;
            if (++ticks > 1800) {
                throw new AssertionError(
                    "QA timeout at mode " + mode
                        + ", client step "
                        + step
                        + ", recipe pool fixture step "
                        + recipePoolFixtureStep
                        + ", panel layout fixture step "
                        + panelLayoutFixtureStep);
            }
            if (NEO_ECO_QA) {
                if (checked && ++frames >= 8) {
                    frames = 0;
                    checkNeoEcoUploadButtons(mc);
                }
                return;
            }
            if (mode == RECIPE_POOL_MODE) {
                if (++frames >= 8) {
                    frames = 0;
                    checkRecipePoolClient(mc);
                }
                return;
            }
            if (mode == FLUID_PROVIDER_MODE) {
                checkFluidProviderClient(mc);
                return;
            }
            if (mode == ARCANE_PROVIDER_MODE) {
                checkArcaneProviderClient(mc);
                return;
            }
            if (mode == FURNACE_PROVIDER_MODE) {
                checkFurnaceProviderClient(mc);
                return;
            }
            if (mode == PATTERN_REPLACEMENT_MODE) {
                checkPatternReplacementClient(mc);
                return;
            }
            if (mode == PANEL_LAYOUT_MODE || mode == PIN_SYNC_MODE
                || mode == BOOKMARK_MODE
                || isFluidSubstitutionTest()
                || mode == SEARCH_FOCUS_MODE) {
                if (++frames >= 8) {
                    frames = 0;
                    if (mode == PIN_SYNC_MODE) checkPinSyncClient(mc);
                    else if (mode == BOOKMARK_MODE) checkBookmarkClient(mc);
                    else if (mode == MATRIX_FLUID_MODE) checkMatrixFluidClient(mc);
                    else if (isFluidSubstitutionTest()) checkFluidSubstitutionClient(mc);
                    else if (mode == SEARCH_FOCUS_MODE) checkSearchFocusClient(mc);
                    else checkPanelLayoutClient(mc);
                }
                return;
            }
            if (mode == NEI_RECIPE_BADGE_MODE) {
                checkNeiRecipeBadgeClient(mc);
                return;
            }
            if (updates == null) return;
            if (gui == null) {
                AEConfig.instance.showOnlyInterfacesWithFreeSlotsInInterfaceTerminal = mode == 1 || mode == 5;
                gui = mode >= 6 && mode != SCROLL_MODE
                    ? new GuiInterfaceTerminal(mc.thePlayer.inventory, terminal(mc.thePlayer))
                    : new QuickEncodingTerminalGui(mc.thePlayer.inventory, terminal(mc.thePlayer));
                mc.displayGuiScreen(gui);
                if (gui instanceof QuickEncodingTerminalGui) {
                    field(QuickEncodingTerminalGui.class, "pendingPinRefresh").setBoolean(gui, false);
                }
                if (mode == 2) {
                    Object embedded = interfaceGui();
                    Method search = embedded.getClass()
                        .getDeclaredMethod("setNameSearchText", String.class);
                    search.setAccessible(true);
                    search.invoke(embedded, "QA");
                }
                if (mode >= 3 && mode != SCROLL_MODE) {
                    Object embedded = interfaceGui();
                    var search = (MEGuiTextField) field(
                        GuiInterfaceTerminal.class,
                        mode == 4 || mode == 7 ? "searchFieldOutputs" : "searchFieldInputs").get(embedded);
                    search.setText(mode == 4 || mode == 7 ? "stick" : "iron");
                }
            }
            if (++frames < 8) return;
            frames = 0;
            if (mode == SCROLL_MODE) {
                checkScrolledPatterns();
                return;
            }
            if (step == 10) screenshot("expanded-" + mode);
            if (step < updates.size()) {
                Object embedded = interfaceGui();
                if (mode >= 2 && step > 0 && gui instanceof QuickEncodingTerminalGui) {
                    Method freeze = embedded.getClass()
                        .getDeclaredMethod("freezeSearchResults");
                    freeze.setAccessible(true);
                    freeze.invoke(embedded);
                }
                System.out.println("[quick-terminal-render-qa] client mode=" + mode + " step=" + step);
                ((IInterfaceTerminalPostUpdate) gui)
                    .postUpdate(updates.get(step), step == 0 ? PacketInterfaceTerminalUpdate.CLEAR_ALL_BIT : 0);
                step++;
                return;
            }
            screenshot("empty-" + mode);
            System.out.println("[quick-terminal-render-qa] PASS render sequence mode=" + mode);
            if (++mode <= SCROLL_MODE) {
                mc.displayGuiScreen(null);
                gui = null;
                step = 0;
            } else finish(null);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void prepareNeiRecipeBadgeNetwork(EntityPlayerMP player) {
        if (recipePoolAccess == null) {
            World world = player.worldObj;
            int x = (int) player.posX + 2;
            int y = (int) player.posY + 1;
            int z = (int) player.posZ;
            var blocks = AEApi.instance()
                .definitions()
                .blocks();
            placeFixtureBlock(
                world,
                x,
                y,
                z,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                world,
                x - 1,
                y,
                z,
                blocks.wireless()
                    .maybeStack(1)
                    .get());
            recipePoolAccess = (TileWireless) world.getTileEntity(x - 1, y, z);
            recipePoolAccess.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
            placeFixtureBlock(
                world,
                x + 1,
                y,
                z,
                blocks.iface()
                    .maybeStack(1)
                    .get());
            recipeBadgeInterface = (TileInterface) world.getTileEntity(x + 1, y, z);
            return;
        }
        if (++networkTicks > 240) throw new AssertionError("NEI badge fixture network did not activate");
        if (!recipePoolAccess.isActive() || recipePoolAccess.getLocatableSerial() == 0
            || !recipeBadgeInterface.getProxy()
                .isActive())
            return;

        var patterns = recipeBadgeInterface.getInterfaceDuality()
            .getPatterns();
        var input = AEItemStack.create(new ItemStack(Items.iron_ingot));
        patterns.setInventorySlotContents(0, processingPattern(new ItemStack(Items.stick), input));
        patterns.setInventorySlotContents(1, processingPattern(new ItemStack(Items.item_frame), input));
        openFixtureTerminal(player, "NEI recipe badges QA");
        checked = true;
    }

    private void checkNeiRecipeBadgeClient(Minecraft minecraft) throws Exception {
        if (!NEIClientConfig.isLoaded()) return;
        if (step == 0 && minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal) {
            if (!TerminalNeiCrafting.isCraftable(terminal, AEItemStack.create(new ItemStack(Items.stick)))
                || !TerminalNeiCrafting.isCraftable(terminal, AEItemStack.create(new ItemStack(Items.item_frame))))
                return;
            if (TerminalNeiCrafting.isCraftable(terminal, AEItemStack.create(new ItemStack(Items.leather)))) {
                throw new AssertionError("leather should be unavailable for crafting in the fixture network");
            }
            step = 1;
        } else if (step == 2) {
            minecraft.thePlayer.closeScreen();
            minecraft.displayGuiScreen(new GuiInventory(minecraft.thePlayer));
            step = 3;
        } else if ((step == 1 || step == 3) && minecraft.currentScreen instanceof GuiCraftingRecipe recipe) {
            // The NEI header is visible before the scroll container draws its first recipe row.
            if (++frames % 12 == 0) captureNeiRecipeBadges(minecraft, recipe);
            return;
        } else {
            return;
        }
        frames = 0;
        if (!GuiCraftingRecipe.openRecipeGui("item", new ItemStack(Items.item_frame))) {
            throw new AssertionError("NEI could not open the item frame recipe");
        }
    }

    private void captureNeiRecipeBadges(Minecraft minecraft, GuiCraftingRecipe recipe) throws Exception {
        if ((recipe.getFirstScreen() instanceof QuickEncodingTerminalGui) != (step == 1)
            || recipe.getFirstScreen() == null) throw new AssertionError("NEI lost the original GUI");
        var positions = findRecipeBadgeSlots(recipe);
        if (positions == null) {
            if (frames >= 72) throw new AssertionError("NEI recipe widgets did not expose the fixture recipe");
            return;
        }
        String name = step == 1 ? "nei-crafting-patterns" : "nei-crafting-no-network";
        screenshot(name);
        var image = ImageIO.read(
            Path.of("screenshots", "quick-terminal-render-" + name + ".png")
                .toFile());
        int scale = new ScaledResolution(minecraft, minecraft.displayWidth, minecraft.displayHeight).getScaleFactor();
        if (!recipeItemDrawn(image, positions[0], scale)) {
            if (frames >= 72) throw new AssertionError("NEI recipe panel did not draw the fixture stick");
            return;
        }
        var pixels = new RecipeBadgePixels(
            recipeBadgePixels(image, positions[0], scale),
            recipeBadgePixels(image, positions[1], scale),
            recipeBadgePixels(image, positions[2], scale));
        if (step == 1) {
            terminalBadgePixels = pixels;
            step = 2;
            return;
        }
        if (Arrays.equals(terminalBadgePixels.stick(), pixels.stick())) {
            throw new AssertionError("opening NEI from the terminal did not render a badge on the craftable stick");
        }
        if (!Arrays.equals(terminalBadgePixels.leather(), pixels.leather())
            || !Arrays.equals(terminalBadgePixels.output(), pixels.output())) {
            throw new AssertionError("showing the ME network changed an uncraftable input or the recipe output");
        }
        System.out.println("[quick-terminal-render-qa] verified a badge only on the craftable NEI recipe input");
        finish(null);
    }

    @SuppressWarnings("unchecked")
    private static Point[] findRecipeBadgeSlots(GuiCraftingRecipe recipe) throws Exception {
        var container = (ScrollContainer) field(GuiRecipe.class, "container").get(recipe);
        for (var widget : container.getWidgets()) {
            if (!(widget instanceof RecipeWidget row)) continue;
            var inputs = (List<PositionedStack>) method(RecipeWidget.class, "getCyclingStacks").invoke(row);
            var outputs = (List<PositionedStack>) method(RecipeWidget.class, "getOutputs").invoke(row);
            Point stick = recipeBadgeSlot(row, inputs, Items.stick);
            Point leather = recipeBadgeSlot(row, inputs, Items.leather);
            Point output = recipeBadgeSlot(row, outputs, Items.item_frame);
            if (stick != null && leather != null && output != null) return new Point[] { stick, leather, output };
        }
        return null;
    }

    private static Point recipeBadgeSlot(RecipeWidget row, List<PositionedStack> stacks, net.minecraft.item.Item item) {
        for (PositionedStack stack : stacks) {
            if (stack.item != null && stack.item.getItem() == item) {
                return new Point(
                    row.x + stack.relx,
                    row.y + row.getHandlerInfo()
                        .getYShift() + stack.rely);
            }
        }
        return null;
    }

    private static boolean recipeItemDrawn(BufferedImage image, Point slot, int scale) {
        int size = 16 * scale;
        int[] pixels = image.getRGB(slot.x * scale, slot.y * scale, size, size, null, 0, size);
        return Arrays.stream(pixels)
            .anyMatch(pixel -> ((pixel >> 16) & 0xff) > (pixel & 0xff) + 10);
    }

    private static int[] recipeBadgePixels(BufferedImage image, Point slot, int scale) {
        int width = 7 * scale;
        return image.getRGB((slot.x + 9) * scale, slot.y * scale, width, 7 * scale, null, 0, width);
    }

    private record RecipeBadgePixels(int[] stick, int[] leather, int[] output) {}

    private void checkScrolledPatterns() throws Exception {
        Object embedded = interfaceGui();
        Class<?> type = embedded.getClass();
        var scrollbar = (GuiScrollbar) method(AEBaseGui.class, "getScrollBar").invoke(embedded);
        int left = (int) method(type, "left").invoke(embedded);
        int top = (int) method(type, "top").invoke(embedded) + GuiInterfaceTerminal.HEADER_HEIGHT;
        int height = field(GuiInterfaceTerminal.class, "viewHeight").getInt(embedded);
        int slotX = left + GuiInterfaceTerminal.VIEW_LEFT + GuiInterfaceTerminal.VIEW_WIDTH - SLOTS_PER_ROW * 18 + 6;
        int firstRowY = top + 18;
        int bottomRowY = top + height - 12;
        var terminal = (IInterfaceTerminalPostUpdate) gui;
        switch (step++) {
            case 0 -> {
                for (String name : new String[] { "searchFieldInputs", "searchFieldNames" }) {
                    ((MEGuiTextField) field(GuiInterfaceTerminal.class, name).get(embedded)).setText("");
                }
                var search = (MEGuiTextField) field(GuiInterfaceTerminal.class, "searchFieldOutputs").get(embedded);
                search.setText(new ItemStack(Items.stick).getDisplayName());
                seedInterfaceScrollRows(terminal, provider.getSupportedStackTypes());
            }
            case 1 -> {
                assertPatternTarget(embedded, slotX, firstRowY, 1);
                Method wheel = method(
                    QuickEncodingTerminalGui.class,
                    "mouseWheelEvent",
                    int.class,
                    int.class,
                    int.class);
                // Scroll 624 px so the twenty-first section's slot overlaps the first section's old hit box.
                for (int i = 0; i < 52; i++) wheel.invoke(gui, slotX, firstRowY, -120);
            }
            case 2 -> {
                assertPatternTarget(embedded, slotX, firstRowY, 21);
                screenshot("scroll-target");
                scrollbar.setCurrentScroll(Integer.MAX_VALUE);
                bottomScroll = scrollbar.getCurrentScroll();
            }
            case 3 -> {
                assertPatternTarget(embedded, slotX, bottomRowY, SCROLL_ENTRIES);
                method(type, "freezeSearchResults").invoke(embedded);
                var packet = new PacketInterfaceTerminalUpdate();
                var items = new NBTTagList();
                items.appendTag(new NBTTagCompound());
                packet.addOverwriteEntry(SCROLL_ENTRIES)
                    .setItems(new int[] { 0 }, items);
                terminal.postUpdate(commands(packet), 0);
                if (scrollbar.getCurrentScroll() != bottomScroll) {
                    throw new AssertionError(
                        "Removing the last matching pattern moved the interface scrollbar from " + bottomScroll
                            + " to "
                            + scrollbar.getCurrentScroll());
                }
            }
            case 4 -> {
                assertPatternTarget(embedded, slotX, bottomRowY, SCROLL_ENTRIES);
                screenshot("scroll-after-pattern-removal");
                System.out.println("[quick-terminal-render-qa] PASS scrolled pattern targets and scroll retention");
                finish(null);
            }
        }
    }

    private static void seedInterfaceScrollRows(IInterfaceTerminalPostUpdate terminal, IAEStackType<?>[] stackTypes)
        throws Exception {
        var packet = new PacketInterfaceTerminalUpdate();
        for (int id = 1; id <= SCROLL_ENTRIES; id++) {
            var items = new NBTTagList();
            items.appendTag(pattern(id).writeToNBT(new NBTTagCompound()));
            for (int slot = 1; slot < SLOTS_PER_ROW; slot++) items.appendTag(new NBTTagCompound());
            packet.addNewEntry(id, "QA Scroll " + id, true)
                .setTerminalVisible(true)
                .setSupportedStackTypes(stackTypes)
                .setItems(1, SLOTS_PER_ROW, SLOTS_PER_ROW, items);
        }
        terminal.postUpdate(commands(packet), PacketInterfaceTerminalUpdate.CLEAR_ALL_BIT);
    }

    private static void assertPatternTarget(Object embedded, int x, int y, long expectedEntry) throws Exception {
        var target = (InterfacePatternTarget) method(embedded.getClass(), "patternSlotAt", int.class, int.class)
            .invoke(embedded, x, y);
        if (target == null || target.getEntryId() != expectedEntry || target.getSlot() != 0) {
            String actual = target == null ? "none" : target.getEntryId() + " slot " + target.getSlot();
            throw new AssertionError("Expected interface " + expectedEntry + " slot 0, got " + actual);
        }
    }

    private void checkPackagedProviderServer(EntityPlayerMP player) throws Exception {
        if (recipePoolAccess == null) {
            World world = player.worldObj;
            int x = (int) Math.floor(player.posX) + 2;
            int y = (int) Math.floor(player.posY) + 1;
            int z = (int) Math.floor(player.posZ);
            var blocks = AEApi.instance()
                .definitions()
                .blocks();
            placeFixtureBlock(
                world,
                x,
                y,
                z,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                world,
                x - 1,
                y,
                z,
                blocks.wireless()
                    .maybeStack(1)
                    .get());
            recipePoolAccess = (TileWireless) world.getTileEntity(x - 1, y, z);
            recipePoolAccess.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);

            String category = StatCollector
                .translateToLocal(RecipeMaps.assemblylineVisualRecipes.getDefaultRecipeCategory().unlocalizedName);
            boolean arcane = mode == ARCANE_PROVIDER_MODE;
            packagedProviders.add(
                placePackagedProvider(
                    world,
                    x,
                    y,
                    z - 1,
                    arcane ? "注魔" : category + " · 无核心",
                    arcane ? GTNRItemList.ThaumcraftInfusionCore.get(1) : null));
            packagedProviders.add(
                placePackagedProvider(
                    world,
                    x,
                    y,
                    z + 1,
                    arcane ? ARCANE_TITLE : category + " · 奥术工作台",
                    arcane ? null : GTNRItemList.ArcaneWorkbenchCore.get(1)));
            packagedProviders
                .add(placePackagedProvider(world, x + 1, y, z, category, GTNRItemList.AssemblyLineCore.get(1)));
            placeFixtureBlock(world, x, y + 1, z, GTNRItemList.OverloadedWirelessPatternProvider.get(1));
            overloadedProvider = (TileEntityOverloadedProvider) world.getTileEntity(x, y + 1, z);
            overloadedProvider.setCustomName(category + " · 过载");
            return;
        }
        if (recipePoolFixtureStep == 0) {
            if (++networkTicks > 240) throw new AssertionError("packaged provider fixture network did not activate");
            if (!recipePoolAccess.isActive() || recipePoolAccess.getLocatableSerial() == 0
                || !overloadedProvider.getProxy()
                    .isActive()
                || packagedProviders.stream()
                    .anyMatch(
                        target -> !target.getProxy()
                            .isActive()))
                return;

            if (mode == ARCANE_PROVIDER_MODE) {
                player.inventory.setInventorySlotContents(2, GTNRItemList.BloodAlchemyCore.get(1));
                var container = openFixtureTerminal(player, "Arcane provider QA");
                PackagedRecipeChecks.checkTransfers(container);
                encodedPatterns(container).setInventorySlotContents(0, blankPattern());
                container.detectAndSendChanges();
                recipePoolFixtureStep = 1;
                return;
            }
            expectedUploadedPattern = fluidRoutingPattern();
            if (!PatternContents.of(expectedUploadedPattern, player.worldObj)
                .hasFluidInputs()) {
                throw new AssertionError("the fixture pattern did not encode its native fluid");
            }
            var container = openFixtureTerminal(player, "Fluid provider QA");
            encodedPatterns(container).setInventorySlotContents(1, expectedUploadedPattern.copy());
            container.detectAndSendChanges();
            recipePoolFixtureStep = 1;
            return;
        }
        if (mode == ARCANE_PROVIDER_MODE) {
            checkArcaneProviderServer(player);
            return;
        }
        if (recipePoolFixtureStep == 1 && player.openContainer instanceof QuickEncodingTerminalContainer container
            && container.getEncodedPatternOutput() == null) {
            for (int index = 0; index < packagedProviders.size(); index++) {
                var provider = packagedProviders.get(index);
                assertPatternInventory(
                    provider.getPatterns(),
                    index == 2 ? expectedUploadedPattern : null,
                    provider.getName());
            }
            assertPatternInventory(overloadedProvider.getPatterns(), null, overloadedProvider.getName());
            recipePoolFixtureStep = 2;
        }
    }

    private static TileEntityPackagedProvider placePackagedProvider(World world, int x, int y, int z, String name,
        ItemStack core) {
        placeFixtureBlock(world, x, y, z, GTNRItemList.WirelessPackagedPatternProvider.get(1));
        var tile = (TileEntityPackagedProvider) world.getTileEntity(x, y, z);
        tile.setCustomName(name);
        if (core != null) tile.setInventorySlotContents(TileEntityPackagedProvider.CORE, core);
        return tile;
    }

    private void checkArcaneProviderServer(EntityPlayerMP player) throws Exception {
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer container)) return;
        if (!checkedBloodAlchemy) {
            checkedBloodAlchemy = PackagedRecipeChecks.checkBloodAlchemyDraft(container);
            return;
        }
        ItemStack encoded = container.getEncodedPatternOutput();
        if (recipePoolFixtureStep == 1 && encoded != null) {
            if (PatternRecipeMap.name(encoded) != null || !goldCapTransfer().getArcaneLayout()
                .equals(
                    encoded.getTagCompound()
                        .getTag(ArcaneWorkbenchPatterns.GRID))) {
                throw new AssertionError("gold wand cap lost its arcane grid during encoding");
            }
            expectedUploadedPattern = encoded.copy();
            recipePoolFixtureStep = 2;
        } else if (recipePoolFixtureStep == 3) {
            var arcane = packagedProviders.get(1);
            assertPatternInventory(arcane.getPatterns(), null, arcane.getName());
            arcane.setCustomName("");
            arcane.setInventorySlotContents(TileEntityPackagedProvider.CORE, GTNRItemList.ArcaneWorkbenchCore.get(1));
            recipePoolFixtureStep = 4;
        } else if (recipePoolFixtureStep == 4 && encoded == null) {
            var arcane = packagedProviders.get(1);
            for (var target : packagedProviders) {
                assertPatternInventory(
                    target.getPatterns(),
                    target == arcane ? expectedUploadedPattern : null,
                    target.getName());
            }
            assertPatternInventory(overloadedProvider.getPatterns(), null, overloadedProvider.getName());
            var grid = recipePoolAccess.getGrid();
            arcane.getPatterns()
                .setInventorySlotContents(0, null);
            arcane.setCustomName("QA");
            ItemStack invalid = expectedUploadedPattern.copy();
            invalid.getTagCompound()
                .getTagList(ArcaneWorkbenchPatterns.GRID, 10)
                .getCompoundTagAt(0)
                .setByte("Count", (byte) 2);
            if (!RecipeRoutingSearch.find(player, grid, invalid, "")
                .rows()
                .isEmpty()) {
                throw new AssertionError("a stale arcane grid was accepted as a remembered pattern");
            }
            var rows = RecipeRoutingSearch.find(player, grid, expectedUploadedPattern, "")
                .rows();
            if (rows.size() != 1 || rows.get(0)
                .provider() != arcane
                || !rows.get(0)
                    .available()) {
                throw new AssertionError("arcane core depended on the NEI title: " + rows);
            }
            arcane.setCustomName(ARCANE_TITLE);
            arcane.setInventorySlotContents(TileEntityPackagedProvider.CORE, null);
            if (RecipeRoutingSearch.canPlace(player, grid, expectedUploadedPattern, rows.get(0))
                || RecipeRoutingSearch.find(player, grid, expectedUploadedPattern, "")
                    .rows()
                    .stream()
                    .anyMatch(RecipeRoutingSearch.Row::available)) {
                throw new AssertionError("remembered arcane provider was accepted after removing its core");
            }
            arcane.setInventorySlotContents(TileEntityPackagedProvider.CORE, GTNRItemList.AssemblyLineCore.get(1));
            if (RecipeRoutingSearch.canPlace(player, grid, expectedUploadedPattern, rows.get(0))
                || !RecipeRoutingSearch.find(player, grid, expectedUploadedPattern, "")
                    .rows()
                    .isEmpty()) {
                throw new AssertionError("a different core accepted a remembered arcane pattern");
            }
            checkUnnamedCores(player, arcane);
            recipePoolFixtureStep = 5;
        }
    }

    private void checkUnnamedCores(EntityPlayerMP player, TileEntityPackagedProvider provider) throws Exception {
        provider.setCustomName("");
        var grid = recipePoolAccess.getGrid();
        // Keep the bill fixed to isolate source matching from machine execution.
        var plain = processingPattern(new ItemStack(Items.stick), AEItemStack.create(new ItemStack(Items.apple)));
        var recipes = Map.of(
            "thaumcraft.alchemy",
            List.of(GTNRItemList.ThaumcraftCrucibleCore),
            "thaumcraft.infusion",
            List.of(GTNRItemList.ThaumcraftInfusionCore),
            "botania.petalApothecary",
            List.of(GTNRItemList.PetalApothecaryCore),
            "altarrecipes",
            List.of(GTNRItemList.BloodAltarCore),
            "alchemicalwizardry.alchemy",
            List.of(GTNRItemList.BloodAlchemyCore),
            "arcane",
            List.of(GTNRItemList.ArcaneWorkbenchCore),
            RecipeMaps.assemblylineVisualRecipes.unlocalizedName,
            List.of(GTNRItemList.AssemblyLineCore, GTNRItemList.AdvancedAssemblyLineCore),
            BartWorksRecipeMaps.circuitAssemblyLineRecipes.unlocalizedName,
            List.of(GTNRItemList.CircuitAssemblyLineCore));
        for (var entry : recipes.entrySet()) {
            String source = entry.getKey();
            ItemStack pattern = plain.copy();
            var type = PackagedRecipeType.fromOverlay(source);
            if (type != null) {
                type.write(pattern.getTagCompound());
                if (!Patterns.sameEncodedPattern(plain, pattern) || !Patterns.sameEncodedPattern(pattern, plain))
                    throw new AssertionError("a routing hint broke legacy pattern duplicate detection");
            } else if (source.equals("arcane")) pattern = expectedUploadedPattern;
            else PatternRecipeMap.write(pattern, source);
            for (var cores : recipes.values()) for (var core : cores) {
                provider.setInventorySlotContents(TileEntityPackagedProvider.CORE, core.get(1));
                var row = RecipeRoutingSearch.find(player, grid, pattern, "")
                    .rows()
                    .stream()
                    .filter(candidate -> candidate.provider() == provider)
                    .findFirst()
                    .orElse(null);
                boolean expected = entry.getValue()
                    .contains(core);
                if ((row != null) != expected
                    || row != null && (!row.available() || (row.flags() & ProviderScore.BY_NAME) != 0
                        || !RecipeRoutingSearch.canPlace(player, grid, pattern, row))) {
                    throw new AssertionError(
                        "unexpected default-name route for " + source + " with " + core + ": " + row);
                }
            }
        }
        System.out.println("[quick-terminal-render-qa] PASS all 72 recipe source / unnamed core pairs");
    }

    private static RecipeTransferPayload goldCapTransfer() {
        ItemStack screw = GTOreDictUnificator.get(OrePrefixes.screw, Materials.Aluminium, 1);
        ItemStack foil = GTOreDictUnificator.get(OrePrefixes.foil, Materials.Gold, 1);
        ItemStack ring = GTOreDictUnificator.get(OrePrefixes.ring, Materials.Gold, 1);
        var layout = new NBTTagList();
        var inputs = new IAEStack<?>[9];
        for (int i = 0; i < inputs.length; i++) {
            ItemStack ingredient = i == 4 ? ring : i % 2 == 0 ? screw : foil;
            layout.appendTag(ingredient.writeToNBT(new NBTTagCompound()));
            inputs[i] = AEItemStack.create(ingredient);
        }
        var cap = AEItemStack.create(GTModHandler.getModItem(Mods.Thaumcraft.ID, "WandCap", 1, 1));
        return new RecipeTransferPayload(false, true, 4, false, inputs, new IAEStack<?>[] { cap }, layout);
    }

    private void checkArcaneProviderClient(Minecraft minecraft) throws Exception {
        ClientConfig.wirelessTerminal.autoOpenPatternRouting = true;
        ClientConfig.wirelessTerminal.legacyAutoUpload = true;
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        if (step == 0) {
            if (!NEIClientConfig.isLoaded() || container.getEncodedPatternOutput() != null
                || encodedPatterns(container).getStackInSlot(0) == null
                || ++frames < 8) return;
            if (frames == 8) PackagedRecipeChecks.transferBloodAlchemy(terminal);
            if (!checkedBloodAlchemy || frames < 16) return;
            screenshot("blood-alchemy");
            for (var type : PackagedRecipeType.values()) {
                if (type.overlay() != null
                    && !codechicken.nei.api.API.hasGuiOverlayHandler(QuickEncodingTerminalGui.class, type.overlay()))
                    throw new AssertionError("missing NEI overlay for " + type);
            }
            terminal.transferRecipe(goldCapTransfer(), ARCANE_TITLE);
            frames = 0;
            step++;
            return;
        }
        if (step == 2 && recipePoolFixtureStep == 4) {
            container.requestRecipePoolMatches("", "");
            step++;
            return;
        }
        var results = container.getRecipePoolMatches();
        var panel = PatternRoutingPanel.INSTANCE;
        if (results == null || field(PatternRoutingPanel.class, "observedResult").get(panel) != results) return;
        if (step == 1 && recipePoolFixtureStep == 2 || step == 3) {
            if (++frames < 12 || !field(PatternRoutingPanel.class, "visible").getBoolean(panel)) return;
            screenshot(step == 1 ? "arcane-missing-core" : "arcane-default-provider");
            assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
            var target = packagedProviders.get(1);
            if (results.machines()
                .size() != 1
                || results.machines()
                    .get(0)
                    .available() != (step == 3)
                || machineIndexAt(results, target.xCoord, target.yCoord, target.zCoord) != 0) {
                throw new AssertionError("expected only the arcane workbench provider: " + results);
            }
            if (step == 1) {
                if (!missingArcaneCoreWarning || !results.machines()
                    .get(0)
                    .reason()
                    .contains("gtnr.terminal.routing.arcane_core")
                    || container.requestRecipePoolMatchUpload(0, false)) {
                    throw new AssertionError("missing arcane core did not block upload and explain why");
                }
                frames = 0;
                step++;
                recipePoolFixtureStep = 3;
                return;
            }
            Method click = method(QuickEncodingTerminalGui.class, "mouseClicked", int.class, int.class, int.class);
            clickPanelRow(terminal, panel, click, 0);
            step++;
        } else if (step == 4 && recipePoolFixtureStep == 5 && container.getEncodedPatternOutput() == null) {
            assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
            System.out.println(
                "[quick-terminal-render-qa] PASS arcane core warning, legacy and panel uploads, grid validation and core removal");
            finish(null);
        }
    }

    private static ItemStack fluidRoutingPattern() {
        ItemStack pattern = processingPattern(
            new ItemStack(Items.stick),
            AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1000)));
        PatternRecipeMap.write(pattern, RecipeMaps.assemblylineVisualRecipes.unlocalizedName);
        return pattern;
    }

    private static ItemStack processingPattern(ItemStack output, IAEStack<?>... ingredients) {
        return processingPattern(AEItemStack.create(output), ingredients);
    }

    private static ItemStack processingPattern(IAEStack<?> output, IAEStack<?>... ingredients) {
        ItemStack pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        var inputs = new NBTTagList();
        for (var ingredient : ingredients) inputs.appendTag(ingredient.toNBTGeneric());
        var outputs = new NBTTagList();
        outputs.appendTag(output.toNBTGeneric());
        tag.setTag("in", inputs);
        tag.setTag("out", outputs);
        pattern.setTagCompound(tag);
        return pattern;
    }

    private void checkFluidProviderClient(Minecraft minecraft) throws Exception {
        ClientConfig.wirelessTerminal.autoOpenPatternRouting = true;
        ClientConfig.wirelessTerminal.routingHideFull = false;
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        var results = container.getRecipePoolMatches();
        if (results == null) return;
        if (step == 0) {
            PatternRoutingPanel panel = PatternRoutingPanel.INSTANCE;
            if (++frames < 8 || !field(PatternRoutingPanel.class, "visible").getBoolean(panel)) return;
            assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
            if (results.machines()
                .size() != 4) {
                throw new AssertionError("expected four named wireless providers, got " + results);
            }
            var empty = packagedProviders.get(0);
            var itemOnly = packagedProviders.get(1);
            var assembly = packagedProviders.get(2);
            int assemblyRow = machineIndexAt(results, assembly.xCoord, assembly.yCoord, assembly.zCoord);
            assertFluidRoutingRow(results, machineIndexAt(results, empty.xCoord, empty.yCoord, empty.zCoord), false);
            if (!results.machines()
                .get(machineIndexAt(results, empty.xCoord, empty.yCoord, empty.zCoord))
                .reason()
                .contains("gtnr.terminal.routing.assembly_core")) {
                throw new AssertionError("missing packaged core was reported only as a fluid mismatch");
            }
            assertFluidRoutingRow(
                results,
                machineIndexAt(results, itemOnly.xCoord, itemOnly.yCoord, itemOnly.zCoord),
                false);
            assertFluidRoutingRow(results, assemblyRow, true);
            assertFluidRoutingRow(
                results,
                machineIndexAt(
                    results,
                    overloadedProvider.xCoord,
                    overloadedProvider.yCoord,
                    overloadedProvider.zCoord),
                true);
            screenshot("fluid-provider-routing");
            Method click = method(QuickEncodingTerminalGui.class, "mouseClicked", int.class, int.class, int.class);
            clickPanelRow(terminal, panel, click, assemblyRow);
            step++;
        } else if (recipePoolFixtureStep == 2) {
            assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
            if (container.getEncodedPatternOutput() != null) return;
            screenshot("fluid-provider-uploaded");
            System.out.println("[quick-terminal-render-qa] PASS wireless provider fluid routing and storage");
            finish(null);
        }
    }

    private static void assertFluidRoutingRow(RecipePoolMatches results, int index, boolean acceptsFluid) {
        var row = results.machines()
            .get(index);
        if (row.available() != acceptsFluid || ((row.flags() & ProviderScore.NO_FLUIDS) == 0) != acceptsFluid) {
            throw new AssertionError("incorrect fluid routing eligibility for " + row);
        }
    }

    private void checkFurnaceProviderServer(EntityPlayerMP player) throws Exception {
        World world = player.worldObj;
        if (recipePoolAccess == null) {
            int x = (int) Math.floor(player.posX) + 2;
            int y = (int) Math.floor(player.posY) + 1;
            int z = (int) Math.floor(player.posZ);
            var blocks = AEApi.instance()
                .definitions()
                .blocks();
            placeFixtureBlock(
                world,
                x,
                y,
                z,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                world,
                x - 1,
                y,
                z,
                blocks.wireless()
                    .maybeStack(1)
                    .get());
            recipePoolAccess = (TileWireless) world.getTileEntity(x - 1, y, z);
            recipePoolAccess.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
            placeFixtureBlock(world, x, y + 1, z, GTNRItemList.OverloadedWirelessPatternProvider.get(1));
            overloadedProvider = (TileEntityOverloadedProvider) world.getTileEntity(x, y + 1, z);
            overloadedProvider.setCustomName("QA 烧制");
            placeFixtureBlock(world, x + 1, y, z, GTNRItemList.OverloadedWirelessPatternProvider.get(1));
            spareProvider = (TileEntityOverloadedProvider) world.getTileEntity(x + 1, y, z);
            spareProvider.setCustomName("QA Spare");
            world.setBlock(x + 2, y, z, Blocks.furnace);
            for (int offset = 0; offset < 2; offset++) {
                world.setBlock(x + 4, y, z + offset, Blocks.furnace);
                var target = new PackagedTarget(
                    world.provider.dimensionId,
                    x + 4,
                    y,
                    z + offset,
                    ForgeDirection.UP.ordinal());
                if (!overloadedProvider.bind(target)) throw new AssertionError("could not bind vanilla furnace");
            }
            return;
        }
        if (recipePoolFixtureStep == 0) {
            if (++networkTicks > 240) throw new AssertionError("furnace fixture network did not activate");
            if (!recipePoolAccess.isActive() || recipePoolAccess.getLocatableSerial() == 0
                || !overloadedProvider.getProxy()
                    .isActive()
                || !spareProvider.getProxy()
                    .isActive())
                return;
            var grid = recipePoolAccess.getGrid();
            ItemStack copperDust = Materials.Copper.getDust(2);
            ItemStack smelted = FurnaceRecipes.smelting()
                .getSmeltingResult(copperDust);
            if (smelted == null || !smelted.isItemEqual(Materials.Copper.getIngots(1))) {
                throw new AssertionError("the live furnace recipe for copper dust did not produce copper ingots");
            }
            ItemStack output = smelted.copy();
            output.stackSize *= copperDust.stackSize;
            var input = AEItemStack.create(copperDust);
            ItemStack untagged = processingPattern(output, input);
            expectedUploadedPattern = untagged.copy();
            PatternRecipeMap.write(expectedUploadedPattern, RecipeMaps.furnaceRecipes.unlocalizedName);
            RecipeRoutingSearch.Row verified = null;
            for (ItemStack pattern : List.of(untagged, expectedUploadedPattern)) {
                var rows = RecipeRoutingSearch.find(player, grid, pattern, "")
                    .rows();
                if (rows.size() != 1) throw new AssertionError("expected one bound furnace provider: " + rows);
                verified = rows.get(0);
                if (verified.provider() != overloadedProvider || !verified.available()
                    || (verified.flags() & ProviderScore.SETUP_FITS) == 0
                    || !RecipeRoutingSearch.canPlace(player, grid, pattern, verified)) {
                    throw new AssertionError("bound vanilla furnaces were not a verified upload target: " + rows);
                }
            }
            overloadedProvider.setCustomName("烧制");
            for (ItemStack invalidOutput : List.of(smelted, new ItemStack(Blocks.dirt, output.stackSize))) {
                ItemStack invalid = processingPattern(invalidOutput, input);
                PatternRecipeMap.write(invalid, RecipeMaps.furnaceRecipes.unlocalizedName);
                if (RecipeRoutingSearch.find(player, grid, invalid, "烧制")
                    .rows()
                    .stream()
                    .anyMatch(RecipeRoutingSearch.Row::available)
                    || RecipeRoutingSearch.canPlace(player, grid, invalid, verified)) {
                    throw new AssertionError("vanilla furnace accepted an invalid output: " + invalidOutput);
                }
            }
            overloadedProvider.setCustomName("QA 烧制");
            checkWirelessProviderNames(player, untagged);
            spareProvider.setCustomName("拆解机");
            var container = openFixtureTerminal(player, "Furnace provider QA");
            encodedPatterns(container).setInventorySlotContents(1, expectedUploadedPattern.copy());
            if (mode == PATTERN_REPLACEMENT_MODE) preparePatternReplacement(player, container);
            container.detectAndSendChanges();
            recipePoolFixtureStep = 1;
            return;
        }
        if (mode == PATTERN_REPLACEMENT_MODE) {
            checkPatternReplacementServer(player);
            return;
        }
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer container)
            || container.getEncodedPatternOutput() != null) return;
        if (recipePoolFixtureStep == 1) {
            assertPatternInventory(
                overloadedProvider.getPatterns(),
                expectedUploadedPattern,
                overloadedProvider.getName());
            assertPatternInventory(spareProvider.getPatterns(), null, spareProvider.getName());
            recipePoolFixtureStep = 2;
        } else if (recipePoolFixtureStep == 3) {
            var machine = placeFixtureMachine(
                world,
                spareProvider.xCoord,
                spareProvider.yCoord,
                spareProvider.zCoord + 3,
                GTNRItemList.DisassemblerLV.get(1));
            var target = new PackagedTarget(
                world.provider.dimensionId,
                machine.xCoord,
                machine.yCoord,
                machine.zCoord,
                ForgeDirection.UP.ordinal());
            if (!spareProvider.bind(target)) throw new AssertionError("could not bind disassembler");
            expectedUploadedPattern = processingPattern(
                new ItemStack(Items.stick),
                AEItemStack.create(new ItemStack(Blocks.torch, 6)));
            PatternRecipeMap.write(expectedUploadedPattern, GTNRRecipeMaps.DISASSEMBLER_RECIPES.unlocalizedName);
            encodedPatterns(container).setInventorySlotContents(1, expectedUploadedPattern.copy());
            container.detectAndSendChanges();
            recipePoolFixtureStep = 4;
        } else if (recipePoolFixtureStep == 4) {
            assertPatternInventory(spareProvider.getPatterns(), expectedUploadedPattern, spareProvider.getName());
            recipePoolFixtureStep = 5;
        }
    }

    private void checkWirelessProviderNames(EntityPlayerMP player, ItemStack pattern) throws Exception {
        var grid = recipePoolAccess.getGrid();
        // Hold the pattern contents constant to isolate the imported pool and its localized title.
        var titles = Map.of(
            RecipeMaps.assemblerRecipes,
            "组装机",
            RecipeMaps.compressorRecipes,
            "压缩机",
            RecipeMaps.fluidSolidifierRecipes,
            "流体固化机",
            RecipeMaps.furnaceRecipes,
            "烧制");
        for (var entry : titles.entrySet()) {
            String category = entry.getValue();
            ItemStack tagged = pattern.copy();
            PatternRecipeMap.write(tagged, entry.getKey().unlocalizedName);
            spareProvider.setCustomName(category);
            var row = RecipeRoutingSearch.find(player, grid, tagged, category)
                .rows()
                .stream()
                .filter(candidate -> candidate.provider() == spareProvider)
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing exact wireless provider: " + category));
            if (!row.available() || (row.flags() & ProviderScore.BY_NAME) == 0
                || (row.flags() & ProviderScore.SETUP_FITS) != 0
                || !RecipeRoutingSearch.canPlace(player, grid, tagged, row)) {
                throw new AssertionError("expected an uploadable name-only match: " + row);
            }
        }
        spareProvider.setCustomName("精密组装机");
        ItemStack assembler = pattern.copy();
        PatternRecipeMap.write(assembler, RecipeMaps.assemblerRecipes.unlocalizedName);
        if (!RecipeRoutingSearch.find(player, grid, assembler, "组装机")
            .rows()
            .isEmpty()) {
            throw new AssertionError("a short name must not match part of a different recipe pool");
        }
        checkDirectFluidProviderNames(player, pattern);
    }

    private void checkDirectFluidProviderNames(EntityPlayerMP player, ItemStack pattern) throws Exception {
        var grid = recipePoolAccess.getGrid();
        var machines = Map.of(
            GTNRRecipeMaps.MODERN_CHEMICAL_RECIPES,
            List.of("小型化学反应釜", "Small Chemical Reactor"),
            GTNRRecipeMaps.MODERN_MIXER_RECIPES,
            List.of("小型搅拌机", "Small Mixer"),
            GTNRRecipeMaps.MODERN_ELECTROLYZER_RECIPES,
            List.of("小型电解机", "Small Electrolyzer"),
            GTNRRecipeMaps.MODERN_CENTRIFUGE_RECIPES,
            List.of("小型离心机", "Small Centrifuge"));
        for (var machine : machines.entrySet()) {
            ItemStack tagged = pattern.copy();
            PatternRecipeMap.write(tagged, machine.getKey().unlocalizedName);
            for (int language = 0; language < 2; language++) {
                String suffix = language == 0 ? "（直接流体）" : " (Direct Fluids)";
                String title = machine.getValue()
                    .get(language) + suffix;
                for (var candidate : machines.entrySet()) {
                    String base = candidate.getValue()
                        .get(language);
                    for (String name : List.of(base + suffix, "HV §a" + base + " §r#2")) {
                        spareProvider.setCustomName(name);
                        boolean found = RecipeRoutingSearch.find(player, grid, tagged, title)
                            .rows()
                            .stream()
                            .anyMatch(row -> row.provider() == spareProvider);
                        if (found != (candidate.getKey() == machine.getKey())) {
                            throw new AssertionError("unexpected name match for " + title + " -> " + name);
                        }
                    }
                }
            }
        }
        System.out.println("[quick-terminal-render-qa] PASS direct fluid provider names in Chinese and English");
    }

    private void preparePatternReplacement(EntityPlayerMP player, QuickEncodingTerminalContainer container)
        throws Exception {
        var inventory = overloadedProvider.getPatterns();
        var grid = recipePoolAccess.getGrid();
        var output = (net.minecraft.inventory.Slot) field(QuickEncodingTerminalContainer.class, "encodedPatternSlot")
            .get(container);
        expectedExtractedPattern = processingPattern(
            Materials.Copper.getIngots(1),
            AEItemStack.create(Materials.Copper.getDust(1)));
        PatternRecipeMap.write(expectedExtractedPattern, RecipeMaps.furnaceRecipes.unlocalizedName);
        inventory.setInventorySlotContents(7, expectedExtractedPattern.copy());
        var conflict = RecipeRoutingSearch.find(player, grid, expectedUploadedPattern, "")
            .conflicts()
            .get(0);
        if (!conflict.replaceable() || conflict.slot() != 7) throw new AssertionError("missing replacement target");
        for (int i = 1; i < player.inventory.mainInventory.length; i++)
            player.inventory.setInventorySlotContents(i, new ItemStack(Blocks.dirt, 64));
        if (TerminalPatternUpload.replace(player, grid, conflict, output) != null)
            throw new AssertionError("replacement with a full backpack was accepted");
        var full = TerminalPatternUpload.uploaded(player, grid, overloadedProvider, 7, inventory.getStackInSlot(7));
        if (full.undo(player, grid) != RecipePoolMatches.Status.EXTRACT_FAILED)
            throw new AssertionError("undo with a full backpack was accepted");
        player.inventory.setInventorySlotContents(1, null);
        field(TerminalPatternUpload.class, "expires").setLong(full, player.worldObj.getTotalWorldTime());
        if (full.undo(player, grid) != RecipePoolMatches.Status.TARGET_UNAVAILABLE)
            throw new AssertionError("expired undo was accepted");
        inventory.setInventorySlotContents(7, expectedExtractedPattern.copy());
        if (TerminalPatternUpload.replace(player, grid, conflict, output) != null)
            throw new AssertionError("replacement overwrote a different stack with identical NBT");
        var stale = TerminalPatternUpload.uploaded(player, grid, overloadedProvider, 7, inventory.getStackInSlot(7));
        inventory.setInventorySlotContents(7, expectedExtractedPattern.copy());
        if (stale.undo(player, grid) != RecipePoolMatches.Status.TARGET_UNAVAILABLE)
            throw new AssertionError("undo took another player's equivalent pattern");
        var live = RecipeRoutingSearch.find(player, grid, expectedUploadedPattern, "")
            .conflicts()
            .get(0);
        var replaced = TerminalPatternUpload.replace(player, grid, live, output);
        if (replaced == null) throw new AssertionError("valid replacement failed");
        ItemStack returned = player.inventory.getStackInSlot(1);
        player.inventory.setInventorySlotContents(1, returned.copy());
        if (replaced.undo(player, grid) != RecipePoolMatches.Status.TARGET_UNAVAILABLE)
            throw new AssertionError("undo took a changed backpack slot");
        player.inventory.setInventorySlotContents(1, returned);
        if (replaced.undo(player, grid) != RecipePoolMatches.Status.UNDONE
            || replaced.undo(player, grid) != RecipePoolMatches.Status.TARGET_UNAVAILABLE)
            throw new AssertionError("undo must transfer exactly once");
        output.putStack(player.inventory.decrStackSize(1, 1));
        if (!ItemStack.areItemStacksEqual(output.getStack(), expectedUploadedPattern)
            || player.inventory.getStackInSlot(1) != null)
            throw new AssertionError("rejected action changed inventory");
        assertPatternInventory(inventory, expectedExtractedPattern, "unchanged slot");
        player.inventoryContainer.detectAndSendChanges();
    }

    private void checkPatternReplacementServer(EntityPlayerMP player) {
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer container)) return;
        IInventory inventory = overloadedProvider.getPatterns();
        ItemStack inBag = player.inventory.getStackInSlot(1);
        switch (recipePoolFixtureStep) {
            case 1 -> {
                if (container.getEncodedPatternOutput() != null) return;
                assertPatternInventory(inventory, expectedUploadedPattern, "replacement");
                if (!ItemStack.areItemStacksEqual(inventory.getStackInSlot(7), expectedUploadedPattern)
                    || !ItemStack.areItemStacksEqual(inBag, expectedExtractedPattern))
                    throw new AssertionError("replacement did not swap slot 8 into the last empty backpack slot");
                recipePoolFixtureStep = 2;
            }
            case 2 -> {
                if (container.canUndoPatternUpload()) return;
                assertPatternInventory(inventory, expectedExtractedPattern, "undo replacement");
                if (!ItemStack.areItemStacksEqual(inventory.getStackInSlot(7), expectedExtractedPattern)
                    || !ItemStack.areItemStacksEqual(inBag, expectedUploadedPattern))
                    throw new AssertionError("undo did not restore the old pattern and return the new one");
                recipePoolFixtureStep = 3;
            }
            case 4 -> {
                inventory.setInventorySlotContents(7, null);
                encodedPatterns(container).setInventorySlotContents(1, player.inventory.decrStackSize(1, 1));
                player.inventoryContainer.detectAndSendChanges();
                container.detectAndSendChanges();
                recipePoolFixtureStep = 5;
            }
            case 5 -> {
                if (container.getEncodedPatternOutput() != null) return;
                assertPatternInventory(inventory, expectedUploadedPattern, "ordinary upload");
                recipePoolFixtureStep = 6;
            }
            case 6 -> {
                if (container.canUndoPatternUpload()) return;
                assertPatternInventory(inventory, null, "undo ordinary upload");
                if (!ItemStack.areItemStacksEqual(inBag, expectedUploadedPattern))
                    throw new AssertionError("undo did not return the uploaded pattern");
                recipePoolFixtureStep = 7;
            }
        }
    }

    private void checkPatternReplacementClient(Minecraft minecraft) throws Exception {
        ClientConfig.wirelessTerminal.autoOpenPatternRouting = true;
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal) || ++frames < 6) return;
        frames = 0;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        var results = container.getRecipePoolMatches();
        PatternRoutingPanel panel = PatternRoutingPanel.INSTANCE;
        Method click = method(QuickEncodingTerminalGui.class, "mouseClicked", int.class, int.class, int.class);
        GuiButton undo = (GuiButton) field(PatternRoutingPanel.class, "undo").get(panel);
        switch (step) {
            case 0 -> {
                if (results == null || field(PatternRoutingPanel.class, "observedResult").get(panel) != results) return;
                if (results.conflicts()
                    .size() != 1
                    || !results.conflicts()
                        .get(0)
                        .replaceable())
                    throw new AssertionError("missing replace action for alternate pattern");
                // The client tick can see the new snapshot before the first layout using it.
                GuiButton replace = panelButtons(panel, "replaceButtons").get(0);
                if (!replace.visible) return;
                screenshot("pattern-replace");
                clickButton(terminal, replace, click);
            }
            case 1 -> {
                var confirm = (GuiButton) field(PatternRoutingPanel.class, "dialogYes").get(panel);
                if (!confirm.visible) return;
                screenshot("pattern-replace-confirm");
                clickButton(terminal, confirm, click);
            }
            case 2, 5 -> {
                if (recipePoolFixtureStep != (step == 2 ? 2 : 6) || !undo.visible || results == null) return;
                assertRecipePoolStatus(
                    results,
                    step == 2 ? RecipePoolMatches.Status.REPLACED : RecipePoolMatches.Status.UPLOADED);
                screenshot(step == 2 ? "pattern-replaced" : "pattern-upload-undo");
                clickButton(terminal, undo, click);
            }
            case 3 -> {
                if (recipePoolFixtureStep != 3 || undo.visible) return;
                screenshot("pattern-restored");
                recipePoolFixtureStep = 4;
            }
            case 4 -> {
                if (recipePoolFixtureStep != 5 || results == null
                    || results.status() != RecipePoolMatches.Status.READY
                    || field(PatternRoutingPanel.class, "observedResult").get(panel) != results) return;
                if (!panelButtons(panel, "rows").get(0).visible) return;
                clickPanelRow(
                    terminal,
                    panel,
                    click,
                    machineIndexAt(
                        results,
                        overloadedProvider.xCoord,
                        overloadedProvider.yCoord,
                        overloadedProvider.zCoord));
            }
            case 6 -> {
                if (recipePoolFixtureStep != 7 || undo.visible) return;
                System.out.println(
                    "[quick-terminal-render-qa] PASS replacement, both undo paths, full inventory, "
                        + "stale provider and backpack slots, expiry and repeated undo");
                finish(null);
            }
        }
        step++;
    }

    private void checkFurnaceProviderClient(Minecraft minecraft) throws Exception {
        ClientConfig.wirelessTerminal.autoOpenPatternRouting = true;
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        var results = container.getRecipePoolMatches();
        if (results == null) return;
        PatternRoutingPanel panel = PatternRoutingPanel.INSTANCE;
        if (field(PatternRoutingPanel.class, "observedResult").get(panel) != results) return;
        if (step == 0 || step == 2) {
            if (step == 2 && (!GTNRRecipeMaps.DISASSEMBLER_RECIPES.unlocalizedName.equals(results.poolId())
                || System.currentTimeMillis() < field(PatternRoutingPanel.class, "statusUntil").getLong(panel))) return;
            if (++frames < 8 || !field(PatternRoutingPanel.class, "visible").getBoolean(panel)) return;
            assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
            var target = step == 0 ? overloadedProvider : spareProvider;
            int row = machineIndexAt(results, target.xCoord, target.yCoord, target.zCoord);
            var match = results.machines()
                .get(row);
            if (!match.available() || step == 2 && (match.flags() & ProviderScore.BY_NAME) == 0) {
                throw new AssertionError("unexpected wireless provider match: " + match);
            }
            screenshot(step == 0 ? "furnace-provider-routing" : "named-provider-routing");
            Method click = method(QuickEncodingTerminalGui.class, "mouseClicked", int.class, int.class, int.class);
            clickPanelRow(terminal, panel, click, row);
            frames = 0;
            step++;
        } else if (recipePoolFixtureStep == 2 || recipePoolFixtureStep == 5) {
            if (container.getEncodedPatternOutput() != null || ++frames < 8) return;
            assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
            if (step == 1) {
                screenshot("furnace-provider-uploaded");
                frames = 0;
                step++;
                recipePoolFixtureStep = 3;
                return;
            }
            screenshot("named-provider-uploaded");
            System.out.println("[quick-terminal-render-qa] PASS bound furnace and named wireless provider uploads");
            finish(null);
        }
    }

    private void checkPanelLayoutServer(EntityPlayerMP player) throws Exception {
        if (recipePoolAccess == null) {
            World world = player.worldObj;
            int x = (int) Math.floor(player.posX) + 2;
            int y = (int) Math.floor(player.posY) + 1;
            int z = (int) Math.floor(player.posZ);
            var definitions = AEApi.instance()
                .definitions();
            var blocks = definitions.blocks();
            placeFixtureBlock(
                world,
                x,
                y,
                z,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                world,
                x - 1,
                y,
                z,
                blocks.wireless()
                    .maybeStack(1)
                    .get());
            recipePoolAccess = (TileWireless) world.getTileEntity(x - 1, y, z);
            recipePoolAccess.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
            placeFixtureBlock(
                world,
                x + 1,
                y,
                z,
                blocks.drive()
                    .maybeStack(1)
                    .get());
            panelLayoutDrive = (TileDrive) world.getTileEntity(x + 1, y, z);
            panelLayoutDrive.getInternalInventory()
                .setInventorySlotContents(
                    0,
                    definitions.items()
                        .cell1k()
                        .maybeStack(1)
                        .get());
            placeFixtureBlock(
                world,
                x,
                y,
                z + 1,
                isFluidSubstitutionTest() && mode != MATRIX_FLUID_MODE ? new ItemStack(ItemAndBlockHolder.INTERFACE)
                    : blocks.iface()
                        .maybeStack(1)
                        .get());
            panelLayoutInterface = (TileInterface) world.getTileEntity(x, y, z + 1);
            if (isFluidSubstitutionTest()) {
                panelLayoutDrive.setInventorySlotContents(1, new ItemStack(ItemAndBlockHolder.CELL1K));
                placeFixtureBlock(
                    world,
                    x,
                    y,
                    z + 2,
                    blocks.molecularAssembler()
                        .maybeStack(1)
                        .get());
                fluidAssembler = (TileMolecularAssembler) world.getTileEntity(x, y, z + 2);
                if (mode == MATRIX_FLUID_MODE) {
                    // Keep the ordinary interface and its assembler as a negative control on the same grid.
                    var tile = placeFactoryPart(player, x + 2, y, z, GTNRItemList.AssemblerMatrix.get(1));
                    tile.setFrontFacing(ForgeDirection.WEST);
                    fluidMatrix = (AssemblerMatrix) tile.getMetaTileEntity();
                    fluidMatrix.construct(new ItemStack(Items.stick), false);
                    fluidMatrix.setMachineMode(AssemblerMatrix.MODE_OPERATING);
                    tile.enableWorking();
                    if (!fluidMatrix.checkStructure(true, tile)) throw new AssertionError("matrix did not form");
                }
            }
            if (mode == PIN_SYNC_MODE || isFluidSubstitutionTest()) {
                placeFixtureBlock(
                    world,
                    x,
                    y,
                    z - 1,
                    blocks.craftingStorage1k()
                        .maybeStack(1)
                        .get());
            }
            return;
        }
        if (mode == PIN_SYNC_MODE && panelLayoutFixtureStep != 0) {
            checkPinSyncServer(player);
            return;
        }
        if (mode == BOOKMARK_MODE && panelLayoutFixtureStep != 0) {
            checkBookmarkServer(player);
            return;
        }
        if (isFluidSubstitutionTest() && panelLayoutFixtureStep != 0) {
            if (mode == MATRIX_FLUID_MODE) checkMatrixFluidServer(player);
            else checkFluidSubstitutionServer(player);
            return;
        }
        if (panelLayoutFixtureStep == 0) {
            if (++networkTicks > 240) throw new AssertionError("panel layout fixture network did not activate");
            if (!recipePoolAccess.isActive() || recipePoolAccess.getLocatableSerial() == 0
                || !panelLayoutDrive.getProxy()
                    .isActive()
                || !panelLayoutInterface.getProxy()
                    .isActive())
                return;
            if (mode == SEARCH_FOCUS_MODE) {
                giveFixtureTerminal(player, "Search focus QA");
                checked = true;
                return;
            }
            if (isFluidSubstitutionTest()) {
                if (!fluidAssembler.getProxy()
                    .isActive()) return;
                if (mode == MATRIX_FLUID_MODE && (fluidMatrix.isBusy() || fluidMatrix.getProxy()
                    .getGrid() != recipePoolAccess.getGrid())) return;
                var container = openFixtureTerminal(player, "Fluid substitution QA");
                encodedPatterns(container).setInventorySlotContents(0, blankPattern());
                container.detectAndSendChanges();
                panelLayoutFixtureStep = 1;
                return;
            }
            var storage = recipePoolAccess.getGrid()
                .<IStorageGrid>getCache(IStorageGrid.class)
                .getItemInventory();
            var source = new PlayerSource(player, recipePoolAccess);
            if (storage.injectItems(AEItemStack.create(new ItemStack(Items.iron_ingot, 7)), Actionable.MODULATE, source)
                != null) {
                throw new AssertionError("iron did not enter the panel layout fixture storage");
            }
            panelLayoutInterface.getInterfaceDuality()
                .getPatterns()
                .setInventorySlotContents(0, pattern(7));
            player.inventory.setInventorySlotContents(2, new ItemStack(Items.flint, 3));
            if (mode == BOOKMARK_MODE) {
                for (var item : List
                    .of(new ItemStack(Items.stick), new ItemStack(Items.flint, 5), new ItemStack(Items.paper, 210))) {
                    if (storage.injectItems(AEItemStack.create(item), Actionable.MODULATE, source) != null)
                        throw new AssertionError("bookmark stock rejected");
                }
                openFixtureTerminal(player, "Bookmark QA");
                panelLayoutFixtureStep = 1;
                return;
            }
            if (mode == PIN_SYNC_MODE) {
                panelLayoutInterface.getInterfaceDuality()
                    .updateCraftingList();
                panelLayoutFixtureStep = 1;
                return;
            }
            var container = openFixtureTerminal(player, "Panel layout QA");
            encodedPatterns(container).setInventorySlotContents(0, blankPattern());
            var cells = container.getCellViewSlots();
            cells[0].putStack(viewCell());
            cells[1].putStack(viewCell());
            cells[2].putStack(legacyViewCell(2));
            cells[4].putStack(legacyViewCell(4));
            container.detectAndSendChanges();
            panelLayoutFixtureStep = 1;
        } else if (panelLayoutFixtureStep == 2 || panelLayoutFixtureStep == 3) {
            ItemStack installed = panelLayoutInterface.getInterfaceDuality()
                .getPatterns()
                .getStackInSlot(0);
            boolean reinserted = ItemStack.areItemStacksEqual(pattern(7), installed);
            if (panelLayoutFixtureStep == 2 && reinserted) panelLayoutFixtureStep = 3;
            if (panelLayoutFixtureStep == 3 && !reinserted) {
                throw new AssertionError("a stray click removed the reinserted pattern from its real interface");
            }
        } else if (panelLayoutFixtureStep == 4 && player.openContainer == player.inventoryContainer) {
            WirelessTerminalSession.open(player, 0, WirelessTerminalGuiType.WirelessDualInterfaceTerminal);
            panelLayoutFixtureStep = 5;
        } else if (player.openContainer instanceof QuickEncodingTerminalContainer terminal) {
            if (panelLayoutFixtureStep == 6) {
                assertLegacyViewCellsRejectShiftTransfer(terminal, player);
                terminal.getCellViewSlot(3)
                    .putStack(legacyViewCell(3));
                terminal.detectAndSendChanges();
                panelLayoutFixtureStep = 7;
            } else if (panelLayoutFixtureStep == 8) {
                ItemStack carried = player.inventory.getItemStack();
                if (carried == null) return;
                if (!ItemStack.areItemStacksEqual(legacyViewCell(2), carried) || terminal.getCellViewSlot(2)
                    .getHasStack()) {
                    throw new AssertionError("the server did not extract the original view cell");
                }
                panelLayoutFixtureStep = 9;
            }
        }
    }

    private boolean isFluidSubstitutionTest() {
        return mode == AE2THING_FLUID_MODE || mode == GTNR_FLUID_MODE || mode == MATRIX_FLUID_MODE;
    }

    private static ItemStack woodDust(int count) {
        return GTOreDictUnificator.get(OrePrefixes.dust, Materials.Wood, count);
    }

    private void checkMatrixFluidServer(EntityPlayerMP player) throws Exception {
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer terminal)) return;
        var grid = recipePoolAccess.getGrid();
        var storage = grid.<IStorageGrid>getCache(IStorageGrid.class);
        var source = new PlayerSource(player, recipePoolAccess);
        var paper = AEItemStack.create(new ItemStack(Items.paper, 2));
        var water = AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 2000));
        if (panelLayoutFixtureStep == 1) {
            var pattern = terminal.getEncodedPatternOutput();
            if (pattern == null) return;
            expectedUploadedPattern = pattern.copy();
            var details = ((ICraftingPatternItem) pattern.getItem()).getPatternForItem(pattern, player.worldObj);
            assertWater(details.getAEInputs()[4], 1000);
            if (!details.isCraftable() || !paper.isSameType(details.getAEOutputs()[0])
                || details.getAEOutputs()[0].getStackSize() != 2) throw new AssertionError("unexpected paper recipe");
            if (ProviderCompat.acceptsFluidInputs(panelLayoutInterface, PatternContents.of(pattern, player.worldObj)))
                throw new AssertionError("item-only interface accepted fluid substitution");
            var processing = PatternContents.of(fluidRoutingPattern(), player.worldObj);
            if (!processing.hasFluidInputs() || ProviderCompat.acceptsFluidInputs(fluidMatrix, processing))
                throw new AssertionError("matrix accepted a fluid processing pattern");
            System.out.println("[matrix-fluid-qa] encoded paper recipe with 1000 mB water in the center");
            panelLayoutFixtureStep++;
            return;
        }
        if (panelLayoutFixtureStep == 2) {
            if (terminal.getEncodedPatternOutput() != null) return;
            assertPatternInventory(fluidMatrix.getPatterns(), expectedUploadedPattern, "assembler matrix");
            assertPatternInventory(panelLayoutInterface.getPatterns(), null, "item-only interface");
            System.out.println("[matrix-fluid-qa] verified upload to matrix and empty item-only interface");
            if (storage.getItemInventory()
                .injectItems(AEItemStack.create(woodDust(8)), Actionable.MODULATE, source) != null
                || storage.getFluidInventory()
                    .injectItems(water, Actionable.MODULATE, source) != null)
                throw new AssertionError("matrix inputs rejected");
            panelLayoutFixtureStep++;
        }
        var crafting = grid.<ICraftingGrid>getCache(ICraftingGrid.class);
        if (fluidPlan == null) {
            if (crafting.getCpus()
                .isEmpty()
                || crafting.getCraftingFor(paper, null, 0, player.worldObj)
                    .stream()
                    .noneMatch(DireCraftingPatternDetails.class::isInstance))
                return;
            fluidPlan = crafting.beginCraftingJob(player.worldObj, grid, source, paper, null);
            return;
        }
        if (fluidCpu == null) {
            if (!fluidPlan.isDone()) return;
            var job = fluidPlan.get();
            fluidCpu = crafting.getCpus()
                .iterator()
                .next();
            if (job.isSimulation() || crafting.submitJob(job, null, fluidCpu, false, source) == null)
                throw new AssertionError("matrix CPU order failed");
            System.out.println("[matrix-fluid-qa] submitted ME CPU order for 2 paper");
            return;
        }
        if (fluidCpu.isBusy()) return;
        var items = storage.getItemInventory()
            .getStorageList();
        var output = items.findPrecise(paper);
        if (output == null || output.getStackSize() < 2) return;
        if (output.getStackSize() != 2 || fluidMatrix.recipesDone != 2) throw new AssertionError(
            "matrix production mismatch: " + output + ", completed=" + fluidMatrix.recipesDone);
        assertWater(
            storage.getFluidInventory()
                .getStorageList()
                .findPrecise(water),
            1000);
        for (var item : List.of(woodDust(1), new ItemStack(Items.bucket), new ItemStack(Items.water_bucket))) {
            var leftover = items.findPrecise(AEItemStack.create(item));
            if (leftover != null && leftover.getStackSize() != 0) throw new AssertionError("unexpected " + leftover);
        }
        assertPatternInventory(fluidMatrix.getPatterns(), expectedUploadedPattern, "assembler matrix after order");
        checked = true;
    }

    private void checkMatrixFluidClient(Minecraft minecraft) throws Exception {
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        var panel = PatternRoutingPanel.INSTANCE;
        var matches = container.getRecipePoolMatches();
        switch (step) {
            case 0 -> {
                if (encodedPatterns(container).getStackInSlot(0) == null) return;
                ClientConfig.wirelessTerminal.autoOpenPatternRouting = true;
                var inputs = new IAEStack<?>[9];
                for (int i = 0; i < inputs.length; i++) {
                    inputs[i] = AEItemStack.create(i == 4 ? new ItemStack(Items.water_bucket) : woodDust(1));
                }
                terminal.transferRecipe(new RecipeTransferPayload(true, false, 4, false, inputs, null), null);
            }
            case 1 -> {
                if (!container.isCraftingMode() || container.inputsSync.get()
                    .getAEStackInSlot(4) == null) return;
                screenshot("matrix-grid");
                container.quickEncodeAction.send();
            }
            case 2 -> {
                if (panelLayoutFixtureStep != 2 || matches == null
                    || field(PatternRoutingPanel.class, "observedResult").get(panel) != matches
                    || !field(PatternRoutingPanel.class, "visible").getBoolean(panel)
                    || !panelButtons(panel, "rows").get(0).visible) return;
                assertRecipePoolStatus(matches, RecipePoolMatches.Status.READY);
                screenshot("matrix-routing");
                var pos = fluidMatrix.getLocation();
                int target = machineIndexAt(matches, pos.x, pos.y, pos.z);
                assertFluidRoutingRow(matches, target, true);
                if (!fluidMatrix.getLocalNameKey()
                    .equals(
                        matches.machines()
                            .get(target)
                            .providerName()))
                    throw new AssertionError("matrix upload label did not identify the controller");
                // Incompatible rows can be hidden once a compatible target is found.
                for (int i = 0; i < matches.machines()
                    .size(); i++) {
                    if (i != target) assertFluidRoutingRow(matches, i, false);
                }
                clickPanelRow(
                    terminal,
                    panel,
                    method(QuickEncodingTerminalGui.class, "mouseClicked", int.class, int.class, int.class),
                    target);
            }
            case 3 -> {
                if (panelLayoutFixtureStep < 3 || matches == null || container.getEncodedPatternOutput() != null)
                    return;
                assertRecipePoolStatus(matches, RecipePoolMatches.Status.UPLOADED);
                screenshot("matrix-uploaded");
            }
            case 4 -> {
                if (!checked) return;
                screenshot("matrix-crafted");
                System.out.println(
                    "[quick-terminal-render-qa] PASS matrix upload and CPU order: 8 wood dust, "
                        + "water 2000 -> 1000 mB, 2 paper, no bucket, ordinary interface rejected");
                finish(null);
            }
        }
        step++;
    }

    private void checkFluidSubstitutionServer(EntityPlayerMP player) throws Exception {
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer container)) return;
        var patterns = encodedPatterns(container);
        if (panelLayoutFixtureStep == 5 || panelLayoutFixtureStep == 7) return;
        if (panelLayoutFixtureStep == 6) {
            if (container.isCraftingMode()) return;
            container.getSlotFromInventory(patterns, 1)
                .putStack(player.inventory.decrStackSize(1, 1));
            container.detectAndSendChanges();
            assertBucketGrid(container);
            panelLayoutFixtureStep = 7;
            return;
        }
        if (panelLayoutFixtureStep == 8) {
            ItemStack legacy = player.inventory.decrStackSize(2, 1);
            legacy.getTagCompound()
                .removeTag("substituteFluids");
            container.getSlotFromInventory(patterns, 1)
                .putStack(legacy);
            container.detectAndSendChanges();
            assertBucketGrid(container);
            checked = true;
            panelLayoutFixtureStep = 9;
            return;
        }
        boolean enabled = panelLayoutFixtureStep <= 2;
        var grid = recipePoolAccess.getGrid();
        var source = new PlayerSource(player, recipePoolAccess);
        var storage = grid.<IStorageGrid>getCache(IStorageGrid.class);
        var items = storage.getItemInventory();
        var water = AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 2000));
        if (panelLayoutFixtureStep == 2 || panelLayoutFixtureStep == 4) {
            var crafting = grid.<ICraftingGrid>getCache(ICraftingGrid.class);
            var request = AEItemStack.create(new ItemStack(Items.slime_ball));
            if (fluidPlan == null) {
                if (crafting.getCpus()
                    .isEmpty()
                    || crafting.getCraftingFor(request, null, 0, player.worldObj)
                        .stream()
                        .noneMatch(
                            pattern -> pattern.getPattern()
                                .getTagCompound()
                                .getBoolean("substituteFluids") == enabled))
                    return;
                fluidPlan = crafting.beginCraftingJob(player.worldObj, grid, source, request, null);
                return;
            }
            if (fluidCpu == null) {
                if (!fluidPlan.isDone()) return;
                var job = fluidPlan.get();
                fluidCpu = crafting.getCpus()
                    .iterator()
                    .next();
                if (job.isSimulation() || crafting.submitJob(job, null, fluidCpu, false, source) == null)
                    throw new AssertionError(
                        "could not start the bucket recipe on a real CPU, substitution=" + enabled);
                return;
            }
            if (fluidCpu.isBusy()) return;
            // Wait for the powered assembler to return the product and any container through its interface.
            var inventory = items.getStorageList();
            var product = inventory.findPrecise(request);
            if (product == null || product.getStackSize() < (enabled ? 1 : 2)) return;
            var bucket = inventory.findPrecise(AEItemStack.create(new ItemStack(Items.bucket)));
            if (!enabled && (bucket == null || bucket.getStackSize() == 0)) return;
            assertWater(
                storage.getFluidInventory()
                    .getStorageList()
                    .findPrecise(water),
                1000);
            var filled = inventory.findPrecise(AEItemStack.create(new ItemStack(Items.water_bucket)));
            if (filled != null && filled.getStackSize() != 0)
                throw new AssertionError("unexpected water bucket after crafting, substitution=" + enabled);
            if ((bucket == null ? 0 : bucket.getStackSize()) != (enabled ? 0 : 1))
                throw new AssertionError("unexpected empty bucket count with substitution=" + enabled);
            for (int slot = 0; slot < 10; slot++) {
                if (fluidAssembler.getInternalInventory()
                    .getStackInSlot(slot) != null) throw new AssertionError("assembler retained an item at " + slot);
            }
            player.inventory.setInventorySlotContents(enabled ? 1 : 2, patterns.decrStackSize(1, 1));
            if (enabled) patterns.setInventorySlotContents(0, blankPattern());
            container.detectAndSendChanges();
            fluidPlan = null;
            fluidCpu = null;
            panelLayoutFixtureStep++;
            return;
        }
        var pattern = patterns.getStackInSlot(1);
        if (pattern == null) return;
        var tag = pattern.getTagCompound();
        if (!tag.getBoolean("crafting") || !tag.hasKey("substituteFluids")
            || tag.getBoolean("substituteFluids") != enabled)
            throw new AssertionError("unexpected encoded fluid flag at step " + panelLayoutFixtureStep + ": " + tag);
        var details = ((ICraftingPatternItem) pattern.getItem()).getPatternForItem(pattern, player.worldObj);
        var context = new CraftingContext(player.worldObj, grid, source);
        if (context.isPatternComplex(details) == enabled)
            throw new AssertionError("unexpected bucket remainder in the crafting plan, substitution=" + enabled);
        var inputs = details.getAEInputs();
        if (inputs[1] != null || !(inputs[2] instanceof IAEItemStack flint) || flint.getItem() != Items.flint)
            throw new AssertionError("encoded pattern lost the gap before flint");
        if (enabled) {
            assertWater(inputs[0], 1000);
            if (details
                .isValidItemForSlot(0, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 999)), player.worldObj)
                || details.isValidItemForSlot(
                    0,
                    AEFluidStack.create(new FluidStack(FluidRegistry.LAVA, 1000)),
                    player.worldObj))
                throw new AssertionError("accepted insufficient water or a different fluid");
            var matrix = new AssemblerMatrixPatternState();
            matrix.setPatternMultiply(3);
            var scaled = matrix.decodePattern(pattern, player.worldObj);
            assertWater(scaled.getAEInputs()[0], 3000);
            assertWater(scaled.getCondensedAEInputs()[0], 3000);
            scaled.setMultiply(2);
            assertWater(scaled.getAEInputs()[0], 2000);
        } else if (!(inputs[0] instanceof IAEItemStack bucket) || bucket.getItem() != Items.water_bucket)
            throw new AssertionError("disabled pattern did not request a water bucket");
        var provider = panelLayoutInterface.getInterfaceDuality();
        provider.getPatterns()
            .setInventorySlotContents(0, pattern.copy());
        provider.updateCraftingList();
        // The first job has only fluid, and the second has both fluid and a filled bucket available.
        if (items.injectItems(AEItemStack.create(new ItemStack(Items.flint)), Actionable.MODULATE, source) != null
            || (enabled ? storage.getFluidInventory()
                .injectItems(water, Actionable.MODULATE, source)
                : items.injectItems(AEItemStack.create(new ItemStack(Items.water_bucket)), Actionable.MODULATE, source))
                != null)
            throw new AssertionError("ME rejected the crafting inputs");
        panelLayoutFixtureStep++;
    }

    private static void assertWater(IAEStack<?> stack, int amount) {
        if (!(stack instanceof IAEFluidStack fluid) || fluid.getFluid() != FluidRegistry.WATER
            || fluid.getStackSize() != amount)
            throw new AssertionError("expected " + amount + " mB water, got " + stack);
    }

    private static void assertBucketGrid(QuickEncodingTerminalContainer container) {
        var grid = container.inputsSync.get();
        if (!container.isCraftingMode() || !(grid.getAEStackInSlot(0) instanceof IAEItemStack water)
            || water.getItem() != Items.water_bucket
            || grid.getAEStackInSlot(1) != null
            || !(grid.getAEStackInSlot(2) instanceof IAEItemStack flint)
            || flint.getItem() != Items.flint)
            throw new AssertionError("reloaded crafting grid did not preserve water bucket, gap, flint");
    }

    private void checkFluidSubstitutionClient(Minecraft minecraft) throws Exception {
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        var panel = field(QuickEncodingTerminalGui.class, "patternPanel").get(terminal);
        var buttons = ((List<?>) field(GuiScreen.class, "buttonList").get(terminal)).stream()
            .filter(
                button -> button.getClass()
                    .getSimpleName()
                    .equals("FluidSubstitutionButton"))
            .map(GuiButton.class::cast)
            .toList();
        String expected = mode == AE2THING_FLUID_MODE ? AE2THING_BUTTON : GTNR_BUTTON;
        if (buttons.size() != 1 || !buttons.get(0)
            .getClass()
            .getName()
            .equals(expected)) throw new AssertionError("expected only " + expected + ", got " + buttons);
        var toggle = buttons.get(0);
        switch (step) {
            case 0 -> {
                if (encodedPatterns(container).getStackInSlot(0) == null) return;
                ClientConfig.wirelessTerminal.autoOpenPatternRouting = false;
                IAEStack<?>[] inputs = { AEItemStack.create(new ItemStack(Items.water_bucket)), null,
                    AEItemStack.create(new ItemStack(Items.flint)) };
                terminal.transferRecipe(new RecipeTransferPayload(true, false, 4, false, inputs, null), null);
            }
            case 1, 3 -> {
                assertFluidToggle(toggle, step == 1);
                screenshot(step == 1 ? "fluid-enabled" : "fluid-disabled");
                container.quickEncodeAction.send();
            }
            case 2 -> {
                if (panelLayoutFixtureStep != 3) return;
                clickAt(terminal, mapPanelPoint(panel, toggle.xPosition + 4, toggle.yPosition + 4));
            }
            case 4 -> {
                if (panelLayoutFixtureStep != 5) return;
                var tab = (GuiButton) field(QuickEncodingTerminalGui.class, "craftingModeButton").get(terminal);
                clickAt(terminal, mapPanelPoint(panel, tab.xPosition + 8, tab.yPosition + 8));
            }
            case 5 -> {
                if (terminal.isCraftingEncodingMode() || toggle.visible)
                    throw new AssertionError("fluid substitution button did not hide in processing mode");
                screenshot("fluid-processing");
                panelLayoutFixtureStep = 6;
            }
            case 6 -> {
                if (panelLayoutFixtureStep != 7 || container.getEncodedPatternOutput() == null) return;
                assertFluidToggle(toggle, true);
                assertBucketGrid(container);
                screenshot("fluid-restored");
                panelLayoutFixtureStep = 8;
            }
            case 7 -> {
                if (panelLayoutFixtureStep != 9 || container.getEncodedPatternOutput() == null
                    || container.getEncodedPatternOutput()
                        .getTagCompound()
                        .hasKey("substituteFluids"))
                    return;
                assertFluidToggle(toggle, false);
                assertBucketGrid(container);
                System.out.println(
                    "[quick-terminal-render-qa] PASS " + expected
                        + ", CPU orders, water 2000 -> 1000 -> 1000 mB, bucket return, matrix scaling, molecular assembler, shaped and legacy pattern reload");
                finish(null);
            }
        }
        step++;
    }

    private static void assertFluidToggle(GuiButton toggle, boolean enabled) throws Exception {
        if (!toggle.visible || !toggle.enabled
            || (boolean) method(toggle.getClass(), "getState").invoke(toggle) != enabled)
            throw new AssertionError("expected interactive fluid substitution button with state " + enabled);
    }

    private void checkBookmarkClient(Minecraft minecraft) {
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal) || panelLayoutFixtureStep < 1)
            return;
        if (step == 0) {
            var handler = BookmarkContainerInfo.getBookmarkContainerHandler(terminal);
            if (handler == null) throw new AssertionError("missing quick terminal bookmark handler");
            if (handler.getStorageStacks(terminal)
                .stream()
                .noneMatch(stack -> stack.getItem() == Items.paper && stack.stackSize == 210)) return;
            var iron = new ItemStack(Items.iron_ingot, 2);
            var stick = new ItemStack(Items.stick);
            var flint = new ItemStack(Items.flint);
            var frame = new ItemStack(Items.item_frame);
            var first = Recipe.of(List.of(stick), "crafting", List.of(iron));
            var second = Recipe.of(List.of(frame), "crafting", List.of(new ItemStack(Items.stick, 2), flint));
            var chain = RecipeChainMath.of(
                List.of(
                    BookmarkItem.builder(0, iron, first, BookmarkItemType.INGREDIENT)
                        .build(),
                    BookmarkItem.builder(0, stick, first, BookmarkItemType.RESULT)
                        .build(),
                    BookmarkItem.builder(0, stick, second, BookmarkItemType.INGREDIENT)
                        .build(),
                    BookmarkItem.builder(0, flint, second, BookmarkItemType.INGREDIENT)
                        .build(),
                    BookmarkItem.builder(0, frame, second, BookmarkItemType.RESULT)
                        .multiplier(2)
                        .build()),
                Set.of());
            if (!ItemPanels.bookmarkPanel.pullBookmarkItems(chain, true))
                throw new AssertionError("NEI did not pull the two-stage chain");
            var paper = BookmarkItem.builder(0, new ItemStack(Items.paper))
                .multiplier(130)
                .build();
            if (!ItemPanels.bookmarkPanel.pullBookmarkItems(RecipeChainMath.of(List.of(paper), Set.of()), false))
                throw new AssertionError("NEI did not pull a multi-stack bookmark");
            step++;
        } else if (panelLayoutFixtureStep == 1 && inventoryCount(minecraft.thePlayer, Items.paper) > 0) {
            screenshot("bookmarks");
            panelLayoutFixtureStep = 2;
        } else if (panelLayoutFixtureStep == 3 && inventoryCount(minecraft.thePlayer, Items.paper) == 192) {
            System.out
                .println("[quick-terminal-render-qa] PASS chain, held stock, multi-stack, stale window, capacity");
            finish(null);
        }
    }

    private void checkBookmarkServer(EntityPlayerMP player) {
        if (panelLayoutFixtureStep != 2) return;
        // Four sticks needed. One is stocked, so only three batches of two iron should be withdrawn.
        if (inventoryCount(player, Items.paper) != 130 || inventoryCount(player, Items.stick) != 1
            || inventoryCount(player, Items.iron_ingot) != 6
            || inventoryCount(player, Items.flint) != 3)
            throw new AssertionError("unexpected NEI withdrawal " + Arrays.toString(player.inventory.mainInventory));
        int window = player.openContainer.windowId;
        WirelessTerminalSession.pullBookmarks(player, window + 1, List.of(new ItemStack(Items.iron_ingot)));
        if (inventoryCount(player, Items.iron_ingot) != 6) throw new AssertionError("stale window withdrew iron");
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            if (player.inventory.mainInventory[i] == null)
                player.inventory.setInventorySlotContents(i, new ItemStack(Blocks.stone, 64));
        }
        var request = List.of(new ItemStack(Items.paper, 128));
        WirelessTerminalSession.pullBookmarks(player, window, request);
        WirelessTerminalSession.pullBookmarks(player, window, request);
        var remaining = recipePoolAccess.getGrid()
            .<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory()
            .extractItems(
                AEItemStack.create(new ItemStack(Items.paper, 210)),
                Actionable.SIMULATE,
                new PlayerSource(player, recipePoolAccess));
        if (inventoryCount(player, Items.paper) != 192 || remaining == null || remaining.getStackSize() != 18)
            throw new AssertionError("partially filled or full inventory lost stock");
        panelLayoutFixtureStep = 3;
    }

    private static int inventoryCount(EntityPlayer player, Item item) {
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == item) count += stack.stackSize;
        }
        return count;
    }

    private void checkPinSyncServer(EntityPlayerMP player) throws Exception {
        // The interface advertises a processing pattern but has no machine to return its output.
        if (panelLayoutFixtureStep == 1) {
            var grid = recipePoolAccess.getGrid();
            var crafting = grid.<ICraftingGrid>getCache(ICraftingGrid.class);
            var source = new PlayerSource(player, recipePoolAccess);
            if (pinPlan == null) {
                var request = AEItemStack.create(new ItemStack(Items.stick, 7));
                if (crafting.getCpus()
                    .isEmpty()
                    || crafting.getCraftingFor(request, null, 0, player.worldObj)
                        .isEmpty())
                    return;
                pinCpu = crafting.getCpus()
                    .iterator()
                    .next();
                pinPlan = crafting.beginCraftingJob(player.worldObj, grid, source, request, null);
                return;
            }
            if (!pinPlan.isDone()) return;
            var job = pinPlan.get();
            if (job.isSimulation() || crafting.submitJob(job, null, pinCpu, false, source) == null) {
                throw new AssertionError("the pin fixture could not start a real processing job");
            }
            panelLayoutFixtureStep = 2;
            return;
        }
        if (!pinCpu.isBusy()) throw new AssertionError("the processing CPU did not stay busy");
        if (panelLayoutFixtureStep == 2) {
            openFixtureTerminal(player, "Busy CPU QA");
            panelLayoutFixtureStep = 3;
        } else if (panelLayoutFixtureStep == 4 && player.openContainer == player.inventoryContainer) {
            WirelessTerminalSession.open(player, 0, WirelessTerminalGuiType.WirelessDualInterfaceTerminal);
            panelLayoutFixtureStep = 5;
        }
    }

    private void checkPinSyncClient(Minecraft minecraft) throws Exception {
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        var type = QuickEncodingTerminalGui.class;
        int layout = field(type, "guiLayoutVersion").getInt(terminal);
        if (step > 1 && terminal == gui && layout != pinLayoutVersion) {
            throw new AssertionError("pin update rebuilt the terminal at step " + step);
        }
        var itemPanel = field(type, "itemPanel").get(terminal);
        var interfacePanel = field(type, "interfacePanel").get(terminal);
        var patternPanel = field(type, "patternPanel").get(terminal);
        var search = (MEGuiTextField) field(GuiMEMonitorable.class, "searchField").get(terminal);
        var key = method(type, "keyTyped", char.class, int.class);
        switch (step) {
            case 0 -> {
                if (findFixtureStorageSlot(terminal, false) == null) return;
                container.requestPinRows(0, 0);
            }
            case 1 -> {
                assertPinLayout(terminal, 0, 0);
                gui = terminal;
                pinLayoutVersion = layout;
                searchInterfaceOutput(terminal, interfacePanel);
            }
            case 2 -> {
                screenshot("busy-no-pins");
                container.requestPinRows(2, 2);
            }
            case 3, 4 -> {
                assertPinLayout(terminal, 2, 2);
                var output = (MEGuiTextField) field(GuiInterfaceTerminal.class, "searchFieldOutputs")
                    .get(embeddedInterface(terminal));
                if (!output.isFocused() || !new ItemStack(Items.stick).getDisplayName()
                    .equals(output.getText())) {
                    throw new AssertionError("pin update interrupted the interface output search");
                }
                container.requestPinRefresh();
            }
            case 5 -> {
                screenshot("busy-four-rows");
                assertStorageToolbar(terminal, itemPanel);
                clickAt(terminal, mapPanelPoint(itemPanel, search.x + 8, search.y + search.h / 2));
                if (!search.isFocused()) throw new AssertionError("the toolbar intercepted the ME search click");
                typeRecipePoolSearch(terminal, key, "ir");
                container.requestPinRows(1, 2);
            }
            case 6 -> {
                assertPinLayout(terminal, 1, 2);
                typeRecipePoolSearch(terminal, key, "on");
                if (!search.isFocused() || !"iron".equals(search.getText())) {
                    throw new AssertionError("shrinking the pin section interrupted the ME search");
                }
                var tab = (GuiButton) field(type, "craftingModeButton").get(terminal);
                clickAt(terminal, mapPanelPoint(patternPanel, tab.xPosition + 8, tab.yPosition + 8));
            }
            case 7 -> {
                if (terminal.isCraftingEncodingMode()) throw new AssertionError("processing mode did not open");
                clickPlayerSlot(terminal, interfacePanel, 2);
            }
            case 8 -> {
                var held = minecraft.thePlayer.inventory.getItemStack();
                if (held == null || held.getItem() != Items.flint)
                    throw new AssertionError("missing pattern ingredient");
                var slot = terminal.getCraftingSlots()[0];
                clickAt(terminal, panelSlotPosition(terminal, patternPanel, slot.getX(), slot.getY()));
                container.requestPinRows(2, 2);
            }
            case 9 -> {
                clickPlayerSlot(terminal, interfacePanel, 2);
                container.requestPinRefresh();
            }
            case 10 -> {
                assertPinLayout(terminal, 2, 2);
                if (terminal.isCraftingEncodingMode()
                    || !(terminal.getCraftingSlots()[0].getAEStack() instanceof IAEItemStack input)
                    || input.getItem() != Items.flint) throw new AssertionError("pin refresh reset the pattern input");
                screenshot("busy-pattern-input");
                // Keep the synchronized 2+2 rows intact while simulating a lower client limit.
                originalCraftingLimit = AEConfig.instance.maxCraftingPinRows;
                AEConfig.instance.maxCraftingPinRows = 1;
            }
            case 11 -> {
                try {
                    assertPinLayout(terminal, 1, 2);
                    if (container.craftingPinRowsSync.get() != 2) throw new AssertionError("lost server pin setting");
                    screenshot("busy-limited-pins");
                } finally {
                    AEConfig.instance.maxCraftingPinRows = originalCraftingLimit;
                }
            }
            case 12 -> {
                assertPinLayout(terminal, 2, 2);
                minecraft.thePlayer.closeScreen();
                panelLayoutFixtureStep = 4;
            }
            case 13 -> {
                if (panelLayoutFixtureStep != 5 || terminal == gui) return;
                assertPinLayout(terminal, 2, 2);
                screenshot("busy-reopened");
                System.out.println(
                    "[quick-terminal-render-qa] PASS busy CPU, searches, pattern input, pin limits and reopen");
                finish(null);
            }
        }
        step++;
    }

    private static void assertPinLayout(QuickEncodingTerminalGui terminal, int craftingRows, int playerRows)
        throws Exception {
        var type = QuickEncodingTerminalGui.class;
        int rows = field(type, "pinDisplayRows").getInt(terminal);
        var pins = (VirtualMEPinSlot[]) field(type, "visiblePinSlots").get(terminal);
        int crafting = 0;
        for (var pin : pins) if (pin.isCraftingSlot()) crafting++;
        int columns = QuickEncodingTerminalContainer.STORAGE_COLUMNS;
        if (rows != craftingRows + playerRows || crafting != craftingRows * columns || pins.length != rows * columns) {
            throw new AssertionError(
                "expected " + craftingRows
                    + "+"
                    + playerRows
                    + " full pin rows, found "
                    + rows
                    + " rows with "
                    + crafting
                    + "+"
                    + (pins.length - crafting)
                    + " slots");
        }
    }

    private static void assertLegacyViewCellsRejectShiftTransfer(QuickEncodingTerminalContainer terminal,
        EntityPlayerMP player) {
        var cells = terminal.getCellViewSlots();
        var destinations = terminal.getValidDestinationSlots(true, viewCell());
        if (!destinations.contains(cells[0]) || !destinations.contains(cells[1])
            || destinations.stream()
                .anyMatch(QuickEncodingTerminalContainer::isLegacyViewCellSlot)) {
            throw new AssertionError("quick transfer did not restrict view cell destinations to the two normal slots");
        }
        int inventoryIndex = 8;
        player.inventory.setInventorySlotContents(inventoryIndex, viewCell());
        terminal.transferStackInSlot(player, playerSlot(terminal, inventoryIndex).slotNumber);
        if (cells[3].getHasStack() || !ItemStack.areItemStacksEqual(legacyViewCell(2), cells[2].getStack())
            || !ItemStack.areItemStacksEqual(legacyViewCell(4), cells[4].getStack())) {
            throw new AssertionError("quick transfer wrote into a legacy view cell slot");
        }
    }

    private enum SearchCheck {
        CLOSE_WITH_INVENTORY_KEY,
        AUTO_FOCUS,
        DISABLED_AUTO_FOCUS,
        CLICK_TO_TYPE
    }

    private record SearchCase(SearchBoxMode mode, SearchCheck check) {}

    private static final List<SearchCase> SEARCH_CASES = List.of(
        new SearchCase(SearchBoxMode.MANUAL_SEARCH, SearchCheck.CLOSE_WITH_INVENTORY_KEY),
        new SearchCase(SearchBoxMode.NEI_MANUAL_SEARCH, SearchCheck.CLOSE_WITH_INVENTORY_KEY),
        new SearchCase(SearchBoxMode.AUTOSEARCH, SearchCheck.AUTO_FOCUS),
        new SearchCase(SearchBoxMode.NEI_AUTOSEARCH, SearchCheck.AUTO_FOCUS),
        new SearchCase(SearchBoxMode.AUTOSEARCH, SearchCheck.DISABLED_AUTO_FOCUS),
        new SearchCase(SearchBoxMode.MANUAL_SEARCH, SearchCheck.CLICK_TO_TYPE));

    private void checkSearchFocusClient(Minecraft minecraft) throws Exception {
        if (!checked) return;
        var test = SEARCH_CASES.get(step / 2);
        if (step % 2 == 0) {
            if (minecraft.currentScreen != null) return;
            AEConfig.instance.settings.putSetting(Settings.SEARCH_MODE, test.mode());
            AEConfig.instance.autoFocusInterfaceTerminalSearch = test.check() != SearchCheck.DISABLED_AUTO_FOCUS;
            var open = WirelessTerminalInputHandler.OPEN_TERMINAL;
            KeyInjector.press(open, false);
            try {
                KeyInjector.fireInputEvent();
            } finally {
                KeyInjector.release(open);
            }
            step++;
            return;
        }
        if (gui != null && minecraft.currentScreen != gui) throw new AssertionError("typing e closed the terminal");
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var type = QuickEncodingTerminalGui.class;
        var embedded = field(type, "interfaceTerminal").get(terminal);
        var name = (MEGuiTextField) field(GuiInterfaceTerminal.class, "searchFieldNames").get(embedded);
        var item = (MEGuiTextField) field(GuiMEMonitorable.class, "searchField").get(terminal);
        var key = method(type, "keyTyped", char.class, int.class);
        if (gui == null) {
            screenshot("search-" + test.mode() + "-" + test.check());
            if (item.isFocused() || name.isFocused() != (test.check() == SearchCheck.AUTO_FOCUS)) {
                throw new AssertionError("unexpected focus after opening via hotkey for " + test);
            }
        }
        if (gui != null) {
            if (!name.isFocused() || !"e".equals(name.getText())) {
                throw new AssertionError("clicking the interface name search did not allow typing e");
            }
            screenshot("search-typed-e");
            gui = null;
            minecraft.thePlayer.closeScreen();
        } else if (test.check() == SearchCheck.CLICK_TO_TYPE) {
            var panel = field(type, "interfacePanel").get(terminal);
            clickAt(terminal, mapPanelPoint(panel, name.x + 8, name.y + name.h / 2));
            typeRecipePoolSearch(terminal, key, "e");
            gui = terminal;
            return;
        } else if (test.check() == SearchCheck.CLOSE_WITH_INVENTORY_KEY) {
            key.invoke(terminal, 'e', minecraft.gameSettings.keyBindInventory.getKeyCode());
            if (minecraft.currentScreen != null) throw new AssertionError("inventory key did not close " + test);
        } else {
            terminal.setWorldAndResolution(minecraft, terminal.width, terminal.height);
            if (name.isFocused() || item.isFocused()) throw new AssertionError("reinit stole focus for " + test);
            minecraft.thePlayer.closeScreen();
        }
        System.out.println("[quick-terminal-render-qa] PASS " + test);
        if (++step == SEARCH_CASES.size() * 2) finish(null);
    }

    private void checkPanelLayoutClient(Minecraft minecraft) throws Exception {
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        if (minecraft.thePlayer.openContainer != terminal.inventorySlots) {
            throw new AssertionError("the embedded interface replaced the active terminal container");
        }
        Object itemPanel = field(QuickEncodingTerminalGui.class, "itemPanel").get(terminal);
        Object patternPanel = field(QuickEncodingTerminalGui.class, "patternPanel").get(terminal);
        Object interfacePanel = field(QuickEncodingTerminalGui.class, "interfacePanel").get(terminal);
        var itemLayout = panelLayout(itemPanel);
        var patternLayout = panelLayout(patternPanel);
        switch (step) {
            case 0 -> {
                if (findFixtureStorageSlot(terminal, false) == null) return;
                checkButtonThemeWithDarkPack();
                assertStorageToolbar(terminal, itemPanel);
                screenshot("panel-layout-default");
                int centerX = terminal.getGuiLeft();
                int centerY = terminal.getGuiTop();
                int itemDeltaY = itemLayout.y() >= 12 ? -12 : 12;
                int patternDeltaY = patternLayout.y() >= 12 ? -12 : 12;
                dragPanel(terminal, itemPanel, -14, itemDeltaY);
                assertPanelMove(itemLayout, panelLayout(itemPanel), -14, itemDeltaY);
                assertUnchangedPanel(patternLayout, patternPanel);
                dragPanel(terminal, patternPanel, 14, patternDeltaY);
                assertPanelMove(patternLayout, panelLayout(patternPanel), 14, patternDeltaY);
                var movedItemLayout = panelLayout(itemPanel);
                assertPanelMove(itemLayout, movedItemLayout, -14, itemDeltaY);

                var movedPatternLayout = panelLayout(patternPanel);
                zoomPanel(terminal, itemPanel, -1);
                if (panelLayout(itemPanel).scale() >= movedItemLayout.scale()) {
                    throw new AssertionError("the storage panel did not shrink");
                }
                assertUnchangedPanel(movedPatternLayout, patternPanel);
                var shrunkItemLayout = panelLayout(itemPanel);
                zoomPanel(terminal, patternPanel, 1);
                if (panelLayout(patternPanel).scale() <= movedPatternLayout.scale()) {
                    throw new AssertionError("the pattern panel did not grow");
                }
                assertUnchangedPanel(shrunkItemLayout, itemPanel);
                var grownPatternLayout = panelLayout(patternPanel);
                assertStoragePanelOverlap(terminal, itemPanel);
                assertUnchangedPanel(shrunkItemLayout, itemPanel);
                assertUnchangedPanel(grownPatternLayout, patternPanel);

                assertPanelScale(interfacePanel, 1.0F);
                for (int tick = 0; tick < 2; tick++) {
                    float previousScale = panelScale(interfacePanel);
                    zoomPanel(terminal, interfacePanel, 1);
                    if (panelScale(interfacePanel) <= previousScale) {
                        throw new AssertionError("the central panel grip did not zoom above " + previousScale);
                    }
                    assertUnchangedPanel(shrunkItemLayout, itemPanel);
                    assertUnchangedPanel(grownPatternLayout, patternPanel);
                }
                zoomPanel(terminal, interfacePanel, -1);
                zoomPanel(terminal, interfacePanel, -1);
                assertPanelScale(interfacePanel, 1.0F);
                assertUnchangedPanel(shrunkItemLayout, itemPanel);
                assertUnchangedPanel(grownPatternLayout, patternPanel);

                savedItemLayout = zoomPanelToMinimum(terminal, itemPanel);
                assertUnchangedPanel(grownPatternLayout, patternPanel);
                savedPatternLayout = zoomPanelToMinimum(terminal, patternPanel);
                assertUnchangedPanel(savedItemLayout, itemPanel);
                assertPanelScale(interfacePanel, 1.0F);
                if (terminal.getGuiLeft() != centerX || terminal.getGuiTop() != centerY) {
                    throw new AssertionError("moving or scaling a floating panel shifted the central terminal");
                }
                var previousCenter = interfacePanelCenter(terminal, interfacePanel);
                zoomToMinimum(terminal, interfacePanel);
                var scaledCenter = interfacePanelCenter(terminal, interfacePanel);
                if (Math.abs(previousCenter.x - scaledCenter.x) > 1
                    || Math.abs(previousCenter.y - scaledCenter.y) > 1) {
                    throw new AssertionError("zooming the central panel shifted its center");
                }
                assertUnchangedPanel(savedItemLayout, itemPanel);
                assertUnchangedPanel(savedPatternLayout, patternPanel);
                step++;
            }
            case 1 -> {
                screenshot("panel-layout-adjusted");
                clickStorageSlot(terminal, itemPanel, false);
                step++;
            }
            case 2 -> {
                ItemStack held = minecraft.thePlayer.inventory.getItemStack();
                if (held == null) return;
                if (held.getItem() != Items.iron_ingot || held.stackSize != 7) {
                    throw new AssertionError("transformed storage slot returned the wrong stack: " + held);
                }
                clickStorageSlot(terminal, itemPanel, true);
                step++;
            }
            case 3 -> {
                if (minecraft.thePlayer.inventory.getItemStack() != null) return;
                searchInterfaceOutput(terminal, interfacePanel);
                step++;
            }
            case 4 -> {
                clickPlayerSlot(terminal, interfacePanel, 2);
                step++;
            }
            case 5 -> {
                ItemStack held = minecraft.thePlayer.inventory.getItemStack();
                if (held == null) return;
                if (held.getItem() != Items.flint || held.stackSize != 3) {
                    throw new AssertionError("transformed player slot returned the wrong stack: " + held);
                }
                clickPlayerSlot(terminal, interfacePanel, 2);
                step++;
            }
            case 6 -> {
                if (minecraft.thePlayer.inventory.getItemStack() != null) return;
                clickInterfacePattern(terminal, interfacePanel);
                step++;
            }
            case 7 -> {
                ItemStack held = minecraft.thePlayer.inventory.getItemStack();
                if (held == null) return;
                if (!ItemStack.areItemStacksEqual(pattern(7), held)) {
                    throw new AssertionError("transformed interface slot returned the wrong pattern: " + held);
                }
                panelLayoutFixtureStep = 2;
                clickInterfacePattern(terminal, interfacePanel);
                step++;
            }
            case 8 -> {
                if (panelLayoutFixtureStep != 3 || minecraft.thePlayer.inventory.getItemStack() != null) return;
                var unscaled = firstInterfacePatternPosition(embeddedInterface(terminal));
                terminal.drawScreen(unscaled.x, unscaled.y, 0);
                clickAt(terminal, unscaled);
                step++;
            }
            case 9 -> {
                if (minecraft.thePlayer.inventory.getItemStack() != null) {
                    throw new AssertionError("a click at the unscaled pattern coordinates picked up an item");
                }
                seedInterfaceScrollRows(
                    terminal,
                    panelLayoutInterface.getInterfaceDuality()
                        .getSupportedStackTypes());
                step++;
            }
            case 10 -> {
                scrollAfterPatternInsert(terminal, interfacePanel);
                step++;
            }
            case 11 -> {
                if (minecraft.thePlayer.inventory.getItemStack() != null) {
                    throw new AssertionError("a click before the scrolled list redrew picked up an item");
                }
                Object embedded = embeddedInterface(terminal);
                var row = firstInterfacePatternPosition(embedded);
                var position = mapPanelPoint(interfacePanel, row.x, row.y);
                terminal.drawScreen(position.x, position.y, 0);
                assertPatternTarget(embedded, row.x, row.y, 21);
                screenshot("panel-layout-scrolled-after-insert");
                clickBlankPattern(terminal, patternPanel);
                step++;
            }
            case 12 -> {
                ItemStack held = minecraft.thePlayer.inventory.getItemStack();
                if (held == null) return;
                if (!blankPattern().isItemEqual(held)) {
                    throw new AssertionError("transformed blank pattern slot returned the wrong stack: " + held);
                }
                gui = terminal;
                minecraft.thePlayer.closeScreen();
                panelLayoutFixtureStep = 4;
                step++;
            }
            case 13 -> {
                if (panelLayoutFixtureStep != 5 || terminal == gui) return;
                assertUnchangedPanel(savedItemLayout, itemPanel);
                assertUnchangedPanel(savedPatternLayout, patternPanel);
                assertPanelScale(interfacePanel, 0.5F);
                assertPanelLayoutsOnDisk();
                screenshot("panel-layout-reopened");
                System.out.println(
                    "[quick-terminal-render-qa] PASS panel zoom, central search, insertion, scrolled hitboxes and reopen");
                var config = ClientConfig.wirelessTerminal;
                config.patternPanel.positioned = false;
                config.patternPanel.scalePercent = 100;
                config.interfacePanelScalePercent = 100;
                minecraft.gameSettings.guiScale = 4;
                minecraft.resize(minecraft.displayWidth, minecraft.displayHeight);
                step++;
            }
            case 14 -> {
                assertPositionedPatternModeSwitch(terminal, patternPanel, interfacePanel);
                var tab = (GuiButton) field(QuickEncodingTerminalGui.class, "craftingModeButton").get(terminal);
                clickAt(terminal, mapPanelPoint(patternPanel, tab.xPosition + 8, tab.yPosition + 8));
                step++;
            }
            case 15 -> {
                if (terminal.isCraftingEncodingMode()) {
                    throw new AssertionError("the narrow terminal did not switch to processing mode");
                }
                assertNarrowProcessingLayout(terminal, patternPanel, interfacePanel);
                screenshot("panel-layout-narrow-processing");
                float initialScale = panelScale(patternPanel);
                zoomPanel(terminal, patternPanel, -1);
                if (panelScale(patternPanel) >= initialScale || ClientConfig.wirelessTerminal.patternPanel.positioned) {
                    throw new AssertionError("zooming the default processing panel did not keep it docked");
                }
                zoomPanel(terminal, patternPanel, 1);
                assertNarrowProcessingLayout(terminal, patternPanel, interfacePanel);
                assertRoutingPanelPlacement(terminal);
                System.out.println("[quick-terminal-render-qa] PASS narrow 4x4 processing layout and zoom");
                panelLayoutFixtureStep = 6;
                step++;
            }
            case 16 -> {
                if (panelLayoutFixtureStep != 7) return;
                var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
                var cells = container.getCellViewSlots();
                if (!cells[3].getHasStack()) return;
                var pageButton = viewCellPageButton(terminal, interfacePanel);
                clickAt(terminal, pageButton);
                if (cells[0].xDisplayPosition >= 0 || cells[1].xDisplayPosition >= 0
                    || cells[2].xDisplayPosition < 0
                    || cells[3].xDisplayPosition < 0
                    || cells[4].xDisplayPosition >= 0) {
                    throw new AssertionError("the legacy view should expose the first two occupied old slots");
                }
                step++;
            }
            case 17 -> {
                var cells = ((QuickEncodingTerminalContainer) terminal.inventorySlots).getCellViewSlots();
                screenshot("panel-layout-legacy-view-cells");
                panelLayoutFixtureStep = 8;
                clickPanelSlot(terminal, interfacePanel, cells[2].xDisplayPosition, cells[2].yDisplayPosition, null);
                step++;
            }
            case 18 -> {
                if (panelLayoutFixtureStep != 9) return;
                var cells = ((QuickEncodingTerminalContainer) terminal.inventorySlots).getCellViewSlots();
                terminal.drawScreen(0, 0, 0);
                if (cells[2].xDisplayPosition >= 0 || cells[4].xDisplayPosition < 0) {
                    throw new AssertionError("the remaining old view cell did not become accessible after extraction");
                }
                clickAt(terminal, viewCellPageButton(terminal, interfacePanel));
                if (cells[0].xDisplayPosition < 0 || cells[1].xDisplayPosition < 0 || cells[4].xDisplayPosition >= 0) {
                    throw new AssertionError("switching back did not restore the ordinary view cell slots");
                }
                System.out
                    .println("[quick-terminal-render-qa] PASS legacy view cell recovery and shift-transfer limit");
                finish(null);
            }
        }
    }

    private static Point viewCellPageButton(QuickEncodingTerminalGui terminal, Object interfacePanel) throws Exception {
        Class<?> type = QuickEncodingTerminalGui.class;
        int panelX = field(type, "VIEW_CELL_BOX_X").getInt(null);
        int panelY = (int) method(type, "viewCellPanelY").invoke(terminal);
        int x = panelX + field(type, "VIEW_CELL_PAGE_BUTTON_X").getInt(null) + 4;
        int y = panelY + field(type, "VIEW_CELL_PAGE_BUTTON_Y").getInt(null) + 2;
        return mapPanelPoint(interfacePanel, terminal.getGuiLeft() + x, terminal.getGuiTop() + y);
    }

    private static ItemStack viewCell() {
        return AEApi.instance()
            .definitions()
            .items()
            .viewCell()
            .maybeStack(1)
            .get();
    }

    private static ItemStack legacyViewCell(int index) {
        ItemStack stack = viewCell();
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("LegacyQASlot", index);
        stack.setTagCompound(tag);
        return stack;
    }

    private static void checkButtonThemeWithDarkPack() {
        var config = ClientConfig.wirelessTerminal;
        String original = config.buttonTheme;
        try {
            config.buttonTheme = "auto";
            QuickTerminalButtonTextures.refresh();
            if (!QuickTerminalButtonTextures.isDark() || !"appliedenergistics2:textures/guis/states.png".equals(
                QuickTerminalButtonTextures.states()
                    .toString())) {
                throw new AssertionError("auto did not pick up the fixture's dark AE2 atlas");
            }
            config.buttonTheme = "light";
            if (QuickTerminalButtonTextures.isDark() || !"gtneverreset:textures/gui/quick_terminal/states.png".equals(
                QuickTerminalButtonTextures.states()
                    .toString())) {
                throw new AssertionError("explicit light did not use the bundled light atlas over the dark pack");
            }
        } finally {
            config.buttonTheme = original;
        }
        System.out.println("[quick-terminal-render-qa] PASS explicit light theme with a dark AE2 resource pack");
    }

    private static void assertPositionedPatternModeSwitch(QuickEncodingTerminalGui terminal, Object patternPanel,
        Object interfacePanel) throws Exception {
        var config = ClientConfig.wirelessTerminal.patternPanel;
        boolean savedPositioned = config.positioned;
        float savedX = config.x;
        float savedY = config.y;
        Method right = method(patternPanel.getClass(), "right");
        try {
            int dragDistance = terminal.width - (int) right.invoke(patternPanel);
            dragPanel(terminal, patternPanel, dragDistance, 0);
            var anchored = panelLayout(patternPanel);
            if (!config.positioned || anchored.scale() != 1.0F || (int) right.invoke(patternPanel) != terminal.width) {
                throw new AssertionError(
                    "fixture could not position the crafting panel at the right edge: " + anchored);
            }

            var craftingTab = (GuiButton) field(QuickEncodingTerminalGui.class, "craftingModeButton").get(terminal);
            clickAt(terminal, mapPanelPoint(patternPanel, craftingTab.xPosition + 8, craftingTab.yPosition + 8));
            if (terminal.isCraftingEncodingMode()) {
                throw new AssertionError("the positioned panel did not switch to processing mode");
            }
            var processing = panelLayout(patternPanel);
            if (processing.x() != anchored.x() || processing.y() != anchored.y()
                || processing.scale() >= anchored.scale()
                || config.scalePercent != 100) {
                throw new AssertionError("4x4 did not fit at the saved corner " + anchored + ": " + processing);
            }
            assertNarrowProcessingLayout(terminal, patternPanel, interfacePanel);

            var processingTab = (GuiButton) field(QuickEncodingTerminalGui.class, "processing4ModeButton")
                .get(terminal);
            clickAt(terminal, mapPanelPoint(patternPanel, processingTab.xPosition + 8, processingTab.yPosition + 8));
            if (!terminal.isCraftingEncodingMode()) {
                throw new AssertionError("the positioned panel did not switch back to crafting mode");
            }
            assertUnchangedPanel(anchored, patternPanel);

            clickAt(terminal, mapPanelPoint(patternPanel, craftingTab.xPosition + 8, craftingTab.yPosition + 8));
            dragPanel(terminal, patternPanel, 0, terminal.height);
            var afterDrag = panelLayout(patternPanel);
            method(QuickEncodingTerminalGui.class, "layoutPatternExtension").invoke(terminal);
            assertUnchangedPanel(afterDrag, patternPanel);
            clickAt(terminal, mapPanelPoint(patternPanel, processingTab.xPosition + 8, processingTab.yPosition + 8));
            if (!terminal.isCraftingEncodingMode()) {
                throw new AssertionError("the dragged processing panel did not switch back to crafting mode");
            }
        } finally {
            config.positioned = savedPositioned;
            config.x = savedX;
            config.y = savedY;
            method(QuickEncodingTerminalGui.class, "layoutPatternExtension").invoke(terminal);
        }
        System.out.println("[quick-terminal-render-qa] PASS positioned panel retains its corner across encoding modes");
    }

    private static void assertNarrowProcessingLayout(QuickEncodingTerminalGui terminal, Object patternPanel,
        Object interfacePanel) throws Exception {
        int interfaceWidth = field(GuiContainer.class, "xSize").getInt(terminal);
        int interfaceRight = mapPanelPoint(interfacePanel, terminal.getGuiLeft() + interfaceWidth, 0).x;
        int patternRight = (int) method(patternPanel.getClass(), "right").invoke(patternPanel);
        if (terminal.width != 480 || panelLayout(patternPanel).x() < interfaceRight || patternRight > terminal.width) {
            throw new AssertionError("the 4x4 panel escaped its right gutter at GUI width " + terminal.width);
        }
        var search = (MEGuiTextField) field(GuiInterfaceTerminal.class, "searchFieldOutputs")
            .get(embeddedInterface(terminal));
        var searchPoint = mapPanelPoint(interfacePanel, search.xPos() + search.getWidth() - 3, search.yPos() + 4);
        if (!terminal.isOverTextField(searchPoint.x, searchPoint.y)) {
            throw new AssertionError("the narrow processing panel intercepted the output search box");
        }
    }

    private static void assertRoutingPanelPlacement(QuickEncodingTerminalGui terminal) throws Exception {
        var config = ClientConfig.wirelessTerminal;
        boolean savedDocked = config.routingPanelDocked;
        boolean savedPreferLeft = config.routingPreferLeft;
        int savedX = config.routingPanelX;
        int savedY = config.routingPanelY;
        PatternRoutingPanel panel = PatternRoutingPanel.INSTANCE;
        Method layoutHorizontal = method(PatternRoutingPanel.class, "layoutHorizontal");
        Method relayout = method(PatternRoutingPanel.class, "relayout");
        Field entries = field(PatternRoutingPanel.class, "entries");
        Field received = field(PatternRoutingPanel.class, "received");
        Field conflicts = field(PatternRoutingPanel.class, "conflicts");
        Field visible = field(PatternRoutingPanel.class, "visible");
        Object savedEntries = entries.get(panel);
        Object savedReceived = received.get(panel);
        Object savedConflicts = conflicts.get(panel);
        boolean savedVisible = visible.getBoolean(panel);
        try {
            config.routingPanelDocked = true;
            config.routingPreferLeft = false;
            layoutHorizontal.invoke(panel);
            relayout.invoke(panel);
            boolean onRight = field(PatternRoutingPanel.class, "onRight").getBoolean(panel);
            int dockedX = field(PatternRoutingPanel.class, "px").getInt(panel);
            int dockedY = field(PatternRoutingPanel.class, "py").getInt(panel);
            if (!onRight || dockedX + field(PatternRoutingPanel.class, "pw").getInt(panel) / 2
                < terminal.getGuiLeft() + field(GuiContainer.class, "xSize").getInt(terminal) / 2) {
                throw new AssertionError(
                    "narrow 4x4 docked routing panel was forced left (onRight=" + onRight + ", x=" + dockedX + ")");
            }
            int patternBottom = (int) method(QuickEncodingTerminalGui.class, "routingPatternBottom").invoke(terminal);
            if (dockedY < patternBottom - 2) {
                throw new AssertionError(
                    "narrow 4x4 right-docked routing panel overlapped the 4x4 panel at y=" + dockedY);
            }

            var constructor = Class.forName("com.xyp.gtneverreset.client.gui.PatternRoutingEntry")
                .getDeclaredConstructor();
            constructor.setAccessible(true);
            var candidates = List.of(constructor.newInstance(), constructor.newInstance());
            entries.set(panel, candidates);
            received.set(panel, candidates);
            conflicts.set(panel, List.of(constructor.newInstance()));
            visible.setBoolean(panel, true);
            layoutHorizontal.invoke(panel);
            relayout.invoke(panel);
            int populatedY = field(PatternRoutingPanel.class, "py").getInt(panel);
            int populatedHeight = field(PatternRoutingPanel.class, "ph").getInt(panel);
            var extractButton = panelButtons(panel, "extractButtons").get(0);
            if (populatedY + populatedHeight > terminal.height - 2 || !extractButton.visible
                || extractButton.yPosition + extractButton.height > terminal.height - 2) {
                throw new AssertionError("populated routing panel clipped the footer or conflict action");
            }

            config.routingPanelDocked = false;
            int wantedScreenX = terminal.width - 210;
            config.routingPanelX = wantedScreenX - terminal.getGuiLeft();
            config.routingPanelY = 30;
            layoutHorizontal.invoke(panel);
            relayout.invoke(panel);
            int draggedX = field(PatternRoutingPanel.class, "px").getInt(panel);
            if (Math.abs(draggedX - wantedScreenX) > 2) {
                throw new AssertionError(
                    "free-dragged routing panel snapped away from wanted x=" + wantedScreenX + " to " + draggedX);
            }
        } finally {
            config.routingPanelDocked = savedDocked;
            config.routingPreferLeft = savedPreferLeft;
            config.routingPanelX = savedX;
            config.routingPanelY = savedY;
            entries.set(panel, savedEntries);
            received.set(panel, savedReceived);
            conflicts.set(panel, savedConflicts);
            visible.setBoolean(panel, savedVisible);
            layoutHorizontal.invoke(panel);
            relayout.invoke(panel);
        }
    }

    private static ItemStack blankPattern() {
        return AEApi.instance()
            .definitions()
            .materials()
            .blankPattern()
            .maybeStack(1)
            .get();
    }

    private static PanelLayout panelLayout(Object panel) throws Exception {
        Class<?> type = panel.getClass();
        return new PanelLayout(field(type, "x").getInt(panel), field(type, "y").getInt(panel), panelScale(panel));
    }

    private static float panelScale(Object panel) throws Exception {
        return (float) method(panel.getClass(), "scale").invoke(panel);
    }

    private static void assertPanelScale(Object panel, float expected) throws Exception {
        float actual = panelScale(panel);
        if (actual != expected) throw new AssertionError("expected panel scale " + expected + ", got " + actual);
    }

    private static void assertPanelMove(PanelLayout before, PanelLayout after, int deltaX, int deltaY) {
        var expected = new PanelLayout(before.x() + deltaX, before.y() + deltaY, before.scale());
        if (!expected.equals(after)) {
            throw new AssertionError("panel drag expected " + expected + ", got " + after);
        }
    }

    private static void assertUnchangedPanel(PanelLayout expected, Object panel) throws Exception {
        var current = panelLayout(panel);
        if (!expected.equals(current)) {
            throw new AssertionError("panel layout expected " + expected + ", got " + current);
        }
    }

    private static void assertPanelLayoutsOnDisk() {
        var config = new Configuration(new File("config/GTNeverReset/client.cfg"));
        config.load();
        assertPanelLayoutOnDisk(config, "item_panel", ClientConfig.wirelessTerminal.itemPanel);
        assertPanelLayoutOnDisk(config, "pattern_panel", ClientConfig.wirelessTerminal.patternPanel);
        var centralScale = config.getCategory("client.wireless_terminal")
            .get("interface_panel_scale_percent");
        if (centralScale == null || centralScale.getInt() != 50) {
            throw new AssertionError("incorrect saved central panel scale");
        }
    }

    private static void assertPanelLayoutOnDisk(Configuration config, String panel,
        ClientConfig.WirelessTerminal.PanelLayout layout) {
        var category = config.getCategory("client.wireless_terminal." + panel);
        if (layout.scalePercent != 50 || !category.containsKey("positioned")
            || !category.get("positioned")
                .getBoolean()
            || !category.containsKey("scale_percent")
            || category.get("scale_percent")
                .getInt() != layout.scalePercent
            || !category.containsKey("x")
            || Math.abs(
                category.get("x")
                    .getDouble() - layout.x)
                > 0.0001
            || !category.containsKey("y")
            || Math.abs(
                category.get("y")
                    .getDouble() - layout.y)
                > 0.0001) {
            throw new AssertionError("missing or incorrect saved layout for " + panel);
        }
    }

    private static void dragPanel(QuickEncodingTerminalGui terminal, Object panel, int deltaX, int deltaY)
        throws Exception {
        int x = (int) method(panel.getClass(), "handleX").invoke(panel) + 2;
        int y = (int) method(panel.getClass(), "handleY").invoke(panel) + 2;
        var guiType = QuickEncodingTerminalGui.class;
        method(guiType, "mouseClicked", int.class, int.class, int.class).invoke(terminal, x, y, 0);
        method(guiType, "mouseClickMove", int.class, int.class, int.class, long.class)
            .invoke(terminal, x + deltaX, y + deltaY, 0, 100L);
        method(guiType, "mouseMovedOrUp", int.class, int.class, int.class).invoke(terminal, x + deltaX, y + deltaY, 0);
    }

    private static void zoomPanel(QuickEncodingTerminalGui terminal, Object panel, int direction) throws Exception {
        var grip = panelGrip(panel);
        var wheel = method(QuickEncodingTerminalGui.class, "mouseWheelEvent", int.class, int.class, int.class);
        if (!(boolean) wheel.invoke(terminal, grip.x + 2, grip.y + 2, direction)) {
            throw new AssertionError("the panel grip did not consume a wheel step");
        }
    }

    private static Point panelGrip(Object panel) throws Exception {
        return new Point(
            (int) method(panel.getClass(), "handleX").invoke(panel),
            (int) method(panel.getClass(), "handleY").invoke(panel));
    }

    private static PanelLayout zoomPanelToMinimum(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        zoomToMinimum(terminal, panel);
        return panelLayout(panel);
    }

    private static void zoomToMinimum(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        for (int attempts = 0; attempts < 20 && panelScale(panel) > 0.5F; attempts++) {
            zoomPanel(terminal, panel, -1);
        }
        assertPanelScale(panel, 0.5F);
        var minimumGrip = panelGrip(panel);
        zoomPanel(terminal, panel, -1);
        assertPanelScale(panel, 0.5F);
        if (!minimumGrip.equals(panelGrip(panel))) throw new AssertionError("panel moved below its zoom limit");
    }

    private static VirtualMEMonitorableSlot[] storageSlots(QuickEncodingTerminalGui terminal) throws Exception {
        return (VirtualMEMonitorableSlot[]) field(GuiMEMonitorable.class, "monitorableSlots").get(terminal);
    }

    private static VirtualMEMonitorableSlot findFixtureStorageSlot(QuickEncodingTerminalGui terminal, boolean deposit)
        throws Exception {
        for (var slot : storageSlots(terminal)) {
            if (slot.isHidden()) continue;
            var stack = slot.getAEStack();
            boolean matches = deposit ? stack == null
                : stack instanceof IAEItemStack item && item.getItemStack()
                    .getItem() == Items.iron_ingot;
            if (matches) return slot;
        }
        return null;
    }

    private static void assertStorageToolbar(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        var buttons = (List<?>) field(QuickEncodingTerminalGui.class, "storageButtons").get(terminal);
        int left = panelLayout(panel).x();
        int right = (int) method(panel.getClass(), "right").invoke(panel);
        if (right > terminal.getGuiLeft() - 18) throw new AssertionError("ME panel covers the interface controls");
        int visible = 0;
        for (Object value : buttons) {
            var button = (GuiButton) value;
            if (!button.visible) continue;
            visible++;
            var start = mapPanelPoint(panel, button.xPosition, button.yPosition);
            var end = mapPanelPoint(panel, button.xPosition + button.width, button.yPosition + button.height);
            if (start.x < 0 || start.y < 0 || end.x > left || end.y > terminal.height) {
                throw new AssertionError("ME toolbar overlaps the grid or leaves the screen: " + start + " to " + end);
            }
        }
        if (visible == 0) throw new AssertionError("missing ME toolbar");
    }

    private static void assertStoragePanelOverlap(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        var slot = storageSlots(terminal)[0];
        var before = panelSlotPosition(terminal, panel, slot.getX(), slot.getY());
        int deltaX = terminal.getGuiLeft() + 20 - before.x;
        dragPanel(terminal, panel, deltaX, 0);
        var overCenter = panelSlotPosition(terminal, panel, slot.getX(), slot.getY());
        if (overCenter.x != before.x + deltaX || overCenter.y < terminal.getGuiTop()) {
            throw new AssertionError("fixture storage slot did not move over the central terminal");
        }
        terminal.drawScreen(overCenter.x, overCenter.y, 0);
        if (terminal.getVirtualMESlotUnderMouse() != slot) {
            throw new AssertionError("storage slot did not receive hover over the central terminal");
        }
        dragPanel(terminal, panel, -deltaX, 0);
    }

    private static void clickStorageSlot(QuickEncodingTerminalGui terminal, Object panel, boolean deposit)
        throws Exception {
        var slot = findFixtureStorageSlot(terminal, deposit);
        if (slot == null)
            throw new AssertionError(deposit ? "missing empty storage slot" : "missing fixture iron slot");
        clickPanelSlot(terminal, panel, slot.getX(), slot.getY(), slot);
    }

    private static void clickBlankPattern(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        for (Object value : terminal.inventorySlots.inventorySlots) {
            if (value instanceof SlotRestrictedInput slot
                && slot.getItemType() == SlotRestrictedInput.PlacableItemType.BLANK_PATTERN) {
                clickPanelSlot(terminal, panel, slot.xDisplayPosition, slot.yDisplayPosition, null);
                return;
            }
        }
        throw new AssertionError("missing blank pattern slot");
    }

    private static Object embeddedInterface(QuickEncodingTerminalGui terminal) throws Exception {
        return field(QuickEncodingTerminalGui.class, "interfaceTerminal").get(terminal);
    }

    private static Point interfacePanelCenter(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        Object embedded = embeddedInterface(terminal);
        int width = (int) method(embedded.getClass(), "guiWidth").invoke(embedded);
        int height = (int) method(embedded.getClass(), "guiHeight").invoke(embedded);
        return mapPanelPoint(panel, terminal.getGuiLeft() + width / 2, terminal.getGuiTop() + height / 2);
    }

    private static void searchInterfaceOutput(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        var search = (MEGuiTextField) field(GuiInterfaceTerminal.class, "searchFieldOutputs")
            .get(embeddedInterface(terminal));
        clickAt(terminal, mapPanelPoint(panel, search.x + 8, search.y + search.h / 2));
        if (!search.isFocused()) throw new AssertionError("the scaled interface output search did not get focus");
        String query = new ItemStack(Items.stick).getDisplayName();
        var keyTyped = method(QuickEncodingTerminalGui.class, "keyTyped", char.class, int.class);
        typeRecipePoolSearch(terminal, keyTyped, query);
        if (!query.equals(search.getText())) {
            throw new AssertionError(
                "the scaled interface output search did not receive the query: " + search.getText());
        }
    }

    private static void clickPlayerSlot(QuickEncodingTerminalGui terminal, Object panel, int inventoryIndex)
        throws Exception {
        var slot = playerSlot((QuickEncodingTerminalContainer) terminal.inventorySlots, inventoryIndex);
        clickPanelSlot(terminal, panel, slot.xDisplayPosition, slot.yDisplayPosition, null);
    }

    private static AppEngSlot playerSlot(QuickEncodingTerminalContainer terminal, int inventoryIndex) {
        for (Object value : terminal.inventorySlots) {
            if (value instanceof AppEngSlot slot && slot.isPlayerSide() && slot.getSlotIndex() == inventoryIndex) {
                return slot;
            }
        }
        throw new AssertionError("missing player inventory slot " + inventoryIndex);
    }

    private static void clickInterfacePattern(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        Object embedded = embeddedInterface(terminal);
        var row = firstInterfacePatternPosition(embedded);
        var position = mapPanelPoint(panel, row.x, row.y);
        terminal.drawScreen(position.x, position.y, 0);
        var target = (InterfacePatternTarget) method(embedded.getClass(), "patternSlotAt", int.class, int.class)
            .invoke(embedded, row.x, row.y);
        if (target == null || target.getSlot() != 0) {
            throw new AssertionError("the output search did not reveal the fixture interface's first pattern slot");
        }
        clickAt(terminal, position);
    }

    private static Point firstInterfacePatternPosition(Object embedded) throws Exception {
        Class<?> type = embedded.getClass();
        int left = (int) method(type, "left").invoke(embedded);
        int top = (int) method(type, "top").invoke(embedded) + GuiInterfaceTerminal.HEADER_HEIGHT;
        return new Point(
            left + GuiInterfaceTerminal.VIEW_LEFT + GuiInterfaceTerminal.VIEW_WIDTH - SLOTS_PER_ROW * 18 + 8,
            top + 18);
    }

    private static void scrollAfterPatternInsert(QuickEncodingTerminalGui terminal, Object panel) throws Exception {
        Object embedded = embeddedInterface(terminal);
        var row = firstInterfacePatternPosition(embedded);
        var position = mapPanelPoint(panel, row.x, row.y);
        terminal.drawScreen(position.x, position.y, 0);
        assertPatternTarget(embedded, row.x, row.y, 1);
        var drawn = (List<?>) field(embedded.getClass(), "drawnEntries").get(embedded);
        if (drawn.isEmpty()) throw new AssertionError("missing visible interface entries");
        Object first = drawn.get(0);
        var button = (net.minecraft.client.gui.GuiButton) field(first.getClass(), "optionsButton").get(first);
        int oldX = (int) method(embedded.getClass(), "left").invoke(embedded) + GuiInterfaceTerminal.VIEW_LEFT
            + button.xPosition
            + 1;
        int oldY = (int) method(embedded.getClass(), "top").invoke(embedded) + GuiInterfaceTerminal.HEADER_HEIGHT
            + button.yPosition
            + 1;
        var wheel = method(QuickEncodingTerminalGui.class, "mouseWheelEvent", int.class, int.class, int.class);
        for (int i = 0; i < 52; i++) wheel.invoke(terminal, position.x, position.y, -120);
        if (method(embedded.getClass(), "patternSlotAt", int.class, int.class).invoke(embedded, row.x, row.y) != null) {
            throw new AssertionError("the unredrawn list still accepts a stale pattern hit after scrolling");
        }
        if ((boolean) method(embedded.getClass(), "clickEntryOption", int.class, int.class, int.class)
            .invoke(embedded, oldX, oldY, 0)) {
            throw new AssertionError("the unredrawn list still accepts a stale interface option");
        }
        clickAt(terminal, position);
    }

    private static void clickPanelSlot(QuickEncodingTerminalGui terminal, Object panel, int relativeX, int relativeY,
        VirtualMEMonitorableSlot expectedStorageSlot) throws Exception {
        var position = panelSlotPosition(terminal, panel, relativeX, relativeY);
        terminal.drawScreen(position.x, position.y, 0);
        if (expectedStorageSlot != null && terminal.getVirtualMESlotUnderMouse() != expectedStorageSlot) {
            throw new AssertionError("pointer did not hit the transformed storage slot");
        }
        clickAt(terminal, position);
    }

    private static void clickAt(QuickEncodingTerminalGui terminal, Point position) throws Exception {
        var guiType = QuickEncodingTerminalGui.class;
        method(guiType, "mouseClicked", int.class, int.class, int.class).invoke(terminal, position.x, position.y, 0);
        method(guiType, "mouseMovedOrUp", int.class, int.class, int.class).invoke(terminal, position.x, position.y, 0);
    }

    private static Point panelSlotPosition(QuickEncodingTerminalGui terminal, Object panel, int relativeX,
        int relativeY) throws Exception {
        return mapPanelPoint(panel, terminal.getGuiLeft() + relativeX + 8, terminal.getGuiTop() + relativeY + 8);
    }

    private static Point mapPanelPoint(Object panel, int logicalX, int logicalY) throws Exception {
        int x = (int) method(panel.getClass(), "screenX", int.class).invoke(panel, logicalX);
        int y = (int) method(panel.getClass(), "screenY", int.class).invoke(panel, logicalY);
        return new Point(x, y);
    }

    private record PanelLayout(int x, int y, float scale) {}

    private void checkRecipePoolServer(EntityPlayerMP player) throws Exception {
        if (recipePoolAccess == null) {
            World world = player.worldObj;
            int x = (int) Math.floor(player.posX) + 2;
            int y = (int) Math.floor(player.posY) + 1;
            int z = (int) Math.floor(player.posZ);
            var blocks = AEApi.instance()
                .definitions()
                .blocks();
            placeFixtureBlock(
                world,
                x,
                y,
                z,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                world,
                x - 1,
                y,
                z,
                blocks.wireless()
                    .maybeStack(1)
                    .get());
            recipePoolAccess = (TileWireless) world.getTileEntity(x - 1, y, z);
            recipePoolAccess.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);

            for (int offset = 0; offset < RECIPE_POOL_TARGETS; offset++) {
                placeFixtureBlock(
                    world,
                    x + 1,
                    y,
                    z + offset,
                    blocks.iface()
                        .maybeStack(1)
                        .get());
                TileInterface target = (TileInterface) world.getTileEntity(x + 1, y, z + offset);
                target.setSide(ForgeDirection.WEST);
                ItemList machine = offset == RECIPE_POOL_TARGETS - 1 ? ItemList.Machine_MV_Macerator
                    : ItemList.Machine_LV_Macerator;
                placeFixtureMachine(world, x + 2, y, z + offset, machine.get(1));
                matchingInterfaces.add(target);
            }

            placeFixtureBlock(
                world,
                x,
                y,
                z + 1,
                blocks.iface()
                    .maybeStack(1)
                    .get());
            otherPoolInterface = (TileInterface) world.getTileEntity(x, y, z + 1);
            otherPoolInterface.setSide(ForgeDirection.NORTH);
            placeFixtureMachine(world, x, y, z + 2, ItemList.Machine_LV_Compressor.get(1));
            placeRoutingTunnels(player, x, y + 2, z - 5);
            providerRepeater = placeRoutingRepeater(player, x, y + 2, z - 9, ForgeDirection.EAST);
            accessorRepeater = placeRoutingRepeater(player, x + 1, y + 2, z - 9, ForgeDirection.WEST);
            return;
        }
        if (recipePoolFixtureStep == 0) {
            if (++networkTicks > 240) throw new AssertionError("recipe pool fixture network did not activate");
            if (!recipePoolAccess.isActive() || recipePoolAccess.getLocatableSerial() == 0
                || !otherPoolInterface.getProxy()
                    .isActive()
                || recipePoolTunnels.stream()
                    .anyMatch(
                        tunnel -> !tunnel.getProxy()
                            .isActive())
                || !providerRepeater.getProxy()
                    .isActive()
                || !accessorRepeater.getProxy()
                    .isActive()
                || matchingInterfaces.stream()
                    .anyMatch(
                        target -> !target.getProxy()
                            .isActive()))
                return;

            checkRoutingTunnels(player);
            checkRoutingRepeaterDirection();
            checkRoutingSupport(player);
            var container = openFixtureTerminal(player, "Recipe pool matches QA");
            IInventory patterns = encodedPatterns(container);
            patterns.setInventorySlotContents(
                0,
                AEApi.instance()
                    .definitions()
                    .materials()
                    .blankPattern()
                    .maybeStack(3)
                    .get());
            patterns.setInventorySlotContents(1, pattern(7));
            container.detectAndSendChanges();
            recipePoolFixtureStep = 1;
            return;
        }
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer container)) {
            throw new AssertionError("wireless terminal closed during recipe pool checks");
        }
        IInventory terminalPatterns = encodedPatterns(container);
        String draftPool = ((DualTerminalGuiObject) container.getPatternTerminal()).getRecipeMapName();
        switch (recipePoolFixtureStep) {
            case 1 -> {
                if (RecipeMaps.maceratorRecipes.unlocalizedName.equals(draftPool)) recipePoolFixtureStep = 2;
            }
            case 3 -> {
                if (terminalPatterns.getStackInSlot(1) != null) return;
                assertBlankCount(terminalPatterns, 2);
                for (TileInterface target : matchingInterfaces) {
                    if (target == matchingInterfaces.get(0)) {
                        IInventory full = target.getPatterns();
                        for (int slot = 0; slot < target.numSlots(); slot++) {
                            if (!ItemStack.areItemStacksEqual(full.getStackInSlot(slot), pattern(10 + slot))) {
                                throw new AssertionError("the full interface's old patterns changed");
                            }
                        }
                    } else {
                        assertPatternInventory(
                            target.getPatterns(),
                            target.zCoord == expectedUploadZ ? expectedUploadedPattern : null,
                            "ME interface at z=" + target.zCoord);
                    }
                    if (target.zCoord == expectedUploadZ) assertRememberedUpload(player, target);
                }
                assertPatternInventory(otherPoolInterface.getPatterns(), null, "compressor ME interface");
                boolean recoveredOldOutput = false;
                for (ItemStack stack : player.inventory.mainInventory) {
                    if (ItemStack.areItemStacksEqual(pattern(7), stack)) recoveredOldOutput = true;
                }
                if (!recoveredOldOutput) throw new AssertionError("old output was not recovered in inventory");
                namedRoutingPattern = expectedUploadedPattern.copy();
                recipePoolFixtureStep = 4;
            }
            case 5 -> {
                buildRecipePoolBlastFurnace(player.worldObj);
                recipePoolFixtureStep = 6;
                networkTicks = 0;
            }
            case 6 -> {
                if (++networkTicks > 240) throw new AssertionError("furnace ME pattern input bus did not activate");
                if (recipePoolPatternBus.getProxy()
                    .isActive()) recipePoolFixtureStep = 7;
            }
            case 7 -> {
                if (RecipeMaps.blastFurnaceRecipes.unlocalizedName.equals(draftPool)) recipePoolFixtureStep = 8;
            }
            case 9 -> {
                if (terminalPatterns.getStackInSlot(1) != null) return;
                assertBlankCount(terminalPatterns, 1);
                assertPatternInventory(recipePoolPatternBus.getPatterns(), expectedUploadedPattern, "furnace ME bus");
                assertRememberedUpload(player, recipePoolPatternBus);
                expectedExtractedPattern = expectedUploadedPattern.copy();
                recipePoolFixtureStep = 10;
            }
            case 11 -> {
                IInventory oldPatterns = recipePoolPatternBus.getPatterns();
                for (int slot = 0; slot < oldPatterns.getSizeInventory(); slot++) {
                    if (oldPatterns.getStackInSlot(slot) != null) return;
                }
                assertBlankCount(terminalPatterns, 0);
                if (!ItemStack.areItemStacksEqual(expectedUploadedPattern, terminalPatterns.getStackInSlot(1))) {
                    throw new AssertionError("duplicate extraction changed the new output");
                }
                int extracted = 0;
                for (ItemStack stack : player.inventory.mainInventory) {
                    if (ItemStack.areItemStacksEqual(expectedExtractedPattern, stack)) extracted++;
                }
                if (extracted != 1)
                    throw new AssertionError("expected one older pattern in inventory, found " + extracted);
                recipePoolFixtureStep = 12;
            }
            case 13 -> {
                if (!checkNetworkCapacityCard(player)) return;
                recipePoolFixtureStep = 14;
            }
            case 15 -> {
                buildNamedFactory(player);
                networkTicks = 0;
                recipePoolFixtureStep = 16;
            }
            case 16 -> {
                if (!connectRoutingChambers(namedChambers)) return;
                var setup = PatternContents.of(namedRoutingPattern, player.worldObj)
                    .virtualSetup();
                String key = RememberedChoices.key(RecipeMaps.maceratorRecipes.unlocalizedName, setup, null);
                RememberedChoices.remember(player, key, namedChambers.get(0));
                RememberedChoices.remember(player, key, namedChambers.get(1));
                namedChambers.get(1)
                    .getPatterns()
                    .setInventorySlotContents(0, namedRoutingPattern.copy());
                terminalPatterns.setInventorySlotContents(1, namedRoutingPattern.copy());
                container.detectAndSendChanges();
                recipePoolFixtureStep = 17;
            }
            case 18 -> {
                ItemStack inferred = namedRoutingPattern.copy();
                PatternRecipeMap.write(inferred, null);
                terminalPatterns.setInventorySlotContents(1, inferred);
                container.detectAndSendChanges();
                recipePoolFixtureStep = 19;
            }
            case 20 -> {
                namedChambers.get(2)
                    .setTerminalRecipeMap(RecipeMaps.assemblerRecipes.unlocalizedName);
                terminalPatterns.setInventorySlotContents(
                    0,
                    AEApi.instance()
                        .definitions()
                        .materials()
                        .blankPattern()
                        .maybeStack(1)
                        .get());
                terminalPatterns.setInventorySlotContents(1, null);
                container.detectAndSendChanges();
                recipePoolFixtureStep = 21;
            }
            case 21 -> {
                if (RecipeMaps.assemblerRecipes.unlocalizedName.equals(draftPool)) recipePoolFixtureStep = 22;
            }
            case 23 -> {
                if (terminalPatterns.getStackInSlot(1) != null) return;
                assertPatternInventory(
                    namedChambers.get(2)
                        .getPatterns(),
                    expectedUploadedPattern,
                    "assembler-configured Joint Factory chamber");
                assertRememberedUpload(player, namedChambers.get(2));
                recipePoolFixtureStep = 24;
            }
            case 25 -> {
                buildHadronRoutingFixture(player);
                networkTicks = 0;
                recipePoolFixtureStep = 26;
            }
            case 26 -> {
                if (!connectRoutingChambers(hadronChambers)) return;
                String pool = RecipeMaps.fluidExtractionRecipes.unlocalizedName;
                expectedUploadedPattern = fluidExtractionPattern();
                var setup = PatternContents.of(expectedUploadedPattern, player.worldObj)
                    .virtualSetup();
                RememberedChoices.remember(player, RememberedChoices.key(pool, setup, null), hadronChambers.get(1));
                terminalPatterns.setInventorySlotContents(1, expectedUploadedPattern.copy());
                container.detectAndSendChanges();
                recipePoolFixtureStep = 27;
            }
            case 28 -> {
                if (terminalPatterns.getStackInSlot(1) != null) return;
                assertPatternInventory(
                    hadronChambers.get(0)
                        .getPatterns(),
                    expectedUploadedPattern,
                    "Hadron Fluid Extraction chamber");
                assertPatternInventory(
                    hadronChambers.get(1)
                        .getPatterns(),
                    null,
                    "Hadron Autoclave chamber");
                assertPatternInventory(
                    hadronChambers.get(2)
                        .getPatterns(),
                    null,
                    "Hadron unnamed-pool chamber");
                recipePoolFixtureStep = 29;
            }
            case 30 -> {
                expectedUploadedPattern = namedRoutingPattern.copy();
                expectedUploadedPattern.getTagCompound()
                    .setBoolean("gtnrQaDuplicateScope", true);
                duplicateScopeAlternative = pattern(7);
                duplicateScopeAlternative.getTagCompound()
                    .setTag(
                        "out",
                        expectedUploadedPattern.getTagCompound()
                            .getTag("out")
                            .copy());
                int remaining = RecipePoolMatches.MAX_CONFLICTS + 1;
                for (TileInterface target : matchingInterfaces.subList(0, RECIPE_POOL_TARGETS - 2)) {
                    if (target.getWorldObj()
                        .getTileEntity(target.xCoord, target.yCoord, target.zCoord) != target
                        || !target.getProxy()
                            .isActive()) {
                        throw new AssertionError("bulk conflict source is inactive at " + target.zCoord);
                    }
                    for (int slot = 0; remaining > 0 && slot < target.numSlots(); slot++) {
                        if (target == matchingInterfaces.get(0) && slot == 0) {
                            target.getPatterns()
                                .setInventorySlotContents(slot, duplicateScopeAlternative.copy());
                            continue;
                        }
                        target.getPatterns()
                            .setInventorySlotContents(slot, expectedUploadedPattern.copy());
                        remaining--;
                    }
                }
                if (remaining != 0) throw new AssertionError("not enough fixture slots for the conflict list cap");
                matchingInterfaces.get(RECIPE_POOL_TARGETS - 1)
                    .getPatterns()
                    .setInventorySlotContents(0, null);
                terminalPatterns.setInventorySlotContents(1, expectedUploadedPattern.copy());
                container.detectAndSendChanges();
                recipePoolFixtureStep = 31;
            }
            case 32 -> {
                if (terminalPatterns.getStackInSlot(1) != null) return;
                IInventory first = matchingInterfaces.get(0)
                    .getPatterns();
                if (!ItemStack.areItemStacksEqual(first.getStackInSlot(0), duplicateScopeAlternative)) {
                    throw new AssertionError("bulk extraction removed a different recipe with the same output");
                }
                int remaining = 0;
                for (TileInterface source : matchingInterfaces.subList(0, RECIPE_POOL_TARGETS - 2)) {
                    for (int slot = 0; slot < source.numSlots(); slot++) {
                        if (Patterns.sameEncodedPattern(
                            expectedUploadedPattern,
                            source.getPatterns()
                                .getStackInSlot(slot))) {
                            remaining++;
                        }
                    }
                }
                int extracted = Arrays.stream(player.inventory.mainInventory)
                    .filter(stack -> Patterns.sameEncodedPattern(expectedUploadedPattern, stack))
                    .mapToInt(stack -> stack.stackSize)
                    .sum();
                if (remaining != 1 || extracted != RecipePoolMatches.MAX_CONFLICTS) {
                    throw new AssertionError(
                        "bulk extraction expected " + RecipePoolMatches.MAX_CONFLICTS
                            + " recovered and one remaining, got "
                            + extracted
                            + " recovered and "
                            + remaining
                            + " remaining");
                }
                IInventory destination = matchingInterfaces.get(RECIPE_POOL_TARGETS - 1)
                    .getPatterns();
                assertPatternInventory(destination, expectedUploadedPattern, "bulk conflict fixture destination");
                destination.setInventorySlotContents(0, namedRoutingPattern.copy());
                for (TileInterface source : matchingInterfaces.subList(0, RECIPE_POOL_TARGETS - 2)) {
                    for (int slot = 0; slot < source.numSlots(); slot++) {
                        source.getPatterns()
                            .setInventorySlotContents(
                                slot,
                                source == matchingInterfaces.get(0) ? pattern(10 + slot) : null);
                    }
                }
                for (int slot = 0; slot < player.inventory.mainInventory.length; slot++) {
                    if (Patterns.sameEncodedPattern(expectedUploadedPattern, player.inventory.getStackInSlot(slot))) {
                        player.inventory.setInventorySlotContents(slot, null);
                    }
                }
                player.inventory.markDirty();
                player.inventoryContainer.detectAndSendChanges();
                recipePoolFixtureStep = 33;
            }
        }
    }

    private void giveFixtureTerminal(EntityPlayerMP player, String name) {
        ItemStack stack = GTNRItemList.WirelessDualInterfaceTerminal.get(1);
        ((IWirelessTermHandler) stack.getItem())
            .setEncryptionKey(stack, String.valueOf(recipePoolAccess.getLocatableSerial()), name);
        ((IAEItemPowerStorage) stack.getItem()).injectAEPower(stack, 100000);
        player.inventory.setInventorySlotContents(0, stack);
        player.inventoryContainer.detectAndSendChanges();
    }

    private QuickEncodingTerminalContainer openFixtureTerminal(EntityPlayerMP player, String name) {
        giveFixtureTerminal(player, name);
        WirelessTerminalSession.open(player, 0, WirelessTerminalGuiType.WirelessDualInterfaceTerminal);
        if (!(player.openContainer instanceof QuickEncodingTerminalContainer container)) {
            throw new AssertionError("linked wireless terminal did not open");
        }
        return container;
    }

    private void buildNamedFactory(EntityPlayerMP player) {
        World world = player.worldObj;
        // Keep the wireless terminal and power cell. Remove only the unused fixtures to free channels.
        for (int index = 1; index < RECIPE_POOL_TARGETS - 1; index++) {
            var tile = matchingInterfaces.get(index);
            world.setBlockToAir(tile.xCoord, tile.yCoord, tile.zCoord);
        }

        int x = recipePoolAccess.xCoord;
        int y = 80;
        int z = recipePoolAccess.zCoord + 12;
        var controller = placeJointFactory(player, x, y, z);
        var factory = (UniversalJointFactory) controller.getMetaTileEntity();
        List<String> names = List
            .of(REMEMBERED_CHAMBER, exactChamberName + BACKUP_SUFFIX, exactChamberName, ALIASED_CHAMBER);
        for (int index = 0; index < names.size(); index++) {
            int offset = index == 3 ? -5 : 3 + index;
            var tile = placeFactoryPart(player, x + offset, y, z, GTNRItemList.CrossRecipeMEPatternBuffer.get(1));
            namedChambers.add((CrossRecipeMEPatternBuffer) tile.getMetaTileEntity());
        }
        int mode = factory.getAvailableRecipeMaps()
            .indexOf(RecipeMaps.maceratorRecipes);
        if (mode < 0) throw new AssertionError("the named Joint Factory has no macerator mode");
        factory.setMachineMode(mode);
        if (!factory.checkStructure(true, controller) || factory.getRecipeMap() != RecipeMaps.maceratorRecipes
            || !factory.mDualInputHatches.containsAll(namedChambers)) {
            throw new AssertionError("the Joint Factory did not form with its four cross-recipe hatches");
        }
        namedChambers.get(1)
            .setTerminalRecipeMap(RecipeMaps.compressorRecipes.unlocalizedName);
        namedChambers.get(2)
            .setTerminalRecipeMap(RecipeMaps.maceratorRecipes.unlocalizedName);
        namedChambers.get(3)
            .setTerminalRecipeMap(RecipeMaps.maceratorRecipes.unlocalizedName);
        for (int index = 0; index < names.size(); index++) namedChambers.get(index)
            .setCustomName(names.get(index));
        if (!RecipeMaps.compressorRecipes.unlocalizedName.equals(
            namedChambers.get(1)
                .getTerminalRecipeMap())) {
            throw new AssertionError("the different-pool fixture chamber was not configured");
        }
    }

    private static BaseMetaTileEntity placeJointFactory(EntityPlayerMP player, int x, int y, int z) {
        var controller = placeFactoryPart(player, x, y, z, GTNRItemList.UniversalJointFactory.get(1));
        controller.disableWorking();
        var factory = (UniversalJointFactory) controller.getMetaTileEntity();
        factory.fixAllIssues();
        factory.construct(new ItemStack(Items.stick), false);
        var energy = placeFactoryPart(player, x - 4, y, z, ItemList.Hatch_Energy_HV.get(1));
        placeFactoryPart(player, x - 3, y, z, ItemList.Hatch_Input_Bus_LV.get(1));
        placeFactoryPart(player, x - 2, y, z, ItemList.Hatch_Output_Bus_LV.get(1));
        placeFactoryPart(player, x - 1, y, z, ItemList.Hatch_Maintenance.get(1));
        placeFactoryPart(player, x + 1, y, z, ItemList.Hatch_Input_LV.get(1));
        placeFactoryPart(player, x + 2, y, z, ItemList.Hatch_Output_LV.get(1));
        energy.setStoredEU(((MTEHatchEnergy) energy.getMetaTileEntity()).maxEUStore());
        return controller;
    }

    private static BaseMetaTileEntity placeFactoryPart(EntityPlayerMP player, int x, int y, int z, ItemStack stack) {
        BaseMetaTileEntity tile = placeFixtureMachine(player.worldObj, x, y, z, stack);
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.setOwnerName(player.getCommandSenderName());
        tile.setOwnerUuid(player.getUniqueID());
        return tile;
    }

    private void buildHadronRoutingFixture(EntityPlayerMP player) {
        // The named factory is already verified. Free its synthetic ME links without breaking its structure.
        var connections = new ArrayList<IGridConnection>();
        for (var chamber : namedChambers) chamber.getProxy()
            .getNode()
            .getConnections()
            .forEach(connections::add);
        connections.forEach(IGridConnection::destroy);

        int x = recipePoolAccess.xCoord + 40;
        int y = 80;
        int z = recipePoolAccess.zCoord + 12;
        var controller = placeFactoryPart(player, x, y, z, GTNRItemList.HadronCatalyticRefinery.get(1));
        controller.disableWorking();
        var refinery = (HadronCatalyticRefinery) controller.getMetaTileEntity();
        refinery.fixAllIssues();
        refinery.construct(new ItemStack(Items.stick), false);
        var energy = placeFactoryPart(player, x - 3, y, z, ItemList.Hatch_Energy_HV.get(1));
        placeFactoryPart(player, x - 2, y, z, ItemList.Hatch_Output_LV.get(1));
        placeFactoryPart(player, x - 1, y, z, ItemList.Hatch_Maintenance.get(1));
        for (int offset = 1; offset <= 3; offset++) {
            var tile = placeFactoryPart(player, x + offset, y, z, GTNRItemList.CrossRecipeMEPatternBuffer.get(1));
            hadronChambers.add((CrossRecipeMEPatternBuffer) tile.getMetaTileEntity());
        }
        int mode = refinery.getAvailableRecipeMaps()
            .indexOf(RecipeMaps.autoclaveRecipes);
        if (mode < 0) throw new AssertionError("the Hadron refinery has no Autoclave mode");
        refinery.setMachineMode(mode);
        if (!refinery.checkStructure(true, controller) || refinery.getRecipeMap() != RecipeMaps.autoclaveRecipes
            || !refinery.mDualInputHatches.containsAll(hadronChambers)) {
            throw new AssertionError("the Hadron refinery did not form with its cross-recipe chambers");
        }
        hadronChambers.get(0)
            .setTerminalRecipeMap(RecipeMaps.fluidExtractionRecipes.unlocalizedName);
        hadronChambers.get(0)
            .setCustomName("QA Hadron Extractor");
        hadronChambers.get(1)
            .setTerminalRecipeMap(RecipeMaps.autoclaveRecipes.unlocalizedName);
        hadronChambers.get(1)
            .setCustomName(
                StatCollector
                    .translateToLocal(RecipeMaps.fluidExtractionRecipes.getDefaultRecipeCategory().unlocalizedName));
        hadronChambers.get(2)
            .setCustomName("QA Hadron Unset");
        if (!RecipeMaps.autoclaveRecipes.unlocalizedName.equals(
            hadronChambers.get(1)
                .getAssignedTerminalRecipeMap())) {
            throw new AssertionError("the Hadron mismatched chamber was not assigned");
        }
        energy.setStoredEU(((MTEHatchEnergy) energy.getMetaTileEntity()).maxEUStore());
    }

    private static ItemStack fluidExtractionPattern() {
        var recipe = RecipeMaps.fluidExtractionRecipes.getAllRecipes()
            .stream()
            .filter(
                candidate -> candidate.mEUt > 0 && candidate.mEUt <= GTValues.V[VoltageIndex.HV]
                    && candidate.mInputs.length == 1
                    && candidate.mInputs[0] != null
                    && candidate.mInputs[0].stackSize > 0
                    && candidate.mFluidInputs.length == 0
                    && candidate.mOutputs.length == 0
                    && candidate.mFluidOutputs.length == 1)
            .findFirst()
            .orElseThrow(() -> new AssertionError("no deterministic fluid-only Fluid Extraction test recipe"));
        ItemStack pattern = processingPattern(
            AEFluidStack.create(recipe.mFluidOutputs[0]),
            AEItemStack.create(recipe.mInputs[0]));
        PatternRecipeMap.write(pattern, RecipeMaps.fluidExtractionRecipes.unlocalizedName);
        return pattern;
    }

    private boolean connectRoutingChambers(List<CrossRecipeMEPatternBuffer> chambers) throws Exception {
        if (++networkTicks > 300)
            throw new AssertionError("the cross-recipe fixture hatches did not connect to the QA grid");
        var anchor = recipePoolAccess.getActionableNode();
        for (var chamber : chambers) {
            var node = chamber.getProxy()
                .getNode();
            if (node == null || node.getGrid() == null) return false;
            if (node.getGrid() != anchor.getGrid()) {
                // Both ends are actual loaded AE nodes. The direct QA link saves a long cable run at y=80.
                AEApi.instance()
                    .createGridConnection(node, anchor);
                return false;
            }
            if (!node.isActive()) return false;
        }
        return true;
    }

    private void assertRememberedUpload(EntityPlayerMP player, IInterfaceViewable provider) {
        var setup = PatternContents.of(expectedUploadedPattern, player.worldObj)
            .virtualSetup();
        String key = RememberedChoices.key(PatternRecipeMap.name(expectedUploadedPattern), setup, expectedRecipeOutput);
        List<RememberedChoices.ProviderKey> found = RememberedChoices.lookup(player, key);
        if (found.isEmpty() || !found.get(0)
            .equals(RememberedChoices.providerKey(provider))) {
            throw new AssertionError("the successful routing action did not remember its actual provider");
        }
    }

    private void placeRoutingTunnels(EntityPlayerMP player, int x, int y, int z) {
        World world = player.worldObj;
        var definitions = AEApi.instance()
            .definitions();
        var parts = definitions.parts();
        placeFixtureBlock(
            world,
            x - 1,
            y,
            z,
            definitions.blocks()
                .energyCellCreative()
                .maybeStack(1)
                .get());
        for (int offset = 0; offset < 3; offset++) {
            int partX = x + offset;
            var cable = parts.cableGlass()
                .stack(AEColor.Transparent, 1);
            var tunnel = parts.p2PTunnelMEInterface()
                .maybeStack(1)
                .get();
            if (!PartPlacement.placeItemPart(cable, player, world, partX, y, z, ForgeDirection.DOWN)
                || !PartPlacement.placeItemPart(tunnel, player, world, partX, y, z, ForgeDirection.SOUTH)) {
                throw new AssertionError("could not place the ME interface tunnel fixture at " + partX);
            }
            var host = PartPlacement.getExistingHost(world.getTileEntity(partX, y, z));
            recipePoolTunnels.add((PartP2PInterface) host.getPart(ForgeDirection.SOUTH));
        }
        placeFixtureMachine(world, x + 1, y, z + 1, ItemList.Machine_LV_Macerator.get(1));
        placeFixtureMachine(world, x + 2, y, z + 1, ItemList.Machine_LV_Compressor.get(1));
    }

    private void checkRoutingTunnels(EntityPlayerMP player) throws Exception {
        var input = recipePoolTunnels.get(0);
        var matchingOutput = recipePoolTunnels.get(1);
        var wrongOutput = recipePoolTunnels.get(2);
        var cache = input.getProxy()
            .getP2P();
        long frequency = 42;
        cache.updateFreq(input, frequency);
        matchingOutput.output = true;
        cache.updateFreq(matchingOutput, frequency);
        if (matchingOutput.getInput() != input) throw new AssertionError("the matching P2P output did not link");

        var map = RecipeMaps.maceratorRecipes;
        ItemStack pattern = map.getAllRecipes()
            .stream()
            .filter(
                recipe -> recipe.mEUt > 0 && recipe.mEUt <= GTValues.V[VoltageIndex.LV]
                    && recipe.mInputs.length == 1
                    && recipe.mInputs[0] != null
                    && recipe.mInputs[0].stackSize > 0
                    && recipe.mOutputs.length == 1
                    && recipe.mOutputs[0] != null
                    && recipe.mOutputs[0].stackSize > 0
                    && recipe.mFluidInputs.length == 0
                    && recipe.mFluidOutputs.length == 0
                    && recipe.getOutputChance(0) >= 10000)
            .map(recipe -> processingPattern(recipe.mOutputs[0], AEItemStack.create(recipe.mInputs[0])))
            .filter(candidate -> {
                var contents = PatternContents.of(candidate, player.worldObj);
                return contents.recipeIn(map, List.of()) != null && !contents.startsOtherRecipe(map, List.of());
            })
            .findFirst()
            .orElseThrow(() -> new AssertionError("no simple LV macerator recipe for the P2P fixture"));
        PatternRecipeMap.write(pattern, map.unlocalizedName);
        var grid = input.getProxy()
            .getGrid();
        var eligible = RecipeRoutingSearch.find(player, grid, pattern, "")
            .rows();
        if (eligible.size() != 1 || eligible.get(0)
            .provider() != input
            || !eligible.get(0)
                .available()) {
            throw new AssertionError("a compatible tunnel must offer its input once: " + eligible);
        }

        wrongOutput.output = true;
        cache.updateFreq(wrongOutput, frequency);
        if (wrongOutput.getInput() != input) throw new AssertionError("the mismatching P2P output did not link");

        var mixed = RecipeRoutingSearch.find(player, grid, pattern, "")
            .rows();
        if (mixed.stream()
            .anyMatch(RecipeRoutingSearch.Row::available)
            || RecipeRoutingSearch.canPlace(player, grid, pattern, eligible.get(0))) {
            throw new AssertionError("the compressor branch did not block the macerator pattern: " + mixed);
        }
        System.out.println("[quick-terminal-render-qa] PASS mixed interface tunnel rejected on lookup and upload");
    }

    private static PartPatternRepeater placeRoutingRepeater(EntityPlayerMP player, int x, int y, int z,
        ForgeDirection side) {
        World world = player.worldObj;
        var definitions = AEApi.instance()
            .definitions();
        var parts = definitions.parts();
        var repeater = parts.patternRepeater()
            .maybeStack(1)
            .get();
        var cable = parts.cableGlass()
            .stack(AEColor.Transparent, 1);
        placeFixtureBlock(
            world,
            x - side.offsetX,
            y,
            z,
            definitions.blocks()
                .energyCellCreative()
                .maybeStack(1)
                .get());
        if (!PartPlacement.placeItemPart(repeater, player, world, x, y, z, side)
            || !PartPlacement.placeItemPart(cable, player, world, x, y, z, ForgeDirection.DOWN)) {
            throw new AssertionError("could not place the pattern repeater fixture at " + x);
        }
        var host = PartPlacement.getExistingHost(world.getTileEntity(x, y, z));
        return (PartPatternRepeater) host.getPart(side);
    }

    private void checkRoutingRepeaterDirection() throws Exception {
        setRepeaterProvider(providerRepeater);
        var providerGrid = providerRepeater.getProxy()
            .getGrid();
        var accessorGrid = accessorRepeater.getProxy()
            .getGrid();
        if (providerGrid == accessorGrid || providerRepeater.getPair() != accessorRepeater
            || accessorRepeater.getPair() != providerRepeater) {
            throw new AssertionError("the repeaters must pair across separate grids");
        }
        if (!GridAccess.linkedGrids(providerGrid)
            .equals(List.of(providerGrid, accessorGrid))
            || !GridAccess.linkedGrids(accessorGrid)
                .equals(List.of(accessorGrid))) {
            throw new AssertionError("a pattern repeater must expose the accessor grid only to the provider");
        }
        setRepeaterProvider(accessorRepeater);
        if (!GridAccess.linkedGrids(providerGrid)
            .equals(List.of(providerGrid))
            || !GridAccess.linkedGrids(accessorGrid)
                .equals(List.of(accessorGrid))) {
            throw new AssertionError("two repeater providers must not expose either grid");
        }
        System.out.println("[quick-terminal-render-qa] PASS directional pattern repeater reachability");
    }

    private static void setRepeaterProvider(PartPatternRepeater repeater) {
        var nbt = new NBTTagCompound();
        repeater.writeToNBT(nbt);
        nbt.setBoolean(PartPatternRepeater.NBT_MODE, true);
        repeater.readFromNBT(nbt);
        repeater.gridChanged();
    }

    private void checkRoutingSupport(EntityPlayerMP player) {
        checkRoutingQuantities(player.worldObj);
        String key = RememberedChoices.key(
            "gtneverreset.qa.recipe_pool",
            List.of(new ItemStack(Items.stick), new ItemStack(Items.feather)),
            null);
        String reordered = RememberedChoices.key(
            "gtneverreset.qa.recipe_pool",
            List.of(new ItemStack(Items.feather), new ItemStack(Items.stick)),
            null);
        if (!key.equals(reordered) || !RememberedChoices.lookup(player, key)
            .isEmpty()) {
            throw new AssertionError("unexpected remembered recipe key before learning");
        }
        for (int index = 0; index < 4; index++) RememberedChoices.remember(player, key, matchingInterfaces.get(index));
        RememberedChoices.remember(player, key, matchingInterfaces.get(0));
        var expected = List.of(
            RememberedChoices.providerKey(matchingInterfaces.get(0)),
            RememberedChoices.providerKey(matchingInterfaces.get(3)),
            RememberedChoices.providerKey(matchingInterfaces.get(2)));
        if (!RememberedChoices.lookup(player, key)
            .equals(expected)) {
            throw new AssertionError("remembered destinations did not refresh recency within their cap");
        }

        var grid = recipePoolAccess.getGrid();
        ItemStack card = AEApi.instance()
            .definitions()
            .materials()
            .cardPatternCapacity()
            .maybeStack(1)
            .get();
        player.inventory.setInventorySlotContents(3, card);
        int slots = otherPoolInterface.numSlots();
        if (!CapacityCards.canInstall(otherPoolInterface) || !CapacityCards.canSource(grid, recipePoolAccess, player)
            || player.inventory.getStackInSlot(3) != card
            || card.stackSize != 1) {
            throw new AssertionError("capacity card simulation did not leave the player's source intact");
        }
        if (CapacityCards.install(otherPoolInterface, grid, recipePoolAccess, player) != CapacityCards.Result.INSTALLED
            || player.inventory.getStackInSlot(3) != null
            || otherPoolInterface.numSlots() <= slots) {
            throw new AssertionError("capacity card did not expand the actual interface inventory");
        }

        // This disposable interface is later removed. Clear the test upgrade so it cannot drop into the player.
        IInventory upgrades = otherPoolInterface.getInterfaceDuality()
            .getInventoryByName("upgrades");
        for (int slot = 0; slot < upgrades.getSizeInventory(); slot++) {
            ItemStack installed = upgrades.getStackInSlot(slot);
            if (installed != null && card.isItemEqual(installed)) upgrades.setInventorySlotContents(slot, null);
        }

        TileInterface full = matchingInterfaces.get(0);
        for (int slot = 0; slot < full.numSlots(); slot++) {
            full.getPatterns()
                .setInventorySlotContents(slot, pattern(10 + slot));
        }
    }

    private static void checkRoutingQuantities(World world) {
        var map = RecipeMapBuilder.of("gtnr.qa.quick_terminal_routing_quantities")
            .maxIO(2, 1, 2, 0)
            .build();
        var output = new ItemStack(Items.apple);
        var expectedRecipe = GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.egg))
            .circuit(1)
            .fluidInputs(new FluidStack(FluidRegistry.WATER, 100), new FluidStack(FluidRegistry.WATER, 150))
            .itemOutputs(output.copy())
            .duration(20)
            .eut(16)
            .ignoreCollision()
            .addTo(map)
            .stream()
            .findFirst()
            .orElseThrow(() -> new AssertionError("the repeated-fluid QA recipe did not register"));
        if (expectedRecipe.mFluidInputs.length != 2) {
            throw new AssertionError("the QA recipe must have two separate water inputs");
        }
        if (GTValues.RA.stdBuilder()
            .itemInputs(new ItemStack(Items.egg, 2))
            .circuit(2)
            .fluidInputs(new FluidStack(FluidRegistry.WATER, 250))
            .itemOutputs(new ItemStack(Items.bread))
            .duration(20)
            .eut(16)
            .ignoreCollision()
            .addTo(map)
            .isEmpty()
            || GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(Items.egg))
                .circuit(3)
                .fluidInputs(new FluidStack(FluidRegistry.WATER, 300))
                .itemOutputs(new ItemStack(Items.carrot))
                .duration(20)
                .eut(16)
                .ignoreCollision()
                .addTo(map)
                .isEmpty()) {
            throw new AssertionError("the competing QA recipes did not register");
        }

        var egg = AEItemStack.create(new ItemStack(Items.egg));
        var firstCircuit = GTUtility.getIntegratedCircuit(1);
        var secondCircuit = GTUtility.getIntegratedCircuit(2);
        var thirdCircuit = GTUtility.getIntegratedCircuit(3);
        var correct = PatternContents
            .of(processingPattern(output, egg, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 250))), world);
        var excessFluid = PatternContents
            .of(processingPattern(output, egg, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 251))), world);
        if (correct.recipeIn(map, List.of(firstCircuit)) != expectedRecipe
            || excessFluid.recipeIn(map, List.of(firstCircuit)) != null) {
            throw new AssertionError("pattern matching did not check the sum of repeated fluid inputs");
        }
        if (correct.startsOtherRecipe(map, List.of(firstCircuit, secondCircuit))
            || correct.startsOtherRecipe(map, List.of(firstCircuit, thirdCircuit))) {
            throw new AssertionError("an alternate circuit caused a conflict without sufficient ingredients");
        }
        if (!correct.startsOtherRecipe(map, List.of(firstCircuit, secondCircuit, new ItemStack(Items.egg)))) {
            throw new AssertionError("a competing recipe with the second circuit and enough ingredients was missed");
        }
        checkTaggedRoutingQuantities(map, world);
    }

    private static void checkTaggedRoutingQuantities(RecipeMap<?> map, World world) {
        var first = new ItemStack(Items.paper, 2);
        first.setTagCompound(new NBTTagCompound());
        first.getTagCompound()
            .setString("variant", "A");
        var second = first.copy();
        second.getTagCompound()
            .setString("variant", "B");
        var output = new ItemStack(Items.cookie);
        var recipe = GTValues.RA.stdBuilder()
            .itemInputs(first.copy(), second.copy())
            .itemOutputs(output.copy())
            .duration(20)
            .eut(16)
            .nbtSensitive()
            .ignoreCollision()
            .addTo(map)
            .stream()
            .findFirst()
            .orElseThrow(() -> new AssertionError("the NBT-sensitive QA recipe did not register"));
        var correct = PatternContents
            .of(processingPattern(output, AEItemStack.create(first), AEItemStack.create(second)), world);
        first.stackSize = 1;
        second.stackSize = 3;
        var wrong = PatternContents
            .of(processingPattern(output, AEItemStack.create(first), AEItemStack.create(second)), world);
        if (correct.recipeIn(map, List.of()) != recipe || wrong.recipeIn(map, List.of()) != null) {
            throw new AssertionError("pattern matching did not check the quantity of each NBT-sensitive input");
        }
    }

    private boolean checkNetworkCapacityCard(EntityPlayerMP player) {
        var definitions = AEApi.instance()
            .definitions();
        if (capacityCardDrive == null) {
            // Swap an unused interface for a drive without exceeding the ad-hoc grid's channel limit.
            TileInterface unused = matchingInterfaces.get(1);
            int x = unused.xCoord;
            int y = unused.yCoord;
            int z = unused.zCoord;
            placeFixtureBlock(
                player.worldObj,
                x,
                y,
                z,
                definitions.blocks()
                    .drive()
                    .maybeStack(1)
                    .get());
            capacityCardDrive = (TileDrive) player.worldObj.getTileEntity(x, y, z);
            capacityCardDrive.getInternalInventory()
                .setInventorySlotContents(
                    0,
                    definitions.items()
                        .cell1k()
                        .maybeStack(1)
                        .get());
            networkTicks = 0;
            return false;
        }
        if (++networkTicks > 240) throw new AssertionError("fixture drive did not activate");
        if (!capacityCardDrive.getProxy()
            .isActive()) return false;

        var grid = recipePoolAccess.getGrid();
        var storage = grid.<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        var source = new PlayerSource(player, recipePoolAccess);
        var card = AEItemStack.create(
            definitions.materials()
                .cardPatternCapacity()
                .maybeStack(1)
                .get());
        if (storage.injectItems(card.copy(), Actionable.MODULATE, source) != null) {
            throw new AssertionError("test card did not enter ME storage");
        }
        if (!CapacityCards.canSource(grid, recipePoolAccess, player)
            || storage.extractItems(card.copy(), Actionable.SIMULATE, source) == null) {
            throw new AssertionError("capacity card simulation consumed or missed the ME source");
        }
        ItemStack cardItem = card.getItemStack();
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && cardItem.isItemEqual(stack))
                throw new AssertionError("capacity card fallback still had a player source");
        }
        var target = matchingInterfaces.get(0);
        int slots = target.numSlots();
        var result = CapacityCards.install(target, grid, recipePoolAccess, player);
        int expanded = target.numSlots();
        var remaining = storage.extractItems(card.copy(), Actionable.SIMULATE, source);
        if (result != CapacityCards.Result.INSTALLED || expanded <= slots || remaining != null) {
            throw new AssertionError(
                "network capacity card install=" + result
                    + ", slots "
                    + slots
                    + " -> "
                    + expanded
                    + ", simulated remaining "
                    + (remaining == null ? 0 : remaining.getStackSize()));
        }
        return true;
    }

    private void buildRecipePoolBlastFurnace(World world) {
        // Free the checked compressor's channel before connecting the furnace's native ME bus.
        world.setBlockToAir(otherPoolInterface.xCoord, otherPoolInterface.yCoord, otherPoolInterface.zCoord);
        int x = recipePoolAccess.xCoord + 2;
        int y = recipePoolAccess.yCoord;
        int z = recipePoolAccess.zCoord - 1;
        recipePoolBlastFurnace = placeFixtureMachine(world, x, y, z, ItemList.Machine_Multi_BlastFurnace.get(1));
        recipePoolBlastFurnace.setFrontFacing(ForgeDirection.SOUTH);
        recipePoolBlastFurnace.disableWorking();
        var furnace = (MTEElectricBlastFurnace) recipePoolBlastFurnace.getMetaTileEntity();
        furnace.construct(new ItemStack(Items.stick), false);

        var busTile = placeFixtureMachine(world, x - 1, y, z, ItemList.Hatch_CraftingInput_Bus_ME.get(1));
        busTile.setFrontFacing(ForgeDirection.SOUTH);
        recipePoolPatternBus = (MTEHatchCraftingInputME) busTile.getMetaTileEntity();
        placeFixtureMachine(world, x + 1, y, z, ItemList.Hatch_Energy_MV.get(1)).setFrontFacing(ForgeDirection.SOUTH);
        placeFixtureMachine(world, x - 1, y, z - 1, ItemList.Hatch_Maintenance.get(1))
            .setFrontFacing(ForgeDirection.WEST);
        placeFixtureMachine(world, x + 1, y, z - 1, ItemList.Hatch_Energy_MV.get(1))
            .setFrontFacing(ForgeDirection.EAST);
        placeFixtureMachine(world, x - 1, y, z - 2, ItemList.Hatch_Output_Bus_LV.get(1))
            .setFrontFacing(ForgeDirection.NORTH);
        placeFixtureMachine(world, x, y, z - 2, ItemList.Hatch_Input_LV.get(1)).setFrontFacing(ForgeDirection.NORTH);
        placeFixtureMachine(world, x + 1, y, z - 2, ItemList.Hatch_Output_LV.get(1))
            .setFrontFacing(ForgeDirection.NORTH);
        placeFixtureMachine(world, x, y + 3, z - 1, ItemList.Hatch_Muffler_LV.get(1)).setFrontFacing(ForgeDirection.UP);

        if (!furnace.checkStructure(true, recipePoolBlastFurnace)) {
            var errors = new ArrayList<gregtech.api.structure.error.StructureError>();
            furnace.checkMachine(recipePoolBlastFurnace, null, errors);
            throw new AssertionError("the real Electric Blast Furnace did not form: " + errors);
        }
        if (!furnace.mDualInputHatches.contains(recipePoolPatternBus) || furnace.mEnergyHatches.size() != 2) {
            throw new AssertionError("the formed furnace did not register its ME bus and both MV energy hatches");
        }
    }

    private static IInventory encodedPatterns(QuickEncodingTerminalContainer container) {
        return container.getPatternTerminal()
            .getInventoryByName("pattern");
    }

    private static void placeFixtureBlock(World world, int x, int y, int z, ItemStack stack) {
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private static BaseMetaTileEntity placeFixtureMachine(World world, int x, int y, int z, ItemStack stack) {
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        BaseMetaTileEntity machine = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        machine.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        return machine;
    }

    private static void assertPatternInventory(IInventory patterns, ItemStack expected, String target) {
        int count = 0;
        for (int slot = 0; slot < patterns.getSizeInventory(); slot++) {
            ItemStack actual = patterns.getStackInSlot(slot);
            if (actual == null) continue;
            if (!ItemStack.areItemStacksEqual(expected, actual)) {
                throw new AssertionError("unexpected pattern inserted at " + target);
            }
            count++;
        }
        if (count != (expected == null ? 0 : 1)) {
            throw new AssertionError("incorrect pattern count at " + target + ": " + count);
        }
    }

    private void checkRecipePoolClient(Minecraft minecraft) throws Exception {
        String maceratorPool = RecipeMaps.maceratorRecipes.unlocalizedName;
        String furnacePool = RecipeMaps.blastFurnaceRecipes.unlocalizedName;
        String assemblerPool = RecipeMaps.assemblerRecipes.unlocalizedName;
        if (step == 1 || step == 9) {
            if (!(minecraft.currentScreen instanceof GuiCraftingRecipe nei)) return;
            expectedRecipeOutput = transferNeiRecipe(nei, step == 1 ? maceratorPool : furnacePool);
            if (expectedRecipeOutput != null) step++;
            return;
        }
        if (!(minecraft.currentScreen instanceof QuickEncodingTerminalGui terminal)) return;
        var container = (QuickEncodingTerminalContainer) terminal.inventorySlots;
        PatternRoutingPanel panel = PatternRoutingPanel.INSTANCE;
        boolean visible = field(PatternRoutingPanel.class, "visible").getBoolean(panel);
        Method click = method(QuickEncodingTerminalGui.class, "mouseClicked", int.class, int.class, int.class);
        Method key = method(QuickEncodingTerminalGui.class, "keyTyped", char.class, int.class);
        IInventory patterns = encodedPatterns(container);
        RecipePoolMatches results = container.getRecipePoolMatches();
        boolean sidebarCurrent = visible && results != null
            && field(PatternRoutingPanel.class, "observedResult").get(panel) == results
            && !field(PatternRoutingPanel.class, "waiting").getBoolean(panel);

        switch (step) {
            case 0 -> {
                if (recipePoolFixtureStep != 1 || patterns.getStackInSlot(0) == null
                    || patterns.getStackInSlot(1) == null) return;
                ClientConfig.wirelessTerminal.routingHideFull = false;
                assertBlankCount(patterns, 3);
                if (visible) {
                    if (dismissedOldSidebar) throw new AssertionError("the old output reopened its dismissed sidebar");
                    key.invoke(terminal, '\0', Keyboard.KEY_ESCAPE);
                    dismissedOldSidebar = true;
                    return;
                }
                openNeiRecipe(maceratorPool);
            }
            case 2 -> {
                if (recipePoolFixtureStep != 2) return;
                assertBlankCount(patterns, 3);
                if (visible || !ItemStack.areItemStacksEqual(pattern(7), patterns.getStackInSlot(1))) {
                    throw new AssertionError(
                        "ordinary NEI transfer changed the old output or opened the upload sidebar");
                }
                container.requestTakeEncodedPattern(true);
            }
            case 3 -> {
                if (patterns.getStackInSlot(1) != null) return;
                assertBlankCount(patterns, 3);
                checkUploadToolbarBeforeEncode(terminal, click);
                clickEncode(terminal, click);
            }
            case 4 -> {
                if (patterns.getStackInSlot(1) == null
                    || !checkUploadToolbarAfterEncode(terminal, click, patterns, results, visible)) return;
                if (!visible || results == null) return;
                expectedUploadedPattern = assertEncodedRecipe(patterns, minecraft.theWorld, maceratorPool, 2);
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                if (!maceratorPool.equals(results.poolId()) || results.machines()
                    .stream()
                    .filter(RecipePoolMatches.Machine::available)
                    .count() != RECIPE_POOL_TARGETS - 1) {
                    throw new AssertionError("expected five eligible macerators and one full target, got " + results);
                }
                for (TileInterface target : matchingInterfaces) {
                    var machine = results.machines()
                        .stream()
                        .filter(row -> row.x() == target.xCoord && row.y() == target.yCoord && row.z() == target.zCoord)
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("missing matching macerator at " + target.zCoord));
                    boolean full = target == matchingInterfaces.get(0);
                    if (machine.full() != full || machine.available() == full) {
                        throw new AssertionError("incorrect eligibility for " + machine);
                    }
                    boolean mv = target == matchingInterfaces.get(RECIPE_POOL_TARGETS - 1);
                    var expected = mv ? ItemList.Machine_MV_Macerator : ItemList.Machine_LV_Macerator;
                    assertIconAndVoltage(machine, expected.get(1), mv ? VoltageIndex.MV : VoltageIndex.LV);
                }
                screenshot("recipe-pool-matches");
                GuiButton firstRow = panelButtons(panel, "rows").get(0);
                method(QuickEncodingTerminalGui.class, "mouseWheelEvent", int.class, int.class, int.class)
                    .invoke(terminal, firstRow.xPosition + 8, firstRow.yPosition + 3, -1);
                if (field(PatternRoutingPanel.class, "scrollTarget").getFloat(panel) <= 0) {
                    throw new AssertionError("wheel did not move the routing viewport");
                }
            }
            case 5 -> {
                float scroll = field(PatternRoutingPanel.class, "scrollPx").getFloat(panel);
                if (scroll != field(PatternRoutingPanel.class, "scrollTarget").getFloat(panel)) return;
                screenshot("recipe-pool-scrolled");
                TileInterface full = matchingInterfaces.get(0);
                int fullIndex = machineIndexAt(results, full.xCoord, full.yCoord, full.zCoord);
                var filter = (GuiButton) field(PatternRoutingPanel.class, "hideFull").get(panel);
                clickButton(terminal, filter, click);
                if (visibleRoutingEntries(panel).contains(fullIndex)) {
                    throw new AssertionError("Hide full did not remove the full target from the list");
                }
                clickButton(terminal, filter, click);
                if (!visibleRoutingEntries(panel).contains(fullIndex)) {
                    throw new AssertionError("clearing Hide full did not restore the target");
                }
                TileInterface mv = matchingInterfaces.get(RECIPE_POOL_TARGETS - 1);
                int machineIndex = machineIndexAt(results, mv.xCoord, mv.yCoord, mv.zCoord);
                expectedUploadZ = mv.zCoord;
                var search = (GuiTextField) field(PatternRoutingPanel.class, "search").get(panel);
                click.invoke(terminal, search.xPosition + 3, search.yPosition + 3, 0);
                if (!search.isFocused()) throw new AssertionError("click did not focus the upload sidebar search");
                typeRecipePoolSearch(terminal, key, "MV");
                List<Integer> filtered = visibleRoutingEntries(panel);
                if (!List.of(machineIndex)
                    .equals(filtered)) {
                    throw new AssertionError(
                        "voltage search for MV wrote '" + search.getText() + "' and showed rows " + filtered);
                }
                if (field(PatternRoutingPanel.class, "scrollTarget").getFloat(panel) != 0) {
                    throw new AssertionError("search did not clamp scroll to the filtered range");
                }
            }
            case 6 -> {
                if (!sidebarCurrent) return;
                TileInterface mv = matchingInterfaces.get(RECIPE_POOL_TARGETS - 1);
                interfaceListBeforeRouting = embeddedInterfaceList(terminal);
                assertEmbeddedPattern(terminal, mv, null);
                int index = machineIndexAt(results, mv.xCoord, mv.yCoord, mv.zCoord);
                if (!triedStaleUpload) {
                    triedStaleUpload = true;
                    useStaleRoutingSnapshot(container);
                    clickPanelRow(terminal, panel, click, index);
                    return;
                }
                if (matchesBeforeActionTimeout == null) {
                    assertRejectedRoutingAction(panel, results, patterns);
                    matchesBeforeActionTimeout = results;
                    long timeout = field(PatternRoutingPanel.class, "REPLY_TIMEOUT_MS").getLong(null);
                    field(PatternRoutingPanel.class, "actionSentAt")
                        .setLong(panel, System.currentTimeMillis() - timeout);
                    return;
                }
                if (results == matchesBeforeActionTimeout) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                assertRoutingActionCleared(panel, patterns);
                System.out.println("[quick-terminal-render-qa] PASS missing action reply triggers a fresh lookup");
                screenshot("recipe-pool-filtered");
                recipePoolFixtureStep = 3;
                clickPanelRow(terminal, panel, click, index);
            }
            case 7 -> {
                if (recipePoolFixtureStep == 31) {
                    if (!sidebarCurrent || !maceratorPool.equals(results.poolId())
                        || !ItemStack.areItemStacksEqual(expectedUploadedPattern, patterns.getStackInSlot(1))) return;
                    assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                    int conflicts = results.conflicts()
                        .size();
                    long duplicates = results.conflicts()
                        .stream()
                        .filter(RecipePoolMatches.Conflict::samePattern)
                        .count();
                    if (conflicts != RecipePoolMatches.MAX_CONFLICTS || duplicates != conflicts) {
                        throw new AssertionError(
                            "bulk confirmation expected " + RecipePoolMatches.MAX_CONFLICTS
                                + " duplicates, got "
                                + duplicates
                                + " duplicate rows of "
                                + conflicts
                                + " conflict rows");
                    }
                    TileInterface target = matchingInterfaces.get(RECIPE_POOL_TARGETS - 1);
                    clickPanelRow(
                        terminal,
                        panel,
                        click,
                        machineIndexAt(results, target.xCoord, target.yCoord, target.zCoord));
                    recipePoolFixtureStep = 34;
                    return;
                }
                if (recipePoolFixtureStep == 34) {
                    GuiButton yes = (GuiButton) field(PatternRoutingPanel.class, "dialogYes").get(panel);
                    if (!yes.visible) return;
                    screenshot("recipe-pool-bounded-duplicate-confirmation");
                    recipePoolFixtureStep = 32;
                    clickButton(terminal, yes, click);
                    if (field(PatternRoutingPanel.class, "actionSentAt").getLong(panel) == 0) {
                        throw new AssertionError("clicking bulk confirmation did not send the upload action");
                    }
                    return;
                }
                if (recipePoolFixtureStep == 32 && results != null
                    && !results.status()
                        .isUploaded()) {
                    throw new AssertionError("bulk upload failed with " + results.status());
                }
                if (recipePoolFixtureStep == 33) {
                    if (patterns.getStackInSlot(1) != null || results == null) return;
                    assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
                    System.out.println(
                        "[quick-terminal-render-qa] PASS bulk duplicate extraction respects the confirmed list");
                    recipePoolFixtureStep = 5;
                    break;
                }
                if (recipePoolFixtureStep != 4 || patterns.getStackInSlot(1) != null || results == null) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
                assertEmbeddedPattern(
                    terminal,
                    matchingInterfaces.get(RECIPE_POOL_TARGETS - 1),
                    expectedUploadedPattern);
                if (!visibleRoutingEntries(panel).isEmpty()) {
                    throw new AssertionError("upload sidebar retained targets after its output was transferred");
                }
                assertBlankCount(patterns, 2);
                screenshot("recipe-pool-uploaded");
                recipePoolFixtureStep = 30;
                return;
            }
            case 8 -> {
                if (recipePoolFixtureStep != 7) return;
                openNeiRecipe(furnacePool);
            }
            case 10 -> {
                if (recipePoolFixtureStep != 8) return;
                assertBlankCount(patterns, 2);
                if (!visibleRoutingEntries(panel).isEmpty() || patterns.getStackInSlot(1) != null) {
                    throw new AssertionError(
                        "furnace NEI transfer opened the sidebar or encoded before clicking Encode");
                }
                clickEncode(terminal, click);
            }
            case 11 -> {
                if (!visible || results == null || patterns.getStackInSlot(1) == null) return;
                expectedUploadedPattern = assertEncodedRecipe(patterns, minecraft.theWorld, furnacePool, 1);
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                if (!furnacePool.equals(results.poolId()) || results.machines()
                    .stream()
                    .filter(RecipePoolMatches.Machine::available)
                    .count() != 1) {
                    throw new AssertionError("expected one eligible Electric Blast Furnace, got " + results);
                }
                var bus = recipePoolPatternBus.getLocation();
                int furnaceIndex = machineIndexAt(results, bus.x, bus.y, bus.z);
                var furnace = results.machines()
                    .get(furnaceIndex);
                if (!furnace.available()) throw new AssertionError("the formed furnace row is unavailable");
                assertIconAndVoltage(furnace, ItemList.Machine_Multi_BlastFurnace.get(1), VoltageIndex.MV);
                screenshot("recipe-pool-multiblock");
                interfaceListBeforeRouting = embeddedInterfaceList(terminal);
                recipePoolFixtureStep = 9;
                clickPanelRow(terminal, panel, click, furnaceIndex);
            }
            case 12 -> {
                if (recipePoolFixtureStep != 10 || patterns.getStackInSlot(1) != null || results == null) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
                assertEmbeddedPattern(terminal, recipePoolPatternBus, expectedUploadedPattern);
                if (!visibleRoutingEntries(panel).isEmpty()) {
                    throw new AssertionError("furnace upload left actionable routing rows for an empty slot");
                }
                assertBlankCount(patterns, 1);
                screenshot("recipe-pool-multiblock-uploaded");
                System.out.println(
                    "[quick-terminal-render-qa] verified real NEI import, encode, and singleblock/multiblock transfers");
                clickEncode(terminal, click);
            }
            case 13 -> {
                if (!visible || results == null || patterns.getStackInSlot(1) == null) return;
                expectedUploadedPattern = assertEncodedRecipe(patterns, minecraft.theWorld, furnacePool, 0);
                if (results.conflicts()
                    .size() != 1
                    || !results.conflicts()
                        .get(0)
                        .samePattern()) {
                    throw new AssertionError("expected the existing furnace pattern marked as a duplicate: " + results);
                }
            }
            case 14 -> {
                if (!sidebarCurrent) return;
                GuiButton extract = panelButtons(panel, "extractButtons").get(0);
                if (!extract.visible) return;
                interfaceListBeforeRouting = embeddedInterfaceList(terminal);
                assertEmbeddedPattern(terminal, recipePoolPatternBus, expectedExtractedPattern);
                if (!triedStaleExtraction) {
                    triedStaleExtraction = true;
                    useStaleRoutingSnapshot(container);
                    clickButton(terminal, extract, click);
                    return;
                }
                assertRejectedRoutingAction(panel, results, patterns);
                screenshot("recipe-pool-conflicts");
                recipePoolFixtureStep = 11;
                clickButton(terminal, extract, click);
            }
            case 15 -> {
                if (recipePoolFixtureStep != 12 || results == null) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                assertEmbeddedPattern(terminal, recipePoolPatternBus, null);
                if (!visible || !results.conflicts()
                    .isEmpty() || !ItemStack.areItemStacksEqual(expectedUploadedPattern, patterns.getStackInSlot(1))) {
                    throw new AssertionError("the extracted conflict did not refresh the sidebar with its new output");
                }
                recipePoolFixtureStep = 13;
            }
            case 16 -> {
                if (recipePoolFixtureStep != 14) return;
                var search = (GuiTextField) field(PatternRoutingPanel.class, "search").get(panel);
                if (!search.getText()
                    .isEmpty()) {
                    if (!search.getVisible()) throw new AssertionError("retained search could not be cleared");
                    click.invoke(terminal, search.xPosition + 3, search.yPosition + 3, 0);
                    search.setCursorPositionEnd();
                    for (int size = search.getText()
                        .length(); size > 0; size--) {
                        key.invoke(terminal, '\b', Keyboard.KEY_BACK);
                    }
                    if (!search.getText()
                        .isEmpty()) throw new AssertionError("retained search did not clear");
                    key.invoke(terminal, '\0', Keyboard.KEY_RETURN);
                }
                exactChamberName = I18n.format(RecipeMaps.maceratorRecipes.getDefaultRecipeCategory().unlocalizedName);
                recipePoolFixtureStep = 15;
            }
            case 17 -> {
                if (recipePoolFixtureStep != 17 || !sidebarCurrent || !maceratorPool.equals(results.poolId())) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                assertNamedRouting(panel, results, true);
            }
            case 18 -> {
                screenshot("recipe-pool-named-chambers");
                recipePoolFixtureStep = 18;
            }
            case 19 -> {
                ItemStack output = patterns.getStackInSlot(1);
                if (recipePoolFixtureStep != 19 || !sidebarCurrent
                    || output == null
                    || PatternRecipeMap.name(output) != null
                    || !results.poolId()
                        .isEmpty())
                    return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                assertNamedRouting(panel, results, false);
            }
            case 20 -> {
                screenshot("recipe-pool-inferred-chambers");
                assertLegacyShortcutGate(terminal, click);
                recipePoolFixtureStep = 20;
            }
            case 21 -> {
                if (recipePoolFixtureStep != 21 || patterns.getStackInSlot(1) != null
                    || patterns.getStackInSlot(0) == null) return;
                container.requestKeepNonConsumables(true);
                transferAdvancedHeatExchanger(terminal);
            }
            case 22 -> {
                if (recipePoolFixtureStep != 22) return;
                clickEncode(terminal, click);
            }
            case 23 -> {
                if (!sidebarCurrent || !assemblerPool.equals(results.poolId()) || patterns.getStackInSlot(1) == null)
                    return;
                expectedUploadedPattern = assertEncodedRecipe(patterns, minecraft.theWorld, assemblerPool, 0);
                if (CircuitPatternCodec.storedCircuit(expectedUploadedPattern) != 21) {
                    throw new AssertionError("the Advanced Heat Exchanger pattern did not store circuit 21");
                }
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                var target = namedChambers.get(2)
                    .getLocation();
                int index = machineIndexAt(results, target.x, target.y, target.z);
                var row = results.machines()
                    .get(index);
                if (!row.available() || (row.flags() & ProviderScore.SETUP_FITS) == 0) {
                    throw new AssertionError(
                        "the Joint Factory rejected the Advanced Heat Exchanger assembler pattern");
                }
                screenshot("recipe-pool-advanced-heat-exchanger");
                interfaceListBeforeRouting = embeddedInterfaceList(terminal);
                recipePoolFixtureStep = 23;
                clickPanelRow(terminal, panel, click, index);
            }
            case 24 -> {
                if (recipePoolFixtureStep != 24 || patterns.getStackInSlot(1) != null || results == null) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
                assertEmbeddedPattern(terminal, namedChambers.get(2), expectedUploadedPattern);
                recipePoolFixtureStep = 25;
            }
            case 25 -> {
                if (recipePoolFixtureStep != 27 || !sidebarCurrent
                    || !RecipeMaps.fluidExtractionRecipes.unlocalizedName.equals(results.poolId())) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.READY);
                assertHadronRouting(results);
            }
            case 26 -> {
                screenshot("recipe-pool-hadron-fluid-extraction");
                interfaceListBeforeRouting = embeddedInterfaceList(terminal);
                var target = hadronChambers.get(0)
                    .getLocation();
                int index = machineIndexAt(results, target.x, target.y, target.z);
                recipePoolFixtureStep = 28;
                clickPanelRow(terminal, panel, click, index);
            }
            case 27 -> {
                if (recipePoolFixtureStep != 29 || patterns.getStackInSlot(1) != null || results == null) return;
                assertRecipePoolStatus(results, RecipePoolMatches.Status.UPLOADED);
                assertEmbeddedPattern(terminal, hadronChambers.get(0), expectedUploadedPattern);
                System.out.println(
                    "[quick-terminal-render-qa] PASS Joint Factory and Hadron cross-recipe chamber filtering and uploads");
                finish(null);
            }
        }
        step++;
    }

    private static void useStaleRoutingSnapshot(QuickEncodingTerminalContainer client) throws Exception {
        var snapshot = field(QuickEncodingTerminalContainer.class, "recipePoolSnapshotId");
        snapshot.setInt(client, snapshot.getInt(client) - 1);
    }

    private void assertRejectedRoutingAction(PatternRoutingPanel panel, RecipePoolMatches results, IInventory patterns)
        throws Exception {
        assertRecipePoolStatus(results, RecipePoolMatches.Status.TARGET_UNAVAILABLE);
        assertRoutingActionCleared(panel, patterns);
        System.out.println("[quick-terminal-render-qa] PASS stale routing snapshot rejected and refreshed");
    }

    private void assertRoutingActionCleared(PatternRoutingPanel panel, IInventory patterns) throws Exception {
        if (field(PatternRoutingPanel.class, "actionSentAt").getLong(panel) != 0
            || !ItemStack.areItemStacksEqual(expectedUploadedPattern, patterns.getStackInSlot(1))) {
            throw new AssertionError("an interrupted routing action did not release the sidebar and retain the output");
        }
    }

    private void assertHadronRouting(RecipePoolMatches results) {
        var wrong = hadronChambers.get(1)
            .getLocation();
        if (results.machines()
            .stream()
            .anyMatch(row -> row.x() == wrong.x && row.y() == wrong.y && row.z() == wrong.z)) {
            throw new AssertionError("the Autoclave-assigned Hadron chamber appeared for Fluid Extraction");
        }
        for (int index : new int[] { 0, 2 }) {
            var location = hadronChambers.get(index)
                .getLocation();
            var row = results.machines()
                .get(machineIndexAt(results, location.x, location.y, location.z));
            if (!row.available() || (row.flags() & ProviderScore.SETUP_FITS) == 0) {
                throw new AssertionError("Hadron Fluid Extraction candidate was not usable: " + row);
            }
            assertIconAndVoltage(row, GTNRItemList.HadronCatalyticRefinery.get(1), VoltageIndex.HV);
        }
    }

    private static void checkUploadToolbarBeforeEncode(QuickEncodingTerminalGui terminal, Method click)
        throws Exception {
        GuiButton legacy = uploadToolbarButton(terminal, "legacyUploadButton");
        GuiButton router = uploadToolbarButton(terminal, "routingUploadButton");
        GuiButton switching = uploadToolbarButton(terminal, "switchToCraftingButton");
        if (!legacy.visible || !router.visible
            || !switching.visible
            || legacy.xPosition != switching.xPosition
            || router.xPosition != switching.xPosition
            || legacy.yPosition + 18 != router.yPosition
            || router.yPosition + 18 != switching.yPosition) {
            throw new AssertionError("upload toggles are not together immediately above the crafting switch");
        }

        assertUploadSettings(true, true);
        screenshot("recipe-pool-toolbar-defaults");
        clickButton(terminal, legacy, click);
        assertUploadSettings(false, true);
        clickButton(terminal, router, click);
        assertUploadSettings(false, false);
    }

    private boolean checkUploadToolbarAfterEncode(QuickEncodingTerminalGui terminal, Method click, IInventory patterns,
        RecipePoolMatches results, boolean visible) throws Exception {
        GuiButton router = uploadToolbarButton(terminal, "routingUploadButton");
        switch (uploadToolbarStep) {
            case 0 -> {
                assertUploadSettings(false, false);
                if (visible)
                    throw new AssertionError("encoding opened the routing sidebar while automatic display was off");
                assertBlankCount(patterns, 2);
                expectedUploadedPattern = patterns.getStackInSlot(1)
                    .copy();
                screenshot("recipe-pool-toolbar-off");
                clickButton(terminal, router, click);
                assertUploadSettings(false, true);
            }
            case 1 -> {
                if (!visible || results == null || results.status() != RecipePoolMatches.Status.READY) return false;
                assertUploadSettings(false, true);
                clickButton(terminal, router, click);
                assertUploadSettings(false, false);
            }
            case 2 -> {
                if (visible) throw new AssertionError("turning the routing toggle off did not close its open sidebar");
                clickButton(terminal, uploadToolbarButton(terminal, "legacyUploadButton"), click);
                assertUploadSettings(true, false);
                clickButton(terminal, router, click);
                assertUploadSettings(true, true);
            }
            case 3 -> {
                if (!visible || results == null || results.status() != RecipePoolMatches.Status.READY) return false;
                assertUploadSettings(true, true);
                assertUnchangedToolbarPattern(patterns);
                return true;
            }
        }
        assertUnchangedToolbarPattern(patterns);
        uploadToolbarStep++;
        return false;
    }

    private static void assertLegacyShortcutGate(QuickEncodingTerminalGui terminal, Method click) throws Exception {
        // Exercise the NEI shortcut's normal GUI entry with an empty draft that cannot encode or consume a pattern.
        var probe = new RecipeTransferPayload(false, true, 4, false, null, null);
        Field pending = field(QuickEncodingTerminalGui.class, "pendingAutoPlace");
        GuiButton legacy = uploadToolbarButton(terminal, "legacyUploadButton");
        terminal.transferRecipe(probe, "QA legacy shortcut probe");
        if (!pending.getBoolean(terminal)) throw new AssertionError("the enabled legacy NEI route was not scheduled");
        clickButton(terminal, legacy, click);
        assertUploadSettings(false, true);
        if (pending.getBoolean(terminal)) throw new AssertionError("disabling the legacy toggle left a route pending");
        terminal.transferRecipe(probe, "QA legacy shortcut probe");
        if (pending.getBoolean(terminal)) throw new AssertionError("the disabled legacy toggle scheduled a new upload");
        clickButton(terminal, legacy, click);
        assertUploadSettings(true, true);
    }

    private static GuiButton uploadToolbarButton(QuickEncodingTerminalGui terminal, String name) throws Exception {
        return (GuiButton) field(QuickEncodingTerminalGui.class, name).get(terminal);
    }

    private static void assertUploadSettings(boolean legacy, boolean router) {
        var settings = ClientConfig.wirelessTerminal;
        if (settings.legacyAutoUpload != legacy || settings.autoOpenPatternRouting != router) {
            throw new AssertionError(
                "unexpected upload toggles: legacy=" + settings.legacyAutoUpload
                    + ", routing="
                    + settings.autoOpenPatternRouting);
        }
    }

    private void assertUnchangedToolbarPattern(IInventory patterns) {
        if (!ItemStack.areItemStacksEqual(expectedUploadedPattern, patterns.getStackInSlot(1))) {
            throw new AssertionError("changing a toolbar setting modified the encoded pattern");
        }
        assertBlankCount(patterns, 2);
    }

    private void assertNamedRouting(PatternRoutingPanel panel, RecipePoolMatches results, boolean annotated)
        throws Exception {
        List<String> names = List
            .of(REMEMBERED_CHAMBER, exactChamberName + BACKUP_SUFFIX, exactChamberName, ALIASED_CHAMBER);
        var unrelated = matchingInterfaces.get(0);
        machineIndexAt(results, unrelated.xCoord, unrelated.yCoord, unrelated.zCoord);
        var visibleEntries = (List<?>) field(PatternRoutingPanel.class, "entries").get(panel);
        int rememberedIndex = -1;
        for (int index = 0; index < namedChambers.size(); index++) {
            var position = namedChambers.get(index)
                .getLocation();
            if (index == 1) {
                if (results.machines()
                    .stream()
                    .anyMatch(row -> row.x() == position.x && row.y() == position.y && row.z() == position.z)) {
                    throw new AssertionError("the Compressor-configured chamber appeared in Macerator routing");
                }
                if (results.conflicts()
                    .stream()
                    .noneMatch(
                        conflict -> names.get(1)
                            .equals(conflict.name()))) {
                    throw new AssertionError("filtering the chamber hid its existing same-output pattern");
                }
                continue;
            }
            int rowIndex = machineIndexAt(results, position.x, position.y, position.z);
            var row = results.machines()
                .get(rowIndex);
            String expected = names.get(index);
            if (!row.available() || !expected.equals(row.providerName())) {
                throw new AssertionError("named chamber lost its identity or eligibility: " + row);
            }
            assertIconAndVoltage(row, GTNRItemList.UniversalJointFactory.get(1), VoltageIndex.HV);
            int panelIndex = visibleRoutingEntries(panel).indexOf(rowIndex);
            if (panelIndex < 0) throw new AssertionError("sidebar omitted named chamber " + expected);
            Object entry = visibleEntries.get(panelIndex);
            Object providerName = field(entry.getClass(), "providerName").get(entry);
            if (!expected.equals(providerName)) {
                throw new AssertionError("sidebar did not render the chamber name separately: " + providerName);
            }
            if (index == 0) {
                rememberedIndex = rowIndex;
                if (annotated && (row.flags() & ProviderScore.REMEMBERED) == 0) {
                    throw new AssertionError("the competing named chamber was not remembered");
                }
            } else if (annotated && index == 2 && (rowIndex != 0 || rowIndex >= rememberedIndex || panelIndex != 0)) {
                throw new AssertionError("the exact recipe-pool name did not outrank the remembered chamber");
            }
        }
    }

    private static GuiInterfaceTerminal embeddedInterfaceList(QuickEncodingTerminalGui terminal) throws Exception {
        return (GuiInterfaceTerminal) field(QuickEncodingTerminalGui.class, "interfaceTerminal").get(terminal);
    }

    private void assertEmbeddedPattern(QuickEncodingTerminalGui terminal, IInterfaceViewable provider,
        ItemStack expected) throws Exception {
        GuiInterfaceTerminal embedded = embeddedInterfaceList(terminal);
        if (embedded != interfaceListBeforeRouting) {
            throw new AssertionError("the interface list was reopened to refresh routed patterns");
        }
        var location = provider.getLocation();
        Object master = field(GuiInterfaceTerminal.class, "masterList").get(embedded);
        var entries = (Map<?, ?>) field(master.getClass(), "list").get(master);
        String label = "client interface at " + location;
        for (Object entry : entries.values()) {
            Class<?> type = entry.getClass();
            if (field(type, "x").getInt(entry) != location.x || field(type, "y").getInt(entry) != location.y
                || field(type, "z").getInt(entry) != location.z
                || field(type, "dim").getInt(entry) != location.getDimension()) continue;
            var inventory = (IInventory) method(type, "getInventory").invoke(entry);
            assertPatternInventory(inventory, expected, label);
            if (field(type, "numItems").getInt(entry) != (expected == null ? 0 : 1)) {
                throw new AssertionError("wrong occupancy in the embedded " + label);
            }
            return;
        }
        throw new AssertionError("missing embedded " + label);
    }

    private static void openNeiRecipe(String pool) {
        if (!GuiCraftingRecipe.openRecipeGui(pool)) throw new AssertionError("NEI could not open " + pool);
    }

    private void transferAdvancedHeatExchanger(QuickEncodingTerminalGui terminal) {
        expectedRecipeOutput = GTModHandler.getModItem("IC2", "reactorHeatSwitchDiamond", 1, 1);
        ItemStack heatExchanger = GTModHandler.getModItem("IC2", "reactorHeatSwitch", 1, 1);
        if (expectedRecipeOutput == null || heatExchanger == null) {
            throw new AssertionError("IC2 heat exchangers are missing from the QA instance");
        }
        var recipe = RecipeMaps.assemblerRecipes.getAllRecipes()
            .stream()
            .filter(
                candidate -> Arrays.stream(candidate.mOutputs)
                    .anyMatch(expectedRecipeOutput::isItemEqual))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the Advanced Heat Exchanger is missing from the assembler pool"));
        if (Arrays.stream(recipe.mInputs)
            .filter(input -> input != null && input.stackSize == 1 && heatExchanger.isItemEqual(input))
            .count() != 2) {
            throw new AssertionError("the assembler recipe does not have two separate Heat Exchanger inputs");
        }
        IAEStack<?>[] inputs = new IAEStack<?>[recipe.mInputs.length];
        for (int index = 0; index < inputs.length; index++) {
            ItemStack input = recipe.mInputs[index];
            if (input == null) continue;
            ItemStack copy = input.copy();
            copy.stackSize = Math.max(1, copy.stackSize);
            inputs[index] = AEItemStack.create(copy);
        }
        var payload = new RecipeTransferPayload(
            false,
            false,
            4,
            false,
            inputs,
            new IAEStack<?>[] { AEItemStack.create(expectedRecipeOutput) },
            null,
            RecipeMaps.assemblerRecipes.unlocalizedName);
        terminal.transferRecipe(
            payload,
            I18n.format(RecipeMaps.assemblerRecipes.getDefaultRecipeCategory().unlocalizedName));
    }

    private static ItemStack transferNeiRecipe(GuiCraftingRecipe nei, String pool) throws Exception {
        var pages = (RecipePageManager) field(GuiRecipe.class, "handlerPages").get(nei);
        for (var widget : pages.getCurrentPageWidgets()) {
            if (!(widget instanceof RecipeWidget recipe)) continue;
            var ref = recipe.getRecipeHandlerRef();
            if (!(ref.handler instanceof GTNEIDefaultHandler gt) || !pool.equals(gt.getRecipeMap().unlocalizedName)) {
                continue;
            }
            List<PositionedStack> outputs = new ArrayList<>(ref.handler.getOtherStacks(ref.recipeIndex));
            PositionedStack primary = ref.handler.getResultStack(ref.recipeIndex);
            if (primary != null) outputs.add(0, primary);
            ItemStack sample = null;
            for (PositionedStack output : outputs) {
                if (output != null && output.item != null
                    && output.item.stackSize > 0
                    && !(output.item.getItem() instanceof ItemFluidDisplay)) {
                    sample = output.item.copy();
                    break;
                }
            }
            if (sample == null) continue;
            for (var button : recipe.getRecipeButtons()) {
                if (button instanceof GuiOverlayButton overlay && overlay.enabled) {
                    overlay.mouseReleased(overlay.xPosition + 1, overlay.yPosition + 1);
                    return sample;
                }
            }
            throw new AssertionError("NEI transfer button is unavailable for " + pool);
        }
        return null;
    }

    private static void clickEncode(QuickEncodingTerminalGui terminal, Method click) throws Exception {
        var button = (GuiButton) field(QuickEncodingTerminalGui.class, "encodeButton").get(terminal);
        if (!button.visible || !button.enabled) throw new AssertionError("normal Encode button is unavailable");
        click.invoke(terminal, button.xPosition + 3, button.yPosition + 3, 0);
    }

    private static void assertBlankCount(IInventory patterns, int expected) {
        ItemStack blank = patterns.getStackInSlot(0);
        int count = blank == null ? 0 : blank.stackSize;
        if (count != expected) throw new AssertionError("expected " + expected + " blank patterns, got " + count);
    }

    private ItemStack assertEncodedRecipe(IInventory patterns, World world, String pool, int blankCount) {
        assertBlankCount(patterns, blankCount);
        ItemStack stack = patterns.getStackInSlot(1);
        if (!pool.equals(PatternRecipeMap.name(stack)) || !(stack.getItem() instanceof ICraftingPatternItem encoded)) {
            throw new AssertionError("Encode did not create a fresh pattern for " + pool);
        }
        var details = encoded.getPatternForItem(stack, world);
        if (details != null) {
            for (var output : details.getAEOutputs()) {
                if (output instanceof IAEItemStack item && expectedRecipeOutput.isItemEqual(item.getItemStack())
                    && item.getStackSize() == expectedRecipeOutput.stackSize) return stack.copy();
            }
        }
        throw new AssertionError(
            "the new pattern does not produce the actual NEI recipe output " + expectedRecipeOutput);
    }

    private static int machineIndexAt(RecipePoolMatches results, int x, int y, int z) {
        for (int index = 0; index < results.machines()
            .size(); index++) {
            var machine = results.machines()
                .get(index);
            if (machine.x() == x && machine.y() == y && machine.z() == z) return index;
        }
        throw new AssertionError("missing routing row at " + x + ", " + y + ", " + z);
    }

    private static void clickPanelRow(QuickEncodingTerminalGui terminal, PatternRoutingPanel panel, Method click,
        int index) throws Exception {
        int wanted = visibleRoutingEntries(panel).indexOf(index);
        if (wanted < 0) throw new AssertionError("the selected routing row is filtered out");
        for (GuiButton button : panelButtons(panel, "rows")) {
            if (!button.visible) continue;
            int slot = field(button.getClass(), "slot").getInt(button);
            int at = (int) method(PatternRoutingPanel.class, "rowIndex", int.class).invoke(panel, slot);
            if (at == wanted) {
                clickButton(terminal, button, click);
                return;
            }
        }
        throw new AssertionError("the selected routing row is outside the viewport");
    }

    @SuppressWarnings("unchecked")
    private static List<GuiButton> panelButtons(PatternRoutingPanel panel, String name) throws Exception {
        return (List<GuiButton>) field(PatternRoutingPanel.class, name).get(panel);
    }

    private static List<Integer> visibleRoutingEntries(PatternRoutingPanel panel) throws Exception {
        var entries = (List<?>) field(PatternRoutingPanel.class, "entries").get(panel);
        var indexes = new ArrayList<Integer>();
        for (Object entry : entries) indexes.add(field(entry.getClass(), "index").getInt(entry));
        return indexes;
    }

    private static void clickButton(QuickEncodingTerminalGui terminal, GuiButton button, Method click)
        throws Exception {
        if (!button.visible || !button.enabled) throw new AssertionError("routing control is unavailable");
        click.invoke(terminal, button.xPosition + 8, button.yPosition + 3, 0);
    }

    private static void assertIconAndVoltage(RecipePoolMatches.Machine machine, ItemStack icon, int tier) {
        if (machine.icon() == null || !icon.isItemEqual(machine.icon())) {
            throw new AssertionError("incorrect machine icon for " + machine.name());
        }
        if (machine.voltage() != GTValues.V[tier]) {
            throw new AssertionError(
                "expected " + GTValues.V[tier] + " EU/t at " + machine.name() + ", got " + machine.voltage());
        }
    }

    private static void typeRecipePoolSearch(QuickEncodingTerminalGui terminal, Method key, String text)
        throws Exception {
        if (Loader.isModLoaded("lwjgl3ify")) {
            // LWJGL3ify routes text through a separate input event, then the Minecraft text field consumes it.
            Class<?> event = Class.forName("me.eigenraven.lwjgl3ify.api.InputEvents$TextEvent");
            Class<?> handler = Class.forName("me.eigenraven.lwjgl3ify.client.TextFieldHandler");
            handler.getMethod("onTextInput", event)
                .invoke(
                    null,
                    event.getConstructor(String.class)
                        .newInstance(text));
            key.invoke(terminal, text.charAt(0), Keyboard.KEY_NONE);
            return;
        }
        for (char character : text.toCharArray()) key.invoke(terminal, character, Keyboard.KEY_NONE);
    }

    private static void assertRecipePoolStatus(RecipePoolMatches results, RecipePoolMatches.Status expected) {
        if (results.status() != expected) {
            throw new AssertionError("expected recipe pool status " + expected + ", got " + results.status());
        }
    }

    private void checkNeoEcoServer(EntityPlayerMP player) throws Exception {
        if (recipePoolAccess == null) {
            int x = (int) Math.floor(player.posX) - 3;
            int y = 80;
            int z = (int) Math.floor(player.posZ) + 4;
            player.worldObj.setBlock(x + 3, y - 1, z - 4, Blocks.stone);
            player.setPositionAndUpdate(x + 3.5, y, z - 3.5);
            var controller = placeJointFactory(player, x, y, z);
            var factory = (UniversalJointFactory) controller.getMetaTileEntity();
            var tile = placeFactoryPart(player, x + 3, y, z, GTNRItemList.CircuitMEPatternBuffer.get(1));
            provider = (CircuitMEPatternBuffer) tile.getMetaTileEntity();
            if (!provider.shouldDisplay()) provider.toggleTerminalVisibility();
            var cross = (CrossRecipeMEPatternBuffer) placeFactoryPart(
                player,
                x + 4,
                y,
                z,
                GTNRItemList.CrossRecipeMEPatternBuffer.get(1)).getMetaTileEntity();
            namedChambers.add(cross);
            if (cross.shouldDisplay()) cross.toggleTerminalVisibility();
            factory.setMachineMode(
                factory.getAvailableRecipeMaps()
                    .indexOf(RecipeMaps.mixerNonCellRecipes));
            if (!factory.checkStructure(true, controller)) {
                var errors = new ArrayList<gregtech.api.structure.error.StructureError>();
                factory.checkMachine(controller, null, errors);
                throw new AssertionError("Joint Factory did not form: " + errors);
            }
            if (!factory.mDualInputHatches.containsAll(List.of(provider, cross))
                || factory.getRecipeMap() != RecipeMaps.mixerNonCellRecipes)
                throw new AssertionError("Joint Factory did not register the circuit hatch in mixer mode");
            cross.setTerminalRecipeMap(RecipeMaps.mixerNonCellRecipes.unlocalizedName);
            var blocks = AEApi.instance()
                .definitions()
                .blocks();
            placeFixtureBlock(
                player.worldObj,
                x + 3,
                y,
                z - 1,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                player.worldObj,
                x + 4,
                y,
                z - 1,
                blocks.energyCellCreative()
                    .maybeStack(1)
                    .get());
            placeFixtureBlock(
                player.worldObj,
                x + 3,
                y,
                z - 2,
                blocks.wireless()
                    .maybeStack(1)
                    .get());
            recipePoolAccess = (TileWireless) player.worldObj.getTileEntity(x + 3, y, z - 2);
            recipePoolAccess.setOrientation(ForgeDirection.NORTH, ForgeDirection.UP);
            return;
        }
        if (++networkTicks > 240) throw new AssertionError("Neo ECO circuit hatch network did not activate");
        var cross = namedChambers.get(0);
        if (!recipePoolAccess.isActive() || recipePoolAccess.getLocatableSerial() == 0
            || !provider.getProxy()
                .isActive()
            || !cross.getProxy()
                .isActive())
            return;
        NeoEcoPatternUploadChecks.verify(player, recipePoolAccess, (CircuitMEPatternBuffer) provider, cross);
        checked = true;
    }

    private void checkNeoEcoUploadButtons(Minecraft minecraft) throws Exception {
        EntityPlayer player = minecraft.thePlayer;
        neoEcoButtonsBeforeFiltering = null;
        boolean combined = step == 1 || step == 2;
        switch (step) {
            case 0, 3 -> {
                if (!Loader.isModLoaded("neoecoae")) throw new AssertionError("Neo ECO dev JAR did not load");
                if (step == 3) screenshot("neoeco-combined-wireless");
                var item = ItemAndBlockHolder.WIRELESS_PATTERN_TERM;
                var stack = new ItemStack(item);
                stack.setTagCompound(new NBTTagCompound());
                player.inventory.setInventorySlotContents(0, stack);
                var host = (ITerminalHost) item.getGuiObject(stack, player.worldObj, player, 0, 1, 0);
                gui = new GuiPatternTerm(player.inventory, host);
                minecraft.displayGuiScreen(gui);
            }
            case 1 -> {
                screenshot("neoeco-original-wireless");
                gui = new QuickEncodingTerminalGui(player.inventory, terminal(player));
                minecraft.displayGuiScreen(gui);
                field(QuickEncodingTerminalGui.class, "pendingPinRefresh").setBoolean(gui, false);
            }
            case 2 -> {
                gui.setWorldAndResolution(minecraft, gui.width, gui.height);
                field(QuickEncodingTerminalGui.class, "pendingPinRefresh").setBoolean(gui, false);
            }
            case 4 -> {
                finish(null);
                return;
            }
        }
        if (neoEcoButtonsBeforeFiltering == null || neoEcoButtonsBeforeFiltering.size() != 2) {
            throw new AssertionError("Neo ECO did not create both upload buttons at step " + step);
        }
        List<GuiButton> remaining = uploadButtons((List<?>) field(GuiScreen.class, "buttonList").get(gui));
        if (remaining.size() != (combined ? 0 : 2) || neoEcoButtonsBeforeFiltering.stream()
            .anyMatch(button -> button.visible == combined)) {
            throw new AssertionError("Unexpected upload button availability at step " + step);
        }
        System.out.println("[neoeco-terminal-buttons-qa] PASS step=" + step + " buttons=" + remaining.size());
        step++;
    }

    private static List<GuiButton> uploadButtons(List<?> buttons) {
        var upload = new ArrayList<GuiButton>();
        for (Object button : buttons) {
            if (button instanceof GuiButton guiButton && guiButton.getClass()
                .getName()
                .equals(NEO_ECO_UPLOAD_BUTTON)) {
                upload.add(guiButton);
            }
        }
        return upload;
    }

    private Object interfaceGui() throws Exception {
        return gui instanceof QuickEncodingTerminalGui
            ? field(QuickEncodingTerminalGui.class, "interfaceTerminal").get(gui)
            : gui;
    }

    private static void screenshot(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(
            new File("."),
            "quick-terminal-render-" + name + ".png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
    }

    private void finish(Throwable error) {
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("result.txt"), error == null ? "PASS" : "FAIL " + error);
        } catch (Exception io) {
            io.printStackTrace();
        }
        Thread exit = new Thread(() -> {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException ignored) {
                Thread.currentThread()
                    .interrupt();
            }
            FMLCommonHandler.instance()
                .exitJava(error == null ? 0 : 1, true);
        }, "quick-terminal-render-qa-exit");
        exit.setDaemon(true);
        exit.start();
        Minecraft.getMinecraft()
            .shutdown();
    }
}
