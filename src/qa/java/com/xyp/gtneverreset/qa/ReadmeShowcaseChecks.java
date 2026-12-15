package com.xyp.gtneverreset.qa;

import java.io.File;
import java.lang.reflect.Field;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.factory.GuiFactories;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiFactory;
import com.cleanroommc.modularui.factory.TileEntityGuiFactory;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.farming.SeedStats;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.gtnewhorizon.cropsnh.init.CropsNHBlocks;
import com.gtnewhorizon.cropsnh.tileentity.TileEntityCropSticks;
import com.gtnewhorizon.structurelib.alignment.constructable.IConstructable;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.client.gui.radialmenu.RadialMenuGui;
import com.xyp.gtneverreset.client.wireless.WirelessMonitorHud;
import com.xyp.gtneverreset.client.wireless.WirelessPowerCardPanel;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityFluxConnector;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityStockIOInterface;
import com.xyp.gtneverreset.common.gui.StockIOGui;
import com.xyp.gtneverreset.common.item.ToolBeltData;
import com.xyp.gtneverreset.common.machine.basicMachine.ModernFluidMachine;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputAssembly;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtneverreset.common.machine.multiblock.SunwellController;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;
import com.xyp.gtneverreset.common.wireless.WirelessEnergyHistory;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;
import com.xyp.gtneverreset.common.wireless.WirelessPowerTransfer;
import com.xyp.gtneverreset.compat.cropsnh.ExplosiveFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.NetherStarFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.SunnariumFlowerCrop;
import com.xyp.gtneverreset.config.CropsNHConfig;
import com.xyp.gtneverreset.config.WirelessMonitorConfig;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;

import appeng.api.AEApi;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import tectech.thing.CustomItemList;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.tiles.TileNode;

@Mod(
    modid = "gtnrreadmeshowcaseqa",
    name = "GTNR README Showcase QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class ReadmeShowcaseChecks {

    @FunctionalInterface
    private interface ServerAction {

        void run(EntityPlayerMP player, World world) throws Exception;
    }

    @FunctionalInterface
    private interface ClientAction {

        void run(Minecraft mc) throws Exception;
    }

    private enum ServerPhase {
        WARMUP,
        NEXT_SHOT,
        WAIT_SYNC,
        OPEN_AND_HANDOFF,
        WAIT_CLIENT
    }

    private static final class Shot {

        final String name;
        final boolean hideGui;
        final boolean isGui;
        final int syncTicks;
        final int waitFrames;
        final ServerAction placeWorld;
        ServerAction openGui;
        ClientAction beforeCapture;
        ClientAction midAction;
        int midActionFrame;
        double eyeX, eyeY, eyeZ;
        float yaw, pitch;
        float fov = 70.0f;
        boolean hasCamera;

        Shot(String name, boolean hideGui, boolean isGui, int syncTicks, int waitFrames, ServerAction placeWorld) {
            this.name = name;
            this.hideGui = hideGui;
            this.isGui = isGui;
            this.syncTicks = syncTicks;
            this.waitFrames = waitFrames;
            this.placeWorld = placeWorld;
        }
    }

    private static final class Bounds {

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        void include(int x, int y, int z) {
            if (x < minX) minX = x;
            if (y < minY) minY = y;
            if (z < minZ) minZ = z;
            if (x > maxX) maxX = x;
            if (y > maxY) maxY = y;
            if (z > maxZ) maxZ = z;
        }

        boolean empty() {
            return minX > maxX;
        }
    }

    private final List<Shot> shots = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();
    private final String mode = System.getProperty("gtnr.readme.mode", "world");
    private final Set<String> onlyFilter = parseOnly(System.getProperty("gtnr.readme.only", ""));

    private int stageX, stageZ;
    private Bounds lastStageBounds;
    private ServerPhase serverPhase = ServerPhase.WARMUP;
    private int serverTicks;
    private volatile int currentIndex = -1;
    private volatile boolean waitingForClient;
    private volatile boolean clientDone;
    private volatile boolean clientArmed;
    private volatile boolean clientMidRan;
    private volatile Throwable failure;
    private boolean launched;
    private boolean joinedOnce;
    private volatile boolean finished;
    private int clientFrames;
    private int launchTicks;
    private int failedShots;

    private int activeTileX, activeTileY, activeTileZ;
    private BaseMetaTileEntity powerEbfTile, powerChemTile, powerMixerTile, powerDisassemblerTile;
    private final List<BaseMetaTileEntity> powerEnergyHatches = new ArrayList<>();

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!Boolean.getBoolean("gtnr.readme.showcase.qa")) return;
        registerShots();
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    private static Set<String> parseOnly(String raw) {
        Set<String> set = new HashSet<>();
        if (raw == null || raw.isBlank()) return set;
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) set.add(trimmed);
        }
        return set;
    }

    private void addShot(Shot shot) {
        if (!onlyFilter.isEmpty() && !onlyFilter.contains(shot.name)) return;
        shots.add(shot);
    }

    private void registerShots() {
        if ("world".equalsIgnoreCase(mode)) {
            addMultiblockShot("quantum-computer", GTNRMachineID.QuantumComputer.id, 1);
            addMultiblockShot("assembler-matrix", GTNRMachineID.AssemblerMatrix.id, 1);
            addMultiblockShot("singularity-data-hub", GTNRMachineID.SingularityDataHub.id, 1);
            addMultiblockShot("platinum-gate", GTNRMachineID.PlatinumProcessingPlant.id, 5);
            addMultiblockShot("universal-joint-factory", GTNRMachineID.UniversalJointFactory.id, 1);
            addMultiblockShot("hadron-catalytic-refinery", GTNRMachineID.HadronCatalyticRefinery.id, 1);
            addMultiblockShot("petrochemical-plant", GTNRMachineID.PetrochemicalPlant.id, 1, 24.0, 20.0, 0.78);
            addMultiblockShot("wood-chemical-plant", GTNRMachineID.WoodChemicalPlant.id, 1, 32.0, 24.0, 0.78);
            addMultiblockShot("nexus-satellite", GTNRMachineID.MetalFormingSatelliteMkIV.id, 1, 34.0, 22.0, 0.72);
            addMultiblockShot("mega-electric-blast-furnace", GTNRMachineID.MegaElectricBlastFurnace.id, 1);
            addMultiblockShot("cross-recipe-element-replicator", GTNRMachineID.CrossRecipeElementReplicator.id, 1);
            addMultiblockShot("large-ore-processor", GTNRMachineID.LargeOreProcessor.id, 1);
            addMultiblockShot("large-furnace", GTNRMachineID.LargeFurnace.id, 1);
            addMultiblockShot("large-steel-kiln", GTNRMachineID.LargeSteelKiln.id, 3);
            addMultiblockShot("large-fragment-world-collector", GTNRMachineID.LargeFragmentWorldCollector.id, 1);
            addMultiblockShot("blood-meteor-harvester", GTNRMachineID.BloodMeteorHarvester.id, 1);
            addArcaneStarChartWorldShot();
            addSunwellWorldShot();
            addIndustrialNodeChargerShot();
            addDisassemblerWorldShot();
            addFluxConnectorsWorldShot();
            addParameterModuleHatchesShot();
            addCropsNhFlowersShot();
            addBrickedBlastFurnaceShot();
            addToolsAndRingsShot();
            addFirstPersonAnimationShot();
            addWirelessMonitorHudShot();
            addGtlQuantumComputerShot();
        } else {
            addGtmChemicalReactorGuiShot();
            addDisassemblerGuiShot();
            addRadialMenuGuiShot();
            addWirelessPowerCardGuiShot();
            addWirelessPowerCardHatchesGuiShot();
            addWirelessComputationCardGuiShot();
            addFluxConnectorGuiShot();
            addWildcardPatternGuiShot();
            addOverloadedProviderGuiShot();
            addStockIoGuiShot();
            addSuperRequestableAssemblyGuiShot();
            addCrossRecipeBufferGuiShot();
            addParameterModuleGuiShot();
            addArcaneStarChartUpgradesGuiShot();
        }
    }

    private void addMultiblockShot(String name, int machineId, int stackSize) {
        addMultiblockShot(name, machineId, stackSize, -1.0, 22.0, 0.68);
    }

    private void addMultiblockShot(String name, int machineId, int stackSize, double azimuthDeg, double elevationDeg,
        double fill) {
        addShot(new Shot(name, true, false, 24, 55, (player, world) -> {
            Bounds probe = buildAndMeasure(world, player, stageX, 78, stageZ, machineId, stackSize);
            if (probe.empty()) throw new IllegalStateException("Empty build for " + name);
            int below = 78 - probe.minY;
            clearBounds(world, probe);
            int groundControllerY = Math.max(4, 4 + below);
            Bounds actual = buildAndMeasure(world, player, stageX, groundControllerY, stageZ, machineId, stackSize);
            if (actual.empty()) throw new IllegalStateException("Empty grounded build for " + name);
            lastStageBounds = actual;
            if (azimuthDeg < 0.0) {
                frameBounds(currentShot(), actual);
            } else {
                frameBoundsCustom(currentShot(), actual, azimuthDeg, elevationDeg, fill);
            }
            teleportPlayer(player, currentShot());
        }));
    }

    private void addArcaneStarChartWorldShot() {
        Shot shot = new Shot("arcane-star-chart", true, false, 30, 65, (player, world) -> {
            int cy = 22;
            BaseMetaTileEntity tile = placeMachine(world, stageX, cy, stageZ, GTNRMachineID.ArcaneStarChart.id, player);
            ArcaneStarChartController chart = (ArcaneStarChartController) tile.getMetaTileEntity();
            chart.construct(new ItemStack(Items.stick), false);
            tile.setActive(true);
            tile.markDirty();
            world.markBlockForUpdate(stageX, cy, stageZ);
            activeTileX = stageX;
            activeTileY = cy;
            activeTileZ = stageZ;
            Bounds actual = scanBounds(world, stageX - 24, 4, stageZ - 4, stageX + 24, cy + 28, stageZ + 40);
            lastStageBounds = actual;
            frameBoundsCustom(currentShot(), actual, 28.0, 16.0, 0.70);
            teleportPlayer(player, currentShot());
        });
        shot.beforeCapture = mc -> {
            if (mc.theWorld.getTileEntity(activeTileX, activeTileY, activeTileZ) instanceof BaseMetaTileEntity tile
                && tile.getMetaTileEntity() instanceof ArcaneStarChartController chart) {
                tile.setActive(true);
                chart.onValueUpdate((byte) 10);
            }
        };
        addShot(shot);
    }

    private void addGtlQuantumComputerShot() {
        addShot(new Shot("gtl-quantum-computer", true, false, 35, 70, (player, world) -> {
            int cy = 82;
            BaseMetaTileEntity tile = placeMachine(
                world,
                stageX,
                cy,
                stageZ,
                GTNRMachineID.GtlQuantumComputer.id,
                player);
            if (tile.getMetaTileEntity() instanceof IConstructable constructable) {
                constructable.construct(new ItemStack(Items.stick), false);
            }
            tile.setActive(true);
            world.markBlockForUpdate(stageX, cy, stageZ);
            lastStageBounds = null;
            Shot cur = currentShot();
            cur.eyeX = stageX + 86.0;
            cur.eyeY = 178.0;
            cur.eyeZ = stageZ - 86.0;
            double dx = stageX - cur.eyeX;
            double dy = 128.0 - cur.eyeY;
            double dz = stageZ - cur.eyeZ;
            cur.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            cur.pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
            cur.fov = 64.0f;
            cur.hasCamera = true;
            teleportPlayer(player, cur);
        }));
    }

    private void addSunwellWorldShot() {
        addShot(new Shot("sunwell", true, false, 24, 55, (player, world) -> {
            int cy = 7;
            BaseMetaTileEntity tile = placeMachine(world, stageX, cy, stageZ, GTNRMachineID.Sunwell.id, player);
            SunwellController well = (SunwellController) tile.getMetaTileEntity();
            well.construct(new ItemStack(Items.stick), false);
            tile.setActive(true);
            tile.markDirty();
            world.markBlockForUpdate(stageX, cy, stageZ);
            Bounds actual = scanBounds(world, stageX - 10, 4, stageZ - 2, stageX + 10, 22, stageZ + 16);
            lastStageBounds = actual;
            frameBoundsCustom(currentShot(), actual, 34.0, 26.0, 0.68);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addIndustrialNodeChargerShot() {
        addShot(new Shot("industrial-node-charger", true, false, 20, 45, (player, world) -> {
            int[] ids = { GTNRMachineID.IndustrialNodeChargerHV.id, GTNRMachineID.IndustrialNodeChargerIV.id,
                GTNRMachineID.IndustrialNodeChargerZPM.id, GTNRMachineID.IndustrialNodeChargerUV.id };
            Bounds b = new Bounds();
            for (int i = 0; i < ids.length; i++) {
                int x = stageX + i * 2 - 3;
                BaseMetaTileEntity tile = placeMachine(world, x, 4, stageZ, ids[i], player);
                tile.setActive(true);
                world.markBlockForUpdate(x, 4, stageZ);
                b.include(x, 4, stageZ);
            }
            for (int i = 0; i < 2; i++) {
                int nx = stageX - 2 + i * 4;
                world.setBlock(nx, 6, stageZ, ConfigBlocks.blockAiry, 0, 3);
                TileEntity te = world.getTileEntity(nx, 6, stageZ);
                if (te instanceof TileNode node) {
                    AspectList aspects = new AspectList().add(Aspect.AIR, 1200)
                        .add(Aspect.FIRE, 1200)
                        .add(Aspect.ORDER, 1200)
                        .add(Aspect.WATER, 1200);
                    node.setAspects(aspects);
                    node.setNodeVisBase(Aspect.AIR, (short) 1200);
                    te.markDirty();
                    world.markBlockForUpdate(nx, 6, stageZ);
                }
                b.include(nx, 6, stageZ);
            }
            lastStageBounds = b;
            frameBoundsCustom(currentShot(), b, 20.0, 16.0, 0.65);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addDisassemblerWorldShot() {
        addShot(new Shot("disassembler-world", true, false, 18, 40, (player, world) -> {
            int[] ids = { GTNRMachineID.DisassemblerLV.id, GTNRMachineID.DisassemblerHV.id,
                GTNRMachineID.DisassemblerLuV.id, GTNRMachineID.DisassemblerUMV.id };
            Bounds b = new Bounds();
            for (int i = 0; i < ids.length; i++) {
                int x = stageX + i * 2 - 3;
                BaseMetaTileEntity tile = placeMachine(world, x, 4, stageZ, ids[i], player);
                tile.setActive(true);
                world.markBlockForUpdate(x, 4, stageZ);
                b.include(x, 4, stageZ);
            }
            lastStageBounds = b;
            frameBoundsCustom(currentShot(), b, 20.0, 16.0, 0.65);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addFluxConnectorsWorldShot() {
        addShot(new Shot("flux-connectors-world", true, false, 18, 40, (player, world) -> {
            Block plug = Block.getBlockFromItem(GTNRItemList.FluxPlug.getItem());
            Block point = Block.getBlockFromItem(GTNRItemList.FluxPoint.getItem());
            placeMachine(world, stageX - 2, 4, stageZ, GTNRMachineID.EndCrystalResonatorIV.id, player);
            world.setBlock(stageX - 1, 4, stageZ, plug, 0, 3);
            if (world.getTileEntity(stageX - 1, 4, stageZ) instanceof TileEntityFluxConnector connector) {
                connector.placedBy(player);
                connector.configure(8192, 4);
                connector.markDirty();
                world.markBlockForUpdate(stageX - 1, 4, stageZ);
            }
            world.setBlock(stageX + 1, 4, stageZ, point, 0, 3);
            if (world.getTileEntity(stageX + 1, 4, stageZ) instanceof TileEntityFluxConnector connector) {
                connector.placedBy(player);
                connector.configure(8192, 4);
                connector.markDirty();
                world.markBlockForUpdate(stageX + 1, 4, stageZ);
            }
            placeMachine(world, stageX + 2, 4, stageZ, GTNRMachineID.ModernChemicalReactorIV.id, player);
            Bounds b = new Bounds();
            b.include(stageX - 2, 4, stageZ);
            b.include(stageX + 2, 5, stageZ);
            lastStageBounds = b;
            frameBoundsCustom(currentShot(), b, 18.0, 16.0, 0.66);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addParameterModuleHatchesShot() {
        addShot(new Shot("parameter-module-hatches", true, false, 18, 40, (player, world) -> {
            int[] ids = { GTNRMachineID.DynamicParallelControllerT8.id, GTNRMachineID.DynamicSpeedControllerT8.id,
                GTNRMachineID.PowerConsumptionControllerT8.id, GTNRMachineID.ThreadControllerT8.id,
                GTNRMachineID.SingularityPerfectOverclockController.id };
            Bounds b = new Bounds();
            for (int i = 0; i < ids.length; i++) {
                int x = stageX + i * 2 - 4;
                placeMachine(world, x, 4, stageZ, ids[i], player);
                b.include(x, 4, stageZ);
            }
            lastStageBounds = b;
            frameBoundsCustom(currentShot(), b, 18.0, 16.0, 0.66);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addCropsNhFlowersShot() {
        addShot(new Shot("cropsnh-flowers", true, false, 20, 45, (player, world) -> {
            CropsNHConfig.enableInstantGrowth = false;
            CropsNHConfig.enableFastGrowthTickRate = false;
            String[] ids = { ExplosiveFlowerCrop.ID, NetherStarFlowerCrop.ID, SunnariumFlowerCrop.ID };
            Block[] substrates = { ModsItemlist.IndustrialTnt.getBlock(), Blocks.beacon,
                Block.getBlockFromItem(
                    Materials.Sunnarium.getBlocks(1)
                        .getItem()) };
            int[] subMeta = { 0, 0, Materials.Sunnarium.getBlocks(1)
                .getItemDamage() };
            Bounds b = new Bounds();
            for (int x = stageX - 5; x <= stageX + 5; x++) {
                for (int z = stageZ - 2; z <= stageZ + 3; z++) {
                    world.setBlock(x, 3, z, Blocks.stonebrick, 0, 3);
                }
            }
            world.setBlock(stageX, 4, stageZ + 2, Blocks.water, 0, 3);
            b.include(stageX - 5, 4, stageZ - 2);
            b.include(stageX + 5, 6, stageZ + 3);
            for (int i = 0; i < ids.length; i++) {
                ICropCard card = CropRegistry.instance.get(ids[i]);
                if (card == null) continue;
                ItemStack seed = card.getSeedItem(new SeedStats((byte) 31, (byte) 31, (byte) 31, true));
                for (int copy = 0; copy < 2; copy++) {
                    int x = stageX - 4 + i * 3 + copy;
                    int z = stageZ;
                    world.setBlock(x, 4, z, substrates[i], subMeta[i], 3);
                    world.setBlock(x, 5, z, Blocks.farmland, 7, 3);
                    world.setBlock(x, 6, z, CropsNHBlocks.blockCropSticks, 0, 3);
                    TileEntity te = world.getTileEntity(x, 6, z);
                    if (te instanceof TileEntityCropSticks sticks) {
                        sticks.tryPlantSeed(seed.copy());
                        sticks.setGrowthProgress(card.getGrowthDuration());
                        world.markBlockForUpdate(x, 6, z);
                    }
                }
            }
            lastStageBounds = b;
            Bounds frameBox = new Bounds();
            frameBox.include(stageX - 4, 4, stageZ);
            frameBox.include(stageX + 3, 6, stageZ);
            frameBoundsCustom(currentShot(), frameBox, 20.0, 20.0, 0.65);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addBrickedBlastFurnaceShot() {
        addShot(new Shot("bricked-blast-furnace-auto", true, false, 20, 45, (player, world) -> {
            int bbfId = ItemList.Machine_Bricked_BlastFurnace.get(1)
                .getItemDamage();
            BaseMetaTileEntity tile = placeMachine(world, stageX, 5, stageZ, bbfId, player);
            if (tile.getMetaTileEntity() instanceof IConstructable constructable) {
                constructable.construct(new ItemStack(Items.stick), false);
            }
            world.setBlock(stageX, 6, stageZ - 1, Blocks.hopper, 3, 3);
            world.setBlock(stageX, 7, stageZ - 1, Blocks.chest, 0, 3);
            world.setBlock(stageX, 4, stageZ - 1, Blocks.chest, 0, 3);
            Bounds b = scanBounds(world, stageX - 4, 4, stageZ - 2, stageX + 4, 12, stageZ + 6);
            lastStageBounds = b;
            frameBoundsCustom(currentShot(), b, 32.0, 20.0, 0.68);
            teleportPlayer(player, currentShot());
        }));
    }

    private void addToolsAndRingsShot() {
        addShot(new Shot("tools-and-rings", false, false, 20, 45, (player, world) -> {
            Bounds b = new Bounds();
            for (int x = stageX - 3; x <= stageX + 3; x++) {
                for (int y = 4; y <= 6; y++) {
                    world.setBlock(x, y, stageZ, Blocks.quartz_block, 0, 3);
                }
            }
            ItemStack pick = GTNRItemList.VeinMiningPickaxe.get(1);
            ItemStack magnet = new ItemStack(ItemLoader.permanentMagnetRing);
            ItemStack harvest = new ItemStack(ItemLoader.harvestRing);
            spawnFrame(world, stageX - 2, 5, stageZ - 1, pick);
            spawnFrame(world, stageX, 5, stageZ - 1, magnet);
            spawnFrame(world, stageX + 2, 5, stageZ - 1, harvest);
            for (int x = stageX - 3; x <= stageX + 3; x++) {
                world.setBlock(x, 3, stageZ - 2, Blocks.farmland, 7, 3);
                world.setBlock(x, 4, stageZ - 2, Blocks.wheat, 7, 3);
            }
            b.include(stageX - 3, 4, stageZ - 2);
            b.include(stageX + 3, 6, stageZ);
            lastStageBounds = b;
            player.inventory.setInventorySlotContents(0, pick.copy());
            player.inventory.setInventorySlotContents(1, magnet.copy());
            player.inventory.setInventorySlotContents(2, harvest.copy());
            player.inventory.currentItem = 0;
            player.inventoryContainer.detectAndSendChanges();
            Shot shot = currentShot();
            shot.eyeX = stageX + 0.5;
            shot.eyeY = 5.45;
            shot.eyeZ = stageZ - 6.6;
            shot.yaw = 0.0f;
            shot.pitch = 4.0f;
            shot.fov = 56.0f;
            shot.hasCamera = true;
            teleportPlayer(player, shot);
        }));
    }

    private static void spawnFrame(World world, int x, int y, int z, ItemStack stack) {
        EntityItemFrame frame = new EntityItemFrame(world, x, y, z, 2);
        frame.setDisplayedItem(stack.copy());
        world.spawnEntityInWorld(frame);
    }

    private void addFirstPersonAnimationShot() {
        Shot shot = new Shot("first-person-animation", false, false, 20, 65, (player, world) -> {
            Bounds b = new Bounds();
            placeMachine(world, stageX - 1, 4, stageZ + 3, GTNRMachineID.ModernElectrolyzerHV.id, player);
            placeMachine(world, stageX, 4, stageZ + 3, GTNRMachineID.ModernChemicalReactorHV.id, player);
            placeMachine(world, stageX + 1, 4, stageZ + 3, GTNRMachineID.ModernMixerHV.id, player);
            b.include(stageX - 1, 4, stageZ + 3);
            b.include(stageX + 1, 4, stageZ + 3);
            lastStageBounds = b;
            ItemStack wrench = MetaGeneratedTool01.INSTANCE
                .getToolWithStats(IDMetaTool01.WRENCH.ID, 1, Materials.Steel, Materials.Steel, null);
            player.inventory.setInventorySlotContents(0, wrench);
            player.inventory.currentItem = 0;
            player.inventoryContainer.detectAndSendChanges();
            Shot cur = currentShot();
            cur.eyeX = stageX + 0.5;
            cur.eyeY = 5.7;
            cur.eyeZ = stageZ - 0.5;
            cur.yaw = 0.0f;
            cur.pitch = 12.0f;
            cur.hasCamera = true;
            teleportPlayer(player, cur);
        });
        // Trigger inspection after hand finishes equipping (~30 frames), then capture mid-inspection (~35 frames
        // later).
        shot.midActionFrame = 30;
        shot.midAction = mc -> {
            mc.gameSettings.thirdPersonView = 0;
            if (!FirstPersonItemActions.INSTANCE.trigger("gtnrlib:wrench_inspect")) {
                FirstPersonItemActions.INSTANCE.trigger("gtnrlib:pickaxe_inspect");
            }
        };
        addShot(shot);
    }

    private void addWirelessMonitorHudShot() {
        Shot shot = new Shot("wireless-monitor-hud", false, false, 20, 45, (player, world) -> {
            Bounds b = new Bounds();
            for (int i = -1; i <= 1; i++) {
                placeMachine(world, stageX + i * 2, 4, stageZ + 4, GTNRMachineID.EndCrystalResonatorUV.id, player);
            }
            b.include(stageX - 2, 4, stageZ + 4);
            b.include(stageX + 2, 5, stageZ + 4);
            lastStageBounds = b;
            player.inventory.setInventorySlotContents(0, new ItemStack(ItemLoader.wirelessPowerCard));
            player.inventory.currentItem = 0;
            player.inventoryContainer.detectAndSendChanges();
            Shot cur = currentShot();
            cur.eyeX = stageX + 0.5;
            cur.eyeY = 5.9;
            cur.eyeZ = stageZ - 1.2;
            cur.yaw = 0.0f;
            cur.pitch = 10.0f;
            cur.hasCamera = true;
            teleportPlayer(player, cur);
        });
        shot.beforeCapture = mc -> {
            WirelessMonitorConfig.enabled = true;
            WirelessMonitorConfig.xOffset = 18;
            WirelessMonitorConfig.yOffset = 18;
            WirelessMonitorConfig.showEnergy = true;
            WirelessMonitorConfig.showRealtime = true;
            WirelessMonitorConfig.showAverage = true;
            WirelessMonitorConfig.showTier = true;
            setPrivate(WirelessMonitorHud.INSTANCE, "wasEnabled", true);
            setPrivate(WirelessMonitorHud.INSTANCE, "connection", mc.getNetHandler());
            setPrivate(WirelessMonitorHud.INSTANCE, "ticksUntilRequest", 9999);
            setPrivate(WirelessMonitorHud.INSTANCE, "ticksSinceSnapshot", 0);
            Field historyField = WirelessMonitorHud.class.getDeclaredField("history");
            historyField.setAccessible(true);
            WirelessEnergyHistory history = (WirelessEnergyHistory) historyField.get(WirelessMonitorHud.INSTANCE);
            history.clear();
            UUID owner = mc.thePlayer.getUniqueID();
            BigInteger base = new BigInteger("128450000000000");
            BigInteger step = BigInteger.valueOf(8_388_608L * 20L);
            for (int i = 0; i < 6; i++) {
                history.add(owner, 100L + i * 20L, base.add(step.multiply(BigInteger.valueOf(i))));
            }
        };
        addShot(shot);
    }

    private static void setPrivate(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass()
            .getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    // ==================== GUI SHOTS ====================

    private void addGtmChemicalReactorGuiShot() {
        Shot shot = new Shot("gtm-small-chemical-reactor", false, true, 16, 25, (player, world) -> {
            BaseMetaTileEntity tile = placeMachine(
                world,
                stageX,
                4,
                stageZ,
                GTNRMachineID.ModernChemicalReactorLV.id,
                player);
            ModernFluidMachine machine = (ModernFluidMachine) tile.getMetaTileEntity();
            tile.setInventorySlotContents(machine.getInputSlot(), new ItemStack(Items.iron_ingot, 16));
            tile.setInventorySlotContents(machine.getInputSlot() + 1, new ItemStack(Items.gold_ingot, 8));
            tile.setInventorySlotContents(machine.getOutputSlot(), Materials.Steel.getIngots(16));
            var inTanks = machine.getInputTanks();
            var outTanks = machine.getOutputTanks();
            if (inTanks.length >= 3) {
                inTanks[0].fill(new FluidStack(FluidRegistry.WATER, 4000), true);
                inTanks[1].fill(Materials.SulfuricAcid.getFluid(2000), true);
                inTanks[2].fill(Materials.Hydrogen.getGas(8000), true);
            }
            if (outTanks.length >= 2) {
                outTanks[0].fill(Materials.HydrochloricAcid.getFluid(3000), true);
                outTanks[1].fill(Materials.Oxygen.getGas(4000), true);
            }
            tile.markDirty();
            world.markBlockForUpdate(stageX, 4, stageZ);
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(stageX, 4, stageZ);
            tile.getMetaTileEntity()
                .onRightclick(tile, player, ForgeDirection.NORTH, 0.5f, 0.5f, 0.5f);
        };
        addShot(shot);
    }

    private void addDisassemblerGuiShot() {
        Shot shot = new Shot("disassembler-gui", false, true, 16, 25, (player, world) -> {
            BaseMetaTileEntity tile = placeMachine(world, stageX, 4, stageZ, GTNRMachineID.DisassemblerHV.id, player);
            tile.setStoredEU(tile.getEUCapacity());
            world.markBlockForUpdate(stageX, 4, stageZ);
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(stageX, 4, stageZ);
            tile.getMetaTileEntity()
                .onRightclick(tile, player, ForgeDirection.NORTH, 0.5f, 0.5f, 0.5f);
        };
        addShot(shot);
    }

    private void addRadialMenuGuiShot() {
        Shot shot = new Shot("radial-menu", false, true, 12, 30, (player, world) -> {
            ToolBeltData belt = ToolBeltData.get(player);
            if (belt != null) {
                belt.setStackInSlot(
                    0,
                    MetaGeneratedTool01.INSTANCE
                        .getToolWithStats(IDMetaTool01.WRENCH.ID, 1, Materials.Steel, Materials.Steel, null));
                belt.setStackInSlot(
                    1,
                    MetaGeneratedTool01.INSTANCE
                        .getToolWithStats(IDMetaTool01.SCREWDRIVER.ID, 1, Materials.Steel, Materials.Steel, null));
                belt.setStackInSlot(
                    2,
                    MetaGeneratedTool01.INSTANCE
                        .getToolWithStats(IDMetaTool01.WIRECUTTER.ID, 1, Materials.Steel, Materials.Steel, null));
                belt.setStackInSlot(
                    3,
                    MetaGeneratedTool01.INSTANCE
                        .getToolWithStats(IDMetaTool01.CROWBAR.ID, 1, Materials.Steel, Materials.Steel, null));
                belt.setStackInSlot(4, new ItemStack(ItemLoader.wirelessPowerCard));
                belt.setStackInSlot(5, new ItemStack(ItemLoader.wirelessComputationCard));
                belt.syncToSelf();
            }
            positionNear(player, stageX, 4, stageZ);
        });
        shot.beforeCapture = mc -> mc.displayGuiScreen(new RadialMenuGui());
        addShot(shot);
    }

    private void setupWirelessPowerShowcase(EntityPlayerMP player, World world) {
        UUID owner = player.getUniqueID();
        WirelessNetworkManager.strongCheckOrAddUser(owner);
        WirelessNetworkManager.setUserEU(owner, new BigInteger("128450838860800"));
        WirelessPowerSavedData saved = WirelessPowerSavedData.get();
        if (saved != null) {
            for (var snap : new ArrayList<>(saved.connectionSnapshots(owner))) {
                saved.remove(snap.connection().id, owner);
            }
        }
        powerEnergyHatches.clear();

        // Build a formed Electric Blast Furnace with 2 HV energy hatches right beside the player.
        int ebfX = stageX + 2;
        int ebfY = 4;
        int ebfZ = stageZ + 1;
        int ebfId = ItemList.Machine_Multi_BlastFurnace.get(1)
            .getItemDamage();
        powerEbfTile = placeMachine(world, ebfX, ebfY, ebfZ, ebfId, player);
        if (powerEbfTile.getMetaTileEntity() instanceof IConstructable constructable) {
            constructable.construct(new ItemStack(Items.stick), false);
        }
        int hvEnergyId = ItemList.Hatch_Energy_HV.get(1)
            .getItemDamage();
        for (int x = ebfX - 2; x <= ebfX + 2; x++) {
            for (int z = ebfZ - 1; z <= ebfZ + 3; z++) {
                TileEntity te = world.getTileEntity(x, ebfY, z);
                if (te instanceof BaseMetaTileEntity bte && bte.getMetaTileEntity() instanceof MTEHatchEnergy) {
                    powerEnergyHatches.add(bte);
                }
            }
        }
        for (int x = ebfX - 1; x <= ebfX + 1 && powerEnergyHatches.size() < 2; x++) {
            for (int z = ebfZ; z <= ebfZ + 2 && powerEnergyHatches.size() < 2; z++) {
                if (x == ebfX && z == ebfZ) continue;
                if (world.getBlock(x, ebfY, z) == GregTechAPI.sBlockCasings1
                    && world.getBlockMetadata(x, ebfY, z) == 11) {
                    BaseMetaTileEntity hatch = placeMachine(world, x, ebfY, z, hvEnergyId, player);
                    powerEnergyHatches.add(hatch);
                }
            }
        }

        powerChemTile = placeMachine(
            world,
            stageX - 1,
            4,
            stageZ + 1,
            GTNRMachineID.ModernChemicalReactorIV.id,
            player);
        powerMixerTile = placeMachine(world, stageX - 2, 4, stageZ + 1, GTNRMachineID.ModernMixerIV.id, player);
        powerDisassemblerTile = placeMachine(world, stageX - 3, 4, stageZ + 1, GTNRMachineID.DisassemblerHV.id, player);

        ItemStack card = new ItemStack(ItemLoader.wirelessPowerCard);
        player.inventory.setInventorySlotContents(0, card);
        player.inventory.currentItem = 0;
        player.inventoryContainer.detectAndSendChanges();
        positionNear(player, stageX, 4, stageZ);

        Bounds b = scanBounds(world, stageX - 5, 4, stageZ - 1, stageX + 6, 10, stageZ + 6);
        lastStageBounds = b;
    }

    private void connectAndOpenWirelessPowerGui(EntityPlayerMP player, World world) {
        UUID owner = player.getUniqueID();
        UUID source = WirelessPowerSavedData.teamSource(owner);
        if (powerEbfTile != null && powerEbfTile.getMetaTileEntity() instanceof MTEMultiBlockBase multi) {
            multi.checkStructure(true, powerEbfTile);
        }
        WirelessPowerSavedData saved = WirelessPowerSavedData.get();
        if (saved != null) {
            saved.remember(owner, player.getCommandSenderName());
        }
        boolean c1 = WirelessPowerTransfer.connect(powerChemTile, player, source);
        boolean c2 = WirelessPowerTransfer.connect(powerMixerTile, player, source);
        boolean c3 = WirelessPowerTransfer.connect(powerDisassemblerTile, player, source);
        if (saved != null) {
            var disConn = saved.connectionAt(powerDisassemblerTile);
            if (disConn != null) saved.toggle(disConn.id, owner);
        }
        int hatchCount = 0;
        for (BaseMetaTileEntity hatch : powerEnergyHatches) {
            if (WirelessPowerTransfer.connect(hatch, player, source)) hatchCount++;
        }
        if (!c1 || !c2 || !c3 || hatchCount < 2) {
            throw new IllegalStateException(
                "WirelessPowerTransfer connect failed: chem=" + c1
                    + " mixer="
                    + c2
                    + " dis="
                    + c3
                    + " hatches="
                    + hatchCount);
        }
        GuiFactories.playerInventory()
            .openFromMainHand(player);
    }

    private void addWirelessPowerCardGuiShot() {
        Shot shot = new Shot("wireless-power-card", false, true, 24, 35, this::setupWirelessPowerShowcase);
        shot.openGui = this::connectAndOpenWirelessPowerGui;
        addShot(shot);
    }

    private void addWirelessPowerCardHatchesGuiShot() {
        Shot shot = new Shot("wireless-power-card-hatches", false, true, 24, 60, this::setupWirelessPowerShowcase);
        shot.openGui = this::connectAndOpenWirelessPowerGui;
        shot.midActionFrame = 20;
        shot.midAction = mc -> {
            var screen = ModularScreen.getCurrent();
            if (screen == null || !(screen.getMainPanel() instanceof WirelessPowerCardPanel panel)) return;
            Field rowsField = WirelessPowerCardPanel.class.getDeclaredField("deviceRows");
            rowsField.setAccessible(true);
            ButtonWidget<?>[] deviceRows = (ButtonWidget<?>[]) rowsField.get(panel);
            Field sessionField = WirelessPowerCardPanel.class.getDeclaredField("session");
            sessionField.setAccessible(true);
            var session = (com.xyp.gtneverreset.common.gui.WirelessPowerCardGui.Session) sessionField.get(panel);
            int count = session.display()
                .getTagList("rows", 10)
                .tagCount();
            for (int i = 0; i < count && i < deviceRows.length; i++) {
                if (session.row(i)
                    .getBoolean("group")) {
                    deviceRows[i].onMousePressed(0);
                    break;
                }
            }
        };
        addShot(shot);
    }

    private void addWirelessComputationCardGuiShot() {
        Shot shot = new Shot("wireless-computation-card", false, true, 16, 30, (player, world) -> {
            BaseMetaTileEntity outHatch = placeMachine(
                world,
                stageX,
                4,
                stageZ,
                CustomItemList.dataOut_Hatch.get(1)
                    .getItemDamage(),
                player);
            BaseMetaTileEntity inHatch = placeMachine(
                world,
                stageX + 3,
                4,
                stageZ,
                CustomItemList.dataIn_Hatch.get(1)
                    .getItemDamage(),
                player);
            var network = WirelessComputationNetwork.get();
            if (network != null) {
                network.toggle(outHatch, player.getUniqueID(), null);
                network.toggle(inHatch, player.getUniqueID(), null);
            }
            Bounds b = new Bounds();
            b.include(stageX, 4, stageZ);
            b.include(stageX + 3, 4, stageZ);
            lastStageBounds = b;
            positionNear(player, stageX + 1, 4, stageZ);
            ItemStack card = new ItemStack(ItemLoader.wirelessComputationCard);
            player.inventory.setInventorySlotContents(0, card);
            player.inventory.currentItem = 0;
            player.inventoryContainer.detectAndSendChanges();
        });
        shot.openGui = (player, world) -> GuiFactories.playerInventory()
            .openFromMainHand(player);
        addShot(shot);
    }

    private void addFluxConnectorGuiShot() {
        Shot shot = new Shot("flux-connector-gui", false, true, 16, 25, (player, world) -> {
            Block point = Block.getBlockFromItem(GTNRItemList.FluxPoint.getItem());
            world.setBlock(stageX, 4, stageZ, point, 0, 3);
            if (world.getTileEntity(stageX, 4, stageZ) instanceof TileEntityFluxConnector connector) {
                SpaceProjectManager.checkOrCreateTeam(player.getUniqueID());
                WirelessNetworkManager.setUserEU(player.getUniqueID(), new BigInteger("987654321000"));
                connector.placedBy(player);
                connector.setCustomName("ZPM 主供电口");
                connector.configure(131072, 16);
                connector.markDirty();
                world.markBlockForUpdate(stageX, 4, stageZ);
            }
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> TileEntityGuiFactory.INSTANCE.open(player, stageX, 4, stageZ);
        addShot(shot);
    }

    private void addWildcardPatternGuiShot() {
        Shot shot = new Shot("wildcard-pattern", false, true, 10, 30, (player, world) -> {
            ItemStack pattern = new ItemStack(ItemLoader.wildcardPattern);
            WildcardPatternGenerator.markAsWildcard(pattern);
            WildcardModelState.ensureInitialized(pattern);
            WildcardModelState.setInputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.ingot, 1)));
            WildcardModelState.setOutputs(pattern, List.of(new PrefixIOComponent(OrePrefixes.plate, 1)));
            PatternRecipeMap.write(pattern, PatternRecipeMap.nameForImport(RecipeMaps.benderRecipes));
            player.inventory.setInventorySlotContents(0, pattern);
            player.inventory.currentItem = 0;
            player.inventoryContainer.detectAndSendChanges();
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> PlayerInventoryGuiFactory.INSTANCE.openFromMainHand(player);
        addShot(shot);
    }

    private void addOverloadedProviderGuiShot() {
        Shot shot = new Shot("overloaded-provider", false, true, 16, 25, (player, world) -> {
            Block providerBlock = Block.getBlockFromItem(GTNRItemList.OverloadedWirelessPatternProvider.getItem());
            world.setBlock(stageX, 4, stageZ, providerBlock, 0, 3);
            placeMachine(world, stageX + 2, 4, stageZ, GTNRMachineID.ModernMixerIV.id, player);
            placeMachine(world, stageX + 4, 4, stageZ, GTNRMachineID.ModernChemicalReactorIV.id, player);
            if (world.getTileEntity(stageX, 4, stageZ) instanceof TileEntityOverloadedProvider tile) {
                tile.setOwnerName(player.getCommandSenderName());
                tile.setCustomName("单方块集群无线供应");
                tile.bind(new PackagedTarget(world.provider.dimensionId, stageX + 2, 4, stageZ, 1));
                tile.bind(new PackagedTarget(world.provider.dimensionId, stageX + 4, 4, stageZ, 1));
                ItemStack pattern = makeSamplePattern(new ItemStack(Items.iron_ingot, 2), Materials.Iron.getPlates(2));
                if (pattern != null) tile.setInventorySlotContents(0, pattern);
                tile.markDirty();
                world.markBlockForUpdate(stageX, 4, stageZ);
            }
            Bounds b = new Bounds();
            b.include(stageX, 4, stageZ);
            b.include(stageX + 4, 4, stageZ);
            lastStageBounds = b;
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> TileEntityGuiFactory.INSTANCE.open(player, stageX, 4, stageZ);
        addShot(shot);
    }

    private void addStockIoGuiShot() {
        Shot shot = new Shot("stock-io-interface", false, true, 16, 25, (player, world) -> {
            Block stockBlock = Block.getBlockFromItem(GTNRItemList.StockIOInterface.getItem());
            world.setBlock(stageX, 4, stageZ, stockBlock, 0, 3);
            placeMachine(world, stageX + 1, 4, stageZ, GTNRMachineID.ModernChemicalReactorIV.id, player);
            if (world.getTileEntity(stageX, 4, stageZ) instanceof TileEntityStockIOInterface tile) {
                tile.setOwnerName(player.getCommandSenderName());
                var logic = tile.getLogic();
                logic.setItemFilter(0, new ItemStack(Items.iron_ingot));
                logic.setItemFilter(1, Materials.Steel.getIngots(1));
                logic.setItemFilter(2, Materials.Copper.getDust(1));
                logic.setFluidFilter(0, new FluidStack(FluidRegistry.WATER, 1000));
                logic.setFluidFilter(1, Materials.SulfuricAcid.getFluid(1000));
                logic.setFluidFilter(2, Materials.Oxygen.getGas(1000));
                tile.markDirty();
                world.markBlockForUpdate(stageX, 4, stageZ);
            }
            Bounds b = new Bounds();
            b.include(stageX, 4, stageZ);
            b.include(stageX + 1, 4, stageZ);
            lastStageBounds = b;
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            if (world.getTileEntity(stageX, 4, stageZ) instanceof TileEntityStockIOInterface tile) {
                StockIOGui.FACTORY.open(player, tile);
            }
        };
        addShot(shot);
    }

    private void addSuperRequestableAssemblyGuiShot() {
        Shot shot = new Shot("super-requestable-me-assembly", false, true, 16, 25, (player, world) -> {
            BaseMetaTileEntity tile = placeMachine(
                world,
                stageX,
                4,
                stageZ,
                GTNRMachineID.SuperRequestableMEInputAssembly.id,
                player);
            SuperRequestableMEInputAssembly assembly = (SuperRequestableMEInputAssembly) tile.getMetaTileEntity();
            assembly.setSlotConfig(0, new ItemStack(Items.iron_ingot));
            assembly.setSlotConfig(1, Materials.Titanium.getIngots(1));
            assembly.setSlotConfig(2, Materials.TungstenSteel.getIngots(1));
            assembly.setSlotConfig(3, Materials.Polyethylene.getPlates(1));
            world.markBlockForUpdate(stageX, 4, stageZ);
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(stageX, 4, stageZ);
            tile.getMetaTileEntity()
                .onRightclick(tile, player, ForgeDirection.NORTH, 0.5f, 0.5f, 0.5f);
        };
        addShot(shot);
    }

    private void addCrossRecipeBufferGuiShot() {
        Shot shot = new Shot("cross-recipe-pattern-buffer", false, true, 16, 25, (player, world) -> {
            BaseMetaTileEntity tile = placeMachine(
                world,
                stageX,
                4,
                stageZ,
                GTNRMachineID.CrossRecipeMEPatternBuffer.id,
                player);
            ItemStack p1 = makeSamplePattern(new ItemStack(Items.iron_ingot, 1), Materials.Iron.getPlates(1));
            if (p1 != null) {
                PatternRecipeMap.write(p1, PatternRecipeMap.nameForImport(RecipeMaps.benderRecipes));
                tile.setInventorySlotContents(0, p1);
            }
            ItemStack p2 = makeSamplePattern(Materials.Copper.getIngots(1), Materials.Copper.getPlates(1));
            if (p2 != null) {
                PatternRecipeMap.write(p2, PatternRecipeMap.nameForImport(RecipeMaps.benderRecipes));
                tile.setInventorySlotContents(1, p2);
            }
            world.markBlockForUpdate(stageX, 4, stageZ);
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(stageX, 4, stageZ);
            tile.getMetaTileEntity()
                .onRightclick(tile, player, ForgeDirection.NORTH, 0.5f, 0.5f, 0.5f);
        };
        addShot(shot);
    }

    private void addParameterModuleGuiShot() {
        Shot shot = new Shot("parameter-module-gui", false, true, 16, 25, (player, world) -> {
            BaseMetaTileEntity tile = placeMachine(
                world,
                stageX,
                4,
                stageZ,
                GTNRMachineID.DynamicParallelControllerT6.id,
                player);
            ParameterModuleHatch hatch = (ParameterModuleHatch) tile.getMetaTileEntity();
            hatch.setParameter(1024);
            world.markBlockForUpdate(stageX, 4, stageZ);
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(stageX, 4, stageZ);
            tile.getMetaTileEntity()
                .onRightclick(tile, player, ForgeDirection.NORTH, 0.5f, 0.5f, 0.5f);
        };
        addShot(shot);
    }

    private void addArcaneStarChartUpgradesGuiShot() {
        Shot shot = new Shot("arcane-star-chart-upgrades", false, true, 16, 45, (player, world) -> {
            placeMachine(world, stageX, 4, stageZ, GTNRMachineID.ArcaneStarChart.id, player);
            world.markBlockForUpdate(stageX, 4, stageZ);
            lastStageBounds = singleBlock(stageX, 4, stageZ);
            positionNear(player, stageX, 4, stageZ);
        });
        shot.openGui = (player, world) -> {
            BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(stageX, 4, stageZ);
            ((ArcaneStarChartController) tile.getMetaTileEntity())
                .onRightclick(tile, player, ForgeDirection.NORTH, 0.5f, 0.5f, 0.5f);
        };
        shot.midActionFrame = 12;
        shot.midAction = mc -> {
            var screen = ModularScreen.getCurrent();
            if (screen != null) {
                var btn = WidgetTree
                    .findFirstWithName(screen.getMainPanel(), "arcaneUpgradesButton", ButtonWidget.class);
                if (btn != null) btn.onMousePressed(0);
            }
        };
        addShot(shot);
    }

    private Shot currentShot() {
        return shots.get(currentIndex);
    }

    private static Bounds singleBlock(int x, int y, int z) {
        Bounds b = new Bounds();
        b.include(x, y, z);
        return b;
    }

    private static ItemStack makeSamplePattern(ItemStack input, ItemStack output) {
        if (input == null || output == null) return null;
        ItemStack encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .orNull();
        if (encoded == null) return null;
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList inList = new NBTTagList();
        inList.appendTag(input.writeToNBT(new NBTTagCompound()));
        NBTTagList outList = new NBTTagList();
        outList.appendTag(output.writeToNBT(new NBTTagCompound()));
        tag.setTag("in", inList);
        tag.setTag("out", outList);
        tag.setBoolean("crafting", false);
        encoded.setTagCompound(tag);
        return encoded;
    }

    private static BaseMetaTileEntity placeMachine(World world, int x, int y, int z, int id, EntityPlayerMP player) {
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setOwnerUuid(player.getUniqueID());
        tile.setOwnerName(player.getCommandSenderName());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private static Bounds buildAndMeasure(World world, EntityPlayerMP player, int cx, int cy, int cz, int machineId,
        int stackSize) {
        BaseMetaTileEntity tile = placeMachine(world, cx, cy, cz, machineId, player);
        if (tile.getMetaTileEntity() instanceof IConstructable constructable) {
            constructable.construct(new ItemStack(Items.stick, Math.max(1, stackSize)), false);
        }
        return scanBounds(world, cx - 36, Math.max(4, cy - 36), cz - 36, cx + 36, Math.min(240, cy + 48), cz + 72);
    }

    private static Bounds scanBounds(World world, int x0, int y0, int z0, int x1, int y1, int z1) {
        Bounds b = new Bounds();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    if (!world.isAirBlock(x, y, z)) b.include(x, y, z);
                }
            }
        }
        return b;
    }

    private static void clearBounds(World world, Bounds b) {
        if (b == null || b.empty()) return;
        for (int x = b.minX - 2; x <= b.maxX + 2; x++) {
            for (int z = b.minZ - 2; z <= b.maxZ + 2; z++) {
                for (int y = Math.max(4, b.minY - 1); y <= b.maxY + 2; y++) {
                    if (!world.isAirBlock(x, y, z)) world.setBlock(x, y, z, Blocks.air, 0, 3);
                }
                if (world.getBlock(x, 3, z) != Blocks.grass) {
                    world.setBlock(x, 3, z, Blocks.grass, 0, 3);
                }
            }
        }
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(b.minX - 4, 0, b.minZ - 4, b.maxX + 4, b.maxY + 6, b.maxZ + 4);
        for (Object obj : world.getEntitiesWithinAABB(EntityItemFrame.class, box)) {
            ((Entity) obj).setDead();
        }
        for (Object obj : world.getEntitiesWithinAABB(EntityItem.class, box)) {
            ((Entity) obj).setDead();
        }
    }

    private static void clearPlayerState(EntityPlayerMP player) {
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            player.inventory.mainInventory[i] = null;
        }
        for (int i = 0; i < player.inventory.armorInventory.length; i++) {
            player.inventory.armorInventory[i] = null;
        }
        player.clearActivePotions();
        player.inventoryContainer.detectAndSendChanges();
    }

    private static void frameBounds(Shot shot, Bounds b) {
        double sizeX = b.maxX - b.minX + 1;
        double sizeZ = b.maxZ - b.minZ + 1;
        double azimuth = sizeZ > sizeX * 1.35 ? 48.0 : 34.0;
        frameBoundsCustom(shot, b, azimuth, 22.0, 0.68);
    }

    private static void frameBoundsCustom(Shot shot, Bounds b, double azimuthDeg, double elevationDeg, double fill) {
        double midX = (b.minX + b.maxX + 1) * 0.5;
        double midY = (b.minY + b.maxY + 1) * 0.5;
        double midZ = (b.minZ + b.maxZ + 1) * 0.5;
        double az = Math.toRadians(azimuthDeg);
        double el = Math.toRadians(elevationDeg);
        double vx = Math.sin(az) * Math.cos(el);
        double vy = Math.sin(el);
        double vz = -Math.cos(az) * Math.cos(el);
        double fx = -vx, fy = -vy, fz = -vz;
        double rx = -fz, ry = 0.0, rz = fx;
        double rLen = Math.hypot(rx, rz);
        rx /= rLen;
        rz /= rLen;
        double ux = ry * fz - rz * fy;
        double uy = rz * fx - rx * fz;
        double uz = rx * fy - ry * fx;

        double tanV = Math.tan(Math.toRadians(35.0));
        double tanH = tanV * (1280.0 / 800.0);
        double dist = 4.6;
        double[] xs = { b.minX - midX, b.maxX + 1 - midX };
        double[] ys = { b.minY - midY, b.maxY + 1 - midY };
        double[] zs = { b.minZ - midZ, b.maxZ + 1 - midZ };
        for (double cx : xs) {
            for (double cy : ys) {
                for (double cz : zs) {
                    double closer = cx * vx + cy * vy + cz * vz;
                    double projR = Math.abs(cx * rx + cy * ry + cz * rz);
                    double projU = Math.abs(cx * ux + cy * uy + cz * uz);
                    double reqV = closer + projU / (fill * tanV);
                    double reqH = closer + projR / (fill * tanH);
                    if (reqV > dist) dist = reqV;
                    if (reqH > dist) dist = reqH;
                }
            }
        }
        shot.eyeX = midX + vx * dist;
        shot.eyeY = Math.max(5.5, midY + vy * dist);
        shot.eyeZ = midZ + vz * dist;
        double dx = midX - shot.eyeX;
        double dy = midY - shot.eyeY;
        double dz = midZ - shot.eyeZ;
        shot.yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        shot.pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        shot.hasCamera = true;
    }

    private static void positionNear(EntityPlayerMP player, int x, int y, int z) {
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(x + 0.5, y + 1.0, z - 2.5, 0.0f, 15.0f);
    }

    private static void teleportPlayer(EntityPlayerMP player, Shot shot) {
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(shot.eyeX, shot.eyeY - 1.62, shot.eyeZ, shot.yaw, shot.pitch);
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || failure != null || !GregTechAPI.sFullLoadFinished) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        World world = player.worldObj;

        try {
            switch (serverPhase) {
                case WARMUP -> {
                    if (serverTicks == 0) {
                        ChunkCoordinates spawn = world.getSpawnPoint();
                        stageX = spawn.posX;
                        stageZ = spawn.posZ;
                        world.getGameRules()
                            .setOrCreateGameRule("doDaylightCycle", "false");
                        world.getGameRules()
                            .setOrCreateGameRule("doMobSpawning", "false");
                        world.getGameRules()
                            .setOrCreateGameRule("doWeatherCycle", "false");
                        world.setWorldTime(6000L);
                        world.getWorldInfo()
                            .setRaining(false);
                        world.getWorldInfo()
                            .setThundering(false);
                        player.capabilities.allowFlying = true;
                        player.capabilities.isFlying = true;
                        player.sendPlayerAbilities();
                        clearPlayerState(player);
                        positionNear(player, stageX, 4, stageZ);
                    }
                    if (++serverTicks >= 40) {
                        clearPlayerState(player);
                        serverTicks = 0;
                        serverPhase = ServerPhase.NEXT_SHOT;
                    }
                }
                case NEXT_SHOT -> {
                    player.closeScreen();
                    clearBounds(world, lastStageBounds);
                    clearPlayerState(player);
                    lastStageBounds = null;
                    currentIndex++;
                    if (currentIndex >= shots.size()) {
                        finish(null);
                        return;
                    }
                    Shot shot = shots.get(currentIndex);
                    world.setWorldTime(6000L);
                    try {
                        if (shot.placeWorld != null) shot.placeWorld.run(player, world);
                        serverTicks = 0;
                        serverPhase = ServerPhase.WAIT_SYNC;
                    } catch (Throwable err) {
                        failedShots++;
                        report.append("FAIL ")
                            .append(shot.name)
                            .append(": ")
                            .append(err)
                            .append('\n');
                        err.printStackTrace();
                    }
                }
                case WAIT_SYNC -> {
                    Shot shot = shots.get(currentIndex);
                    if (++serverTicks >= shot.syncTicks) {
                        serverTicks = 0;
                        serverPhase = ServerPhase.OPEN_AND_HANDOFF;
                    }
                }
                case OPEN_AND_HANDOFF -> {
                    Shot shot = shots.get(currentIndex);
                    try {
                        if (shot.openGui != null) shot.openGui.run(player, world);
                        clientArmed = false;
                        clientMidRan = false;
                        clientDone = false;
                        waitingForClient = true;
                        serverPhase = ServerPhase.WAIT_CLIENT;
                    } catch (Throwable err) {
                        failedShots++;
                        report.append("FAIL ")
                            .append(shot.name)
                            .append(": ")
                            .append(err)
                            .append('\n');
                        err.printStackTrace();
                        serverPhase = ServerPhase.NEXT_SHOT;
                    }
                }
                case WAIT_CLIENT -> {
                    if (clientDone) {
                        waitingForClient = false;
                        clientDone = false;
                        player.closeScreen();
                        serverTicks = 0;
                        serverPhase = ServerPhase.NEXT_SHOT;
                    }
                }
            }
        } catch (Throwable err) {
            failure = err;
        }
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (failure != null) throw new AssertionError("Server error", failure);
            mc.gameSettings.pauseOnLostFocus = false;
            if (mc.thePlayer != null) joinedOnce = true;
            else if (joinedOnce) throw new AssertionError("Client disconnected unexpectedly");
            if (!launched
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen != null && mc.currentScreen.getClass()
                    .getName()
                    .equals("galaxyspace.core.gui.GSGuiMainMenu"))
                && ++launchTicks >= 35) {
                launched = true;
                try {
                    Object cofh = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofh);
                } catch (Throwable ignored) {}
                mc.launchIntegratedServer(
                    "readme-showcase-" + mode + "-" + System.currentTimeMillis(),
                    "README Showcase",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
        } catch (Throwable err) {
            finish(err);
        }
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || !waitingForClient || clientDone) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;
        Shot shot = shots.get(currentIndex);
        try {
            if (!clientArmed) {
                clientArmed = true;
                clientMidRan = false;
                clientFrames = 0;
                WirelessMonitorConfig.enabled = false;
                mc.gameSettings.hideGUI = shot.hideGui;
                mc.gameSettings.thirdPersonView = 0;
                mc.gameSettings.clouds = false;
                mc.gameSettings.renderDistanceChunks = "gtl-quantum-computer".equals(shot.name) ? 20 : 16;
                mc.gameSettings.fovSetting = shot.fov;
                mc.gameSettings.gammaSetting = 1.0f;
                mc.thePlayer.clearActivePotions();
                mc.effectRenderer.clearEffects(mc.theWorld);
                mc.ingameGUI.getChatGUI()
                    .clearChatMessages();
                if (!shot.isGui && mc.currentScreen != null) mc.displayGuiScreen(null);
                if (shot.hasCamera) applyClientCamera(mc, shot);
                if (shot.beforeCapture != null) shot.beforeCapture.run(mc);
                return;
            }
            if (shot.hasCamera) applyClientCamera(mc, shot);
            if (shot.isGui && mc.currentScreen == null) {
                if (++clientFrames > 180) {
                    failedShots++;
                    report.append("FAIL ")
                        .append(shot.name)
                        .append(": GUI did not open\n");
                    clientDone = true;
                }
                return;
            }
            clientFrames++;
            if (shot.midAction != null && !clientMidRan && clientFrames >= shot.midActionFrame) {
                clientMidRan = true;
                shot.midAction.run(mc);
            }
            if (clientFrames < shot.waitFrames) return;
            ScreenShotHelper.saveScreenshot(
                new File("."),
                shot.name + ".png",
                mc.displayWidth,
                mc.displayHeight,
                mc.getFramebuffer());
            report.append("PASS ")
                .append(shot.name)
                .append('\n');
            System.out.println("[readme-showcase] PASS " + shot.name);
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            WirelessMonitorConfig.enabled = false;
            clientDone = true;
        } catch (Throwable err) {
            failedShots++;
            report.append("FAIL ")
                .append(shot.name)
                .append(": ")
                .append(err)
                .append('\n');
            err.printStackTrace();
            clientDone = true;
        }
    }

    private static void applyClientCamera(Minecraft mc, Shot shot) {
        mc.thePlayer.capabilities.isFlying = true;
        // On Minecraft 1.7.10 client, EntityClientPlayerMP.posY is already eye Y (yOffset = 1.62).
        mc.thePlayer.setPositionAndRotation(shot.eyeX, shot.eyeY, shot.eyeZ, shot.yaw, shot.pitch);
        mc.thePlayer.prevPosX = mc.thePlayer.lastTickPosX = shot.eyeX;
        mc.thePlayer.prevPosY = mc.thePlayer.lastTickPosY = shot.eyeY;
        mc.thePlayer.prevPosZ = mc.thePlayer.lastTickPosZ = shot.eyeZ;
        mc.thePlayer.prevRotationYaw = shot.yaw;
        mc.thePlayer.prevRotationPitch = shot.pitch;
        mc.thePlayer.rotationYawHead = shot.yaw;
        mc.thePlayer.prevRotationYawHead = shot.yaw;
    }

    private void finish(Throwable error) {
        if (finished) return;
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("report.txt"), report.toString());
            String status = error == null && failedShots == 0 ? "PASS"
                : "FAIL " + (error != null ? error : failedShots + " shot(s) failed");
            Files.writeString(Path.of("result.txt"), status);
        } catch (Exception ignored) {}
        Thread exit = new Thread(() -> {
            try {
                Thread.sleep(2500);
            } catch (InterruptedException ignored) {
                Thread.currentThread()
                    .interrupt();
            }
            FMLCommonHandler.instance()
                .exitJava(error == null && failedShots == 0 ? 0 : 1, true);
        }, "readme-showcase-exit");
        exit.setDaemon(true);
        exit.start();
        Minecraft.getMinecraft()
            .shutdown();
    }
}
