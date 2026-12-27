package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import com.gtnewhorizon.structurelib.alignment.constructable.ChannelDataAccessor;
import com.gtnewhorizon.structurelib.alignment.constructable.IConstructable;
import com.xyp.gtneverreset.client.projector.ProjectorChannels;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import blockrenderer6343.client.utils.BRUtil;
import blockrenderer6343.client.utils.ConstructableData;
import blockrenderer6343.client.utils.GuiSlider;
import blockrenderer6343.integration.gregtech.GTNEIMultiblockHandler;
import blockrenderer6343.integration.nei.GuiMultiblockHandler;
import blockrenderer6343.integration.nei.MultiblockHandler;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.Recipe.RecipeId;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.common.misc.GTStructureChannels;

@Mod(
    modid = "gtnrprojectorcoilqa",
    name = "Coil preview checks",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:blockrenderer6343")
public class ProjectorCoilChecks {

    private static final List<GTNRMachineID> MACHINES = List.of(
        GTNRMachineID.SuperBlastSmelter,
        GTNRMachineID.MegaDistillery,
        GTNRMachineID.MegaPresser,
        GTNRMachineID.MegaWiremill);
    private static final String COIL = GTStructureChannels.HEATING_COIL.get();
    private boolean launched, done;
    private int ticks, index, frames, scanWait;
    private ProjectorSimulation simulation;
    private CoilLookup lookup;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.projector.coils.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (done) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            mc.shutdown();
            return;
        }
        try {
            if (++ticks > 4200) throw new AssertionError("Timeout at machine " + index);
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "coil-" + System.currentTimeMillis(),
                    "Coil QA",
                    new WorldSettings(3L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
                return;
            }
            if (!launched || mc.thePlayer == null || mc.thePlayer.ticksExisted < 40) return;
            var id = MACHINES.get(index);
            int minimum = id == GTNRMachineID.MegaWiremill ? 8 : 7;
            if (frames == 0) {
                if (simulation == null) {
                    var plan = new ProjectorPlan();
                    plan.selectMachine(id.id);
                    simulation = new ProjectorSimulation(plan.settings(), ProjectorSimulation.CLIENT_BUDGET);
                }
                if (!simulation.step(20_000_000L)) return;
                if (!checkOptions(id, minimum)) return;
                simulation = null;
                require(
                    GuiCraftingRecipe.openRecipeGui("item", ProjectorMachines.stackOf(id.id)),
                    "No NEI recipes for " + id);
                var screen = (GuiCraftingRecipe) mc.currentScreen;
                var handler = screen.getCurrentRecipeHandlers()
                    .stream()
                    .filter(GTNEIMultiblockHandler.class::isInstance)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("No NEI structure tab for " + id));
                screen.openTargetRecipe(RecipeId.of(handler, 0));
                frames++;
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private boolean checkOptions(GTNRMachineID id, int first) throws Exception {
        var shape = simulation.result();
        var tiers = ProjectorChannels.tiers(COIL, shape);
        require(
            shape.failure.isEmpty() && shape.limit.isEmpty()
                && shape.groupOfChannel(COIL) >= 0
                && tiers.firstKey() == first
                && tiers.lastKey() == 14
                && tiers.size() == 15 - first,
            id + " projector " + tiers.keySet() + " " + shape.failure + " " + shape.limit);
        var controller = (IConstructable) GregTechAPI.METATILEENTITIES[id.id];
        // BlockRenderer publishes its ingredient index asynchronously, after scanning all controllers.
        if (lookup == null) lookup = new CoilLookup();
        if (!lookup.includes(
            tiers.firstEntry()
                .getValue(),
            controller) && scanWait++ < 200) return false;
        scanWait = 0;
        var data = ConstructableData.getTierData(controller);
        for (var tier : tiers.entrySet()) {
            var stack = tier.getValue();
            require(lookup.includes(stack, controller), id + " missing from NEI uses of coil " + tier.getKey());
            int indexed = data.getItemTiers()
                .get(BRUtil.hashStack(stack));
            require(indexed == tier.getKey(), id + " coil " + tier.getKey() + " indexed at " + indexed);
        }
        var display = ProjectorChannels.class
            .getDeclaredMethod("displayedTier", ProjectorPlan.class, String.class, TreeMap.class);
        display.setAccessible(true);
        var plan = new ProjectorPlan();
        plan.selectMachine(id.id);
        for (int raw : new int[] { 0, 1, first, first + 1, 14, 15 }) {
            plan.setChannel(COIL, raw);
            int visible = (int) display.invoke(null, plan, COIL, tiers);
            require(
                visible == (raw == 0 ? 0 : Math.clamp(raw, first, 14)) && plan.channels.getOrDefault(COIL, 0) == raw,
                id + " stored tier " + raw + " shown as " + visible);
        }
        return true;
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done || frames == 0) return;
        try {
            var mc = Minecraft.getMinecraft();
            var id = MACHINES.get(index);
            int first = id == GTNRMachineID.MegaWiremill ? 8 : 7;
            if (++frames == 7) {
                var gui = MultiblockHandler.getCurrentGuiHandler();
                require(gui != null, id + " structure page did not open");
                List<?> buttons = (List<?>) field(gui, "allButtons");
                GuiSlider coil = buttons.stream()
                    .filter(GuiSlider.class::isInstance)
                    .map(GuiSlider.class::cast)
                    .filter(s -> COIL.equalsIgnoreCase(s.name))
                    .findFirst()
                    .orElseThrow();
                require(coil.isUnset() && coil.getMaxValue() == 14, id + " slider max " + coil.getMaxValue());
                for (int tier = first - 1; tier <= 15; tier++) {
                    coil.setValue(tier);
                    int selected = ChannelDataAccessor.getChannelData((ItemStack) field(gui, "trigger"), COIL);
                    require(selected == Math.clamp(tier, first, 14), id + " slider " + tier + " wrote " + selected);
                }
                System.out.println("Verified NEI and projector coil tiers " + first + "-14 on " + id);
            }
            if (frames == 13) {
                String image = "coil-" + id + ".png";
                ScreenShotHelper
                    .saveScreenshot(new File("."), image, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                require(Files.size(Path.of("screenshots", image)) > 32_768, "Missing screenshot " + image);
                mc.thePlayer.closeScreen();
                frames = 0;
                if (++index == MACHINES.size()) finish(null);
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private static final class CoilLookup extends GTNEIMultiblockHandler {

        private boolean includes(ItemStack stack, IConstructable controller) {
            return tryLoadingMultiblocks(stack).contains(controller);
        }
    }

    private static Object field(GuiMultiblockHandler gui, String name) throws ReflectiveOperationException {
        Field field = GuiMultiblockHandler.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(gui);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void finish(Throwable failure) {
        done = true;
        var result = new StringWriter();
        if (failure == null) result.write("PASS\n");
        else failure.printStackTrace(new PrintWriter(result));
        try {
            Files.writeString(Path.of("result.txt"), result.toString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
