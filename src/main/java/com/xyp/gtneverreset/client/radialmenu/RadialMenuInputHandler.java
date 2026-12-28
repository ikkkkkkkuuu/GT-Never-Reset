package com.xyp.gtneverreset.client.radialmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.xyp.gtneverreset.client.gui.radialmenu.RadialGuiStack;
import com.xyp.gtneverreset.client.gui.radialmenu.RadialMenuGui;
import com.xyp.gtneverreset.client.gui.radialmenu.RadialProfileManagerGui;
import com.xyp.gtneverreset.client.radialmenu.action.ActionExecutors;
import com.xyp.gtneverreset.client.radialmenu.action.WithoutScreen;
import com.xyp.gtneverreset.client.radialmenu.input.WheelKeyBindings;
import com.xyp.gtneverreset.client.radialmenu.profile.ProfileManager;
import com.xyp.gtneverreset.client.radialmenu.script.ScriptHost;
import com.xyp.gtneverreset.client.radialmenu.script.ScriptStore;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtnrlib.client.input.KeyInjector;
import com.xyp.gtnrlib.client.input.KeybindStateTracker;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class RadialMenuInputHandler {

    public static final KeybindStateTracker KEYS = new KeybindStateTracker(
        () -> ClientConfig.radialMenu.lendKeyCodeToUnbound);

    private boolean wheelKeyDown;

    private boolean autoBindApplied;

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload event) {
        if (event.world.isRemote && event.world == Minecraft.getMinecraft().theWorld) ScriptStore.flush();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();

        if (mc.theWorld == null || mc.thePlayer == null) {
            if (wheelKeyDown) {
                wheelKeyDown = false;
            }
            autoBindApplied = false;
            KEYS.releaseAll();

            if (ScriptHost.hasRunning()) {
                ScriptHost.cancelAll("left the world");
            } else ScriptStore.flush();
            return;
        }

        if (!autoBindApplied) {
            autoBindApplied = true;
            applyAutoBind(mc);
        }

        KEYS.onClientTick();
        if (ActionExecutors.runPending() && WithoutScreen.wheelIsUp()) {
            WithoutScreen.armNextTick();
        }

        ScriptHost.onClientTick();

        RadialGuiStack.openRequested();

        if (WheelKeyBindings.nextProfile.isPressed()) {
            ProfileManager.cycle(1);
        }
        if (WheelKeyBindings.previousProfile.isPressed()) {
            ProfileManager.cycle(-1);
        }
        if (WheelKeyBindings.openEditor.isPressed()) {
            RadialGuiStack.requestOpen(new RadialProfileManagerGui());
        }

        boolean down = KeyInjector.isPhysicallyDown(WheelKeyBindings.openWheel);
        if (down != wheelKeyDown) {
            wheelKeyDown = down;
            if (down) {
                openWheel(mc);
            } else {
                releaseWheel(mc);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onTickFirst(TickEvent.ClientTickEvent event) {
        WithoutScreen.beginTick();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onTickLast(TickEvent.ClientTickEvent event) {
        WithoutScreen.endTick(event.phase == TickEvent.Phase.START);
    }

    private void applyAutoBind(Minecraft mc) {
        String serverAddress = null;
        String worldName = null;

        if (mc.isSingleplayer()) {
            if (mc.getIntegratedServer() != null) {
                worldName = mc.getIntegratedServer()
                    .getFolderName();
            }
        } else {
            ServerData data = mc.func_147104_D();
            if (data != null) {
                serverAddress = data.serverIP;
            }
        }

        ProfileManager.applyAutoBind(serverAddress, worldName);
    }

    private void openWheel(Minecraft mc) {
        if (mc.currentScreen != null) {
            return;
        }
        mc.displayGuiScreen(new RadialMenuGui());
    }

    private void releaseWheel(Minecraft mc) {
        if (mc.currentScreen instanceof RadialMenuGui) {
            ((RadialMenuGui) mc.currentScreen).onWheelKeyReleased();
        }
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
            return;
        }
        if (Minecraft.getMinecraft().currentScreen instanceof RadialMenuGui) {
            event.setCanceled(true);
        }
    }

}
