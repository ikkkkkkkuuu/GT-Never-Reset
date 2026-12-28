package com.xyp.gtnrlib.client.animation;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.gtnewhorizon.gtnhlib.compat.BaublesCompat;
import com.xyp.gtnrlib.client.render.animation.ProjectorMiniature;
import com.xyp.gtnrlib.client.render.animation.ProjectorPlayerRenderer;
import com.xyp.gtnrlib.compat.gtneverreset.ProjectorSelection;
import com.xyp.gtnrlib.config.GTNRLibConfig;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ProjectorMotion {

    public static final float FOLLOW_LIFT = .64f;
    private static final int INSPECT_TICKS = 48;
    private static final Map<EntityPlayer, ProjectorMotion> POSES = new WeakHashMap<>();
    private static Item projector;

    private final Channel lift = new Channel(), read = new Channel(), deploy = new Channel(), lock = new Channel(),
        twist = new Channel();
    private int tick = -1, inspectStart = -INSPECT_TICKS, hotbarSlot;
    private boolean present, held;
    private ProjectorSelection selection;
    private ProjectorMiniature preview;
    private int previewStart;

    private ProjectorMotion() {}

    public static void register() {
        projector = GameRegistry.findItem("gtneverreset", "multiblock_projector");
        if (projector != null) {
            ProjectorSelection.register();
            ProjectorPlayerRenderer.register(projector);
        }
    }

    public static void clear() {
        POSES.clear();
        ProjectorSelection.clear();
    }

    public static boolean matches(ItemStack stack) {
        return projector != null && stack != null && stack.getItem() == projector;
    }

    public static boolean inspect() {
        var mc = Minecraft.getMinecraft();
        var player = mc.thePlayer;
        if (player == null || mc.currentScreen != null
            || mc.gameSettings.thirdPersonView != 0
            || !HmiFirstPerson.INSTANCE.enabled()
            || player.isUsingItem()
            || player.isSwingInProgress) return false;
        var current = player.getHeldItem();
        var rendered = renderedStack(mc);
        if (current != null && !matches(current) || rendered != null && !matches(rendered)
            || matches(current) != matches(rendered)) return false;
        var pose = of(player);
        if (pose == null) return false;
        if (pose.tick - pose.inspectStart >= INSPECT_TICKS) pose.inspectStart = pose.tick;
        return true;
    }

    // Player models, armor and both eye passes can sample the same tick. Never retain the player through the value.
    public static ProjectorMotion of(EntityPlayer player) {
        if (projector == null || player == null || !GTNRLibConfig.enableFirstPersonAnimations || player.isInvisible())
            return null;
        var pose = POSES.computeIfAbsent(player, ignored -> new ProjectorMotion());
        if (pose.tick != player.ticksExisted) pose.update(player);
        return pose.present ? pose : null;
    }

    public static ProjectorMotion wornFirstPerson(EntityPlayer player) {
        var pose = of(player);
        return pose != null && !pose.held ? pose : null;
    }

    private void update(EntityPlayer player) {
        int elapsed = player.ticksExisted - tick;
        tick = player.ticksExisted;
        var mc = Minecraft.getMinecraft();
        boolean local = player == mc.thePlayer;
        var current = player.getHeldItem();
        var rendered = local && mc.gameSettings.thirdPersonView == 0 ? renderedStack(mc) : current;
        boolean nextHeld = matches(rendered);
        ItemStack stack = nextHeld ? rendered : worn(player);
        int nextSlot = player.inventory.currentItem;
        if (!present || stack == null || elapsed < 0 || elapsed > INSPECT_TICKS) {
            inspectStart = -INSPECT_TICKS;
            lift.reset();
            read.reset();
            deploy.reset();
            lock.reset();
            twist.reset();
            selection = null;
            preview = null;
            elapsed = 1;
        }
        if (nextHeld != held || nextSlot != hotbarSlot) inspectStart = -INSPECT_TICKS;
        present = stack != null;
        held = nextHeld;
        hotbarSlot = nextSlot;
        if (!present) return;

        boolean open = local && ModularScreen.isActive("gtneverreset", "multiblock_projector");
        if (local && (mc.currentScreen != null || player.isSwingInProgress
            || player.isUsingItem()
            || mc.gameSettings.thirdPersonView != 0
            || current != null && !matches(current))) {
            inspectStart = -INSPECT_TICKS;
        }
        int inspectAge = tick - inspectStart;
        String state = state(stack);
        boolean locked = "LOCKED".equals(state) || "ANCHORED".equals(state);
        boolean following = "FOLLOW".equals(state);
        lift.advance(open || inspectAge < 40 ? 1 : following ? FOLLOW_LIFT : locked ? .4f : 0, elapsed, 10);
        read.advance(open || inspectAge >= 3 && inspectAge < 37 ? 1 : 0, elapsed, 11);
        twist.advance(inspectAge >= 6 && inspectAge < 35 ? 1 : 0, elapsed, 7);
        deploy.advance(
            following || locked || open && lift.value > .18f || inspectAge >= 10 && inspectAge < 34 ? 1 : 0,
            elapsed,
            9);
        lock.advance(locked ? 1 : 0, elapsed, 6);
        if (open || following || locked || inspectAge < INSPECT_TICKS || deploy.value > 0) {
            if (selection == null) selection = new ProjectorSelection();
            var next = selection.update(stack, local, open);
            if (next != preview) previewStart = tick;
            preview = next;
        } else {
            preview = null;
            selection = null;
        }
    }

    public ProjectorMiniature preview() {
        return preview;
    }

    public float previewYaw(float partial) {
        // Begin at a three-quarter view, so a short inspection also shows the long side of a machine.
        return -36 - ((tick - previewStart) % 300 + partial) * 1.2f;
    }

    public int previewMachine() {
        return preview == null ? 0 : preview.machine();
    }

    public int previewBlocks() {
        return preview == null ? 0 : preview.blocks();
    }

    public float lift(float partial) {
        return lift.sample(partial);
    }

    public float read(float partial) {
        return read.sample(partial);
    }

    public float deploy(float partial) {
        return deploy.sample(partial);
    }

    public float lock(float partial) {
        return lock.sample(partial);
    }

    public float time(float partial) {
        return ((tick % 72000) + partial) / 20;
    }

    public float inspection(float partial) {
        return twist.sample(partial);
    }

    public float tap(float partial) {
        float age = tick - inspectStart + partial;
        return ease((age - 4) / 6) * (1 - ease((age - 11) / 6));
    }

    private static float ease(float progress) {
        float t = Math.max(0, Math.min(1, progress));
        return t * t * (3 - 2 * t);
    }

    private static ItemStack renderedStack(Minecraft mc) {
        if (mc.entityRenderer.itemRenderer instanceof FirstPersonAnimations.EquippedStack equipped) {
            return equipped.gtnrlib$equippedStack();
        }
        return mc.thePlayer.getHeldItem();
    }

    private static ItemStack worn(EntityPlayer player) {
        var baubles = BaublesCompat.getBaubles(player);
        ItemStack idle = null;
        if (baubles != null) {
            for (int i = 0; i < baubles.getSizeInventory(); i++) {
                var stack = baubles.getStackInSlot(i);
                if (!matches(stack)) continue;
                String state = state(stack);
                if (!state.isEmpty() && !"IDLE".equals(state)) return stack;
                if (idle == null) idle = stack;
            }
        }
        return idle;
    }

    private static String state(ItemStack stack) {
        var tag = stack.getTagCompound();
        return tag == null || !tag.hasKey("Plan", 10) ? ""
            : tag.getCompoundTag("Plan")
                .getString("State");
    }

    private static final class Channel {

        private float from, previous, value, target;
        private int age;

        void reset() {
            from = previous = value = target = 0;
            age = 0;
        }

        void advance(float next, int elapsed, int duration) {
            previous = value;
            if (target != next) {
                target = next;
                from = value;
                age = 0;
            }
            age = Math.min(duration, age + elapsed);
            value = from + (target - from) * ease((float) age / duration);
        }

        float sample(float partial) {
            return previous + (value - previous) * partial;
        }
    }
}
