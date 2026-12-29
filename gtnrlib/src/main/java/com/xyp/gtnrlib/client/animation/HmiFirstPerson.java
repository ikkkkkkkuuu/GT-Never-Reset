package com.xyp.gtnrlib.client.animation;

import java.io.IOException;
import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBed;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBoat;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemFlintAndSteel;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemRecord;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemSign;
import net.minecraft.item.ItemSkull;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.MinecraftForgeClient;

import org.joml.Matrix4f;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

import com.xyp.gtnrlib.GTNRLib;
import com.xyp.gtnrlib.client.render.animation.DefaultItemModels;
import com.xyp.gtnrlib.compat.animation.ToolAnimationCompat;
import com.xyp.gtnrlib.compat.hmi.HmiPoseProgram;
import com.xyp.gtnrlib.config.GTNRLibConfig;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Maps the local player's rendered stack and accepted swings to HMI's two visual hand passes. */
@SideOnly(Side.CLIENT)
public final class HmiFirstPerson {

    public static final HmiFirstPerson INSTANCE = new HmiFirstPerson(false);
    public static final HmiFirstPerson OFFHAND = new HmiFirstPerson(true);
    private final boolean offhand;
    private final FirstPersonItemActions actions;
    public final Matrix4f right = new Matrix4f(), left = new Matrix4f(), item = new Matrix4f();
    private HmiPoseProgram.Scripts scripts;
    private HmiPoseProgram program;
    private boolean resetProgram;
    private Object player;
    private Item lastItem;
    private HmiItemBindings.Profile bound;
    private HmiItemBindings.HandheldTool tool;
    private ToolGrip family, displayGrip;
    private EnumAction genericAction;
    private IItemRenderer forgeRenderer;
    private final Matrix4f wristMotion = new Matrix4f(), sceneMotion = new Matrix4f();
    private int lastDamage, swings;
    private String id;
    private boolean breaking, blockUseSwing;
    private double swingStart = Double.NEGATIVE_INFINITY, lastFrame = Double.NaN;
    private double strokeStart = Double.NEGATIVE_INFINITY, strokeSeconds;
    private boolean repeatStroke;
    private int strokeSlot;

    private HmiFirstPerson(boolean offhand) {
        this.offhand = offhand;
        actions = offhand ? FirstPersonItemActions.OFFHAND : FirstPersonItemActions.INSTANCE;
    }

    public void install(HmiPoseProgram.Scripts next) throws IOException {
        var ready = next == null ? null : new HmiPoseProgram(next);
        resetProgram = false;
        scripts = next;
        program = ready;
        reset(null);
    }

    private void reset(Object nextPlayer) {
        player = nextPlayer;
        id = null;
        bound = null;
        tool = null;
        family = null;
        displayGrip = null;
        genericAction = null;
        forgeRenderer = null;
        lastItem = null;
        swings = 0;
        lastFrame = Double.NaN;
        swingStart = Double.NEGATIVE_INFINITY;
        clearStroke();
        breaking = false;
    }

    public boolean enabled() {
        return GTNRLibConfig.enableFirstPersonAnimations && program != null;
    }

    public void detach() {
        if (player == null) return;
        reset(null);
        resetProgram = true;
    }

    public HmiPoseProgram program() {
        return program;
    }

    public String itemId() {
        return id;
    }

    public String modelVariant() {
        return bound == null ? "" : bound.variant();
    }

    public HmiItemBindings.HandheldTool handheldTool() {
        return tool;
    }

    public ToolGrip displayGrip() {
        return displayGrip;
    }

    public IItemRenderer forgeRenderer() {
        return forgeRenderer;
    }

    public boolean isLantern() {
        return "minecraft:lantern".equals(id) || "minecraft:soul_lantern".equals(id);
    }

    public void duringBlockUseSwing(Runnable vanillaSwing) {
        boolean previous = blockUseSwing;
        blockUseSwing = true;
        try {
            vanillaSwing.run();
        } finally {
            blockUseSwing = previous;
        }
    }

    public void swing() {
        swing(null);
    }

    /** A server-confirmed tool action has its own trigger, independent of a predicted left click. */
    public void swing(String confirmedAction) {
        if (!enabled()) return;
        var mc = Minecraft.getMinecraft();
        var p = mc.thePlayer;
        if (p == null || mc.gameSettings.thirdPersonView != 0) return;
        var stack = actions.held(p);
        boolean holdingTool = p == player && tool != null
            && stack != null
            && stack.getItem() == lastItem
            && stack.getItemDamage() == lastDamage;
        if (blockUseSwing && (holdingTool && tool.handlesBlockUseSwing() || actions.startedThisTick("place", p)))
            return;
        boolean mining = !blockUseSwing && mc.objectMouseOver != null
            && mc.objectMouseOver.typeOfHit == MovingObjectType.BLOCK;
        if (actions.trigger(
            confirmedAction != null ? confirmedAction : blockUseSwing ? "interact" : mining ? "mining" : "attack")) {
            clearStroke();
            swingStart = Double.NEGATIVE_INFINITY;
            return;
        }
        if (p != player) return;
        if (holdingTool && tool instanceof HmiItemBindings.TwoHandedTool rig) {
            actions.interruptInspection();
            if (strokeSlot != p.inventory.currentItem) clearStroke();
            try {
                sampleStroke(p.ticksExisted, rig.strokeDuration() * 20);
            } catch (RuntimeException ex) {
                disableTool(stack, ex);
                return;
            }
            if (Double.isFinite(strokeStart)) repeatStroke = true;
            else strokeStart = p.ticksExisted;
            strokeSlot = p.inventory.currentItem;
            return;
        }
        swings++;
        swingStart = p.ticksExisted;
        breaking = mining;
    }

    public double strokeSeconds() {
        return strokeSeconds;
    }

    boolean strokeActive() {
        return Double.isFinite(strokeStart);
    }

    public void disableTool(ItemStack stack, RuntimeException failure) {
        HmiItemBindings.unregisterTool(stack.getItem(), tool);
        tool = null;
        id = null;
        clearStroke();
        GTNRLib.LOG.error("Disabled failing HMI tool adapter for {}", stack, failure);
    }

    private void sampleStroke(double now, double duration) {
        if (!Double.isFinite(duration) || duration <= 0) throw new IllegalArgumentException("Invalid stroke duration");
        if (repeatStroke && now >= strokeStart + duration) {
            strokeStart += duration;
            repeatStroke = false;
        }
        if (now >= strokeStart + duration) clearStroke();
        else strokeSeconds = Math.max(0, now - strokeStart) / 20;
    }

    private void clearStroke() {
        strokeStart = Double.NEGATIVE_INFINITY;
        strokeSeconds = 0;
        repeatStroke = false;
    }

    public boolean sample(ItemStack stack, float partial, float dip) {
        if (!enabled()) return false;
        var mc = Minecraft.getMinecraft();
        var p = mc.thePlayer;
        if (p == null || mc.gameSettings.thirdPersonView != 0 || p.isInvisible()) return false;
        boolean customUse = actions.observeUse(p);
        HmiItemBindings.HandheldTool selected = null;
        ToolGrip grip = ToolGrip.resolve(stack);
        IItemRenderer renderer = null;
        var profile = HmiItemBindings.resolve(stack);
        if (stack != null) {
            if (stack.getItem() instanceof ItemMap
                && MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.FIRST_PERSON_MAP) != null) return false;
            renderer = MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.EQUIPPED_FIRST_PERSON);
            selected = HmiItemBindings.tool(stack, renderer);
            // These adapters can own both arms and read their main-hand tool state directly.
            if (offhand && selected != null
                && (!selected.supportsOffhand() || selected instanceof HmiItemBindings.TwoHandedModel)) return false;
            if (renderer != null) {
                if (selected == null && grip == null
                    && !OreGrip.isMaterial(stack)
                    && !actions.controls(p, stack)
                    && !hasItemModel(stack, profile)) {
                    tool = null;
                    return false;
                }
            }
        }
        try {
            if (player != p) {
                if (player != null || resetProgram) program = new HmiPoseProgram(scripts);
                resetProgram = false;
                reset(p);
            }
            Item held = stack == null ? null : stack.getItem();
            boolean changed = id == null || held != lastItem || selected != tool || family != grip;
            if (changed || strokeSlot != p.inventory.currentItem
                || stack == null
                || stack.getItemDamage() != lastDamage) clearStroke();
            tool = selected;
            family = grip;
            forgeRenderer = renderer;
            int damage = stack == null ? 0 : stack.getItemDamage();
            boolean reclassify = changed || damage != lastDamage
                || !Objects.equals(bound == null ? null : bound.itemId(), profile == null ? null : profile.itemId());
            bound = profile;
            if (reclassify) {
                String previous = id;
                classify(held, stack, damage);
                changed |= !Objects.equals(previous, id);
                if (damage != lastDamage && bound == null
                    && (OreGrip.isMaterial(stack) || grip != null && held.getHasSubtypes())) changed = true;
            }
            double now = (double) p.ticksExisted + partial;
            if (!reclassify && lastFrame == now) return true;
            float seconds = Double.isNaN(lastFrame) ? 1f / 60
                : (float) Math.max(0, Math.min(program.builtIn() ? .25 : .05, (now - lastFrame) / 20));
            lastFrame = now;
            lastItem = held;
            lastDamage = damage;
            var frame = program.frame;
            boolean customEquip = actions.playing(FirstPersonActionBindings.EQUIP) && actions.controls(p, stack);
            // The previous tool's visual swing can outlast the player's swing flag.
            if (customEquip && changed) swingStart = Double.NEGATIVE_INFINITY;
            frame.set("customEquip", LuaValue.valueOf(customEquip));
            frame.set("age", p.ticksExisted);
            boolean using = stack != null && p.getItemInUse() != null
                && stack.isItemEqual(p.getItemInUse())
                && offhand == FirstPersonAnimations.usingOffhandItem();
            frame.set(
                "using",
                LuaValue.valueOf(
                    using && !customUse
                        && (genericAction == null
                            || genericAction != EnumAction.none && stack.getItemUseAction() == genericAction)));
            frame.set("ground", LuaValue.valueOf(p.onGround));
            frame.set("climb", LuaValue.valueOf(p.isOnLadder()));
            frame.set("water", LuaValue.valueOf(p.isInWater()));
            frame.set("sneak", LuaValue.valueOf(p.isSneaking()));
            frame.set(
                "inspect",
                LuaValue.valueOf(
                    !(held instanceof ItemBlock) && !actions.inspecting()
                        && mc.currentScreen == null
                        && FirstPersonAnimations.INSTANCE.inspectionKeyHeld()));
            frame.set("swings", swings);
            frame.set("speed", Math.sqrt(p.motionX * p.motionX + p.motionY * p.motionY + p.motionZ * p.motionZ));
            frame.set("vertical", p.motionY);
            frame.set("pitch", p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * partial);
            frame.set(
                "yaw",
                p.prevRotationYaw
                    + net.minecraft.util.MathHelper.wrapAngleTo180_float(p.rotationYaw - p.prevRotationYaw) * partial);
            double elapsed = now - swingStart;
            int duration = program.swingDuration(id);
            float progress = elapsed >= 0 && elapsed < duration ? (float) (elapsed / duration) : 0;
            boolean hit = elapsed < duration && breaking;
            var rig = tool instanceof HmiItemBindings.TwoHandedTool twoHanded ? twoHanded : null;
            program.pose(
                true,
                id,
                rig == null ? progress : 0,
                customEquip ? 0 : dip,
                changed,
                (swings & 1) != 0,
                rig == null && hit,
                seconds);
            right.set(program.armMatrix);
            item.set(tool instanceof HmiItemBindings.TwoHandedModel ? program.sharedPose() : program.itemMatrix);
            if (tool != null) {
                try {
                    if (rig != null) sampleStroke(now, rig.strokeDuration() * 20);
                    else if (tool.pose(stack, partial, wristMotion.identity())) {
                        if (!wristMotion.isFinite()) throw new IllegalArgumentException("Non-finite wrist transform");
                        applyWristMotion();
                    }
                } catch (RuntimeException ex) {
                    disableTool(stack, ex);
                    return false;
                }
            }
            program.pose(false, HmiPoseProgram.EMPTY, progress, 0, changed, (swings & 1) != 0, hit, seconds);
            left.set(program.armMatrix);
            actions.apply(stack, partial, right, left, item);
            return true;
        } catch (Exception ex) {
            GTNRLib.LOG.error("HMI pose failed for {}. Reload resources to retry.", id, ex);
            program = null;
            return false;
        }
    }

    private void applyWristMotion() {
        // Move the primary hand and held model together in the current, moving item's coordinate system.
        item.invert(sceneMotion)
            .mulLocal(wristMotion)
            .mulLocal(item);
        right.mulLocal(sceneMotion);
        item.mul(wristMotion);
    }

    public boolean blockPose() {
        return program.frame.get("block")
            .toboolean() && program.renderAsBlock(id);
    }

    static String equipGroup(ItemStack stack) {
        Item held = stack.getItem();
        if (held instanceof ItemMap || held instanceof ItemBow && held != Items.bow
            || held instanceof ItemFishingRod
            || held == Items.carrot_on_a_stick
            || held instanceof ItemBoat
            || ProjectorMotion.matches(stack)
            || HmiItemBindings.resolve(stack) != null
            || hasItemModel(stack, null)) return null;
        var renderer = MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.EQUIPPED_FIRST_PERSON);
        var adapter = HmiItemBindings.tool(stack, renderer);
        if (adapter != null) return adapter.equipGroup();
        var grip = ToolGrip.resolve(stack);
        if (renderer != null) {
            var specific = ToolAnimationCompat.equipGroup(stack, renderer, grip);
            if (specific != null || !OreGrip.isMaterial(stack)) return specific;
        }
        if (held == Items.bow) return "#bow";
        if (held instanceof ItemBlock) return "#block";
        if (grip == ToolGrip.SWORD) return "#sword";
        // Drills and chainsaws share mining families but have their own geometry.
        if (held instanceof ItemAxe) return "#axe";
        if (held instanceof ItemPickaxe) return "#pickaxe";
        if (held instanceof ItemFood) return "#food";
        if (displayGrip(held, grip) != null) return "#handheld";
        return "#item";
    }

    private static boolean hasItemModel(ItemStack stack, HmiItemBindings.Profile bound) {
        String name = bound == null ? String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem()))
            : bound.itemId();
        if (name.startsWith("etfuturum:")) name = "minecraft:" + name.substring(10);
        return DefaultItemModels.contains(name);
    }

    private void classify(Item held, ItemStack stack, int damage) {
        id = held == null ? HmiPoseProgram.EMPTY : String.valueOf(Item.itemRegistry.getNameForObject(held));
        // Some melee tools report "bow" to implement a charged ability. Only the visual Lua context uses the family
        // action.
        genericAction = family != null && bound == null && tool == null && !id.startsWith("minecraft:")
            ? (family == ToolGrip.SWORD ? EnumAction.block : EnumAction.none)
            : null;
        if (bound != null) id = bound.itemId();
        else if (held instanceof ItemShears && tool == null) id = "minecraft:shears";
        else if (family != null && family.reference != null && tool == null && !id.startsWith("minecraft:"))
            id = family.reference;
        else if (id.startsWith("etfuturum:")) {
            String name = id.substring("etfuturum:".length());
            if (DefaultItemModels.contains("minecraft:" + name)) id = "minecraft:" + name;
            else id = switch (name) {
                case "slime" -> "minecraft:slime_block";
                case "honey_block", "lantern", "soul_lantern", "soul_torch" -> "minecraft:" + name;
                default -> id;
            };
        } else if (id.equals("minecraft:golden_rail")) id = "minecraft:powered_rail";
        else if (id.equals("minecraft:tallgrass")) id = "minecraft:short_grass";
        else if (id.equals("minecraft:stained_glass_pane")) id = "minecraft:white_stained_glass_pane";
        else if (held instanceof ItemPotion && ItemPotion.isSplash(damage)) id = "minecraft:splash_potion";
        else if (held == Items.boat || held instanceof ItemBoat) id = "minecraft:oak_boat";
        else if (id.equals("minecraft:wooden_door")) id = "minecraft:oak_door";
        else if (id.equals("minecraft:sign")) id = "minecraft:oak_sign";
        // Legacy equipment can borrow a vanilla item's grip and tool tags while keeping its own use behaviour.
        Item shape = bound == null ? held : (Item) Item.itemRegistry.getObject(id);
        if (shape == null) shape = held;
        var tags = new LuaTable();
        if (id.startsWith("minecraft:")) {
            boolean chestBoat = id.endsWith("_chest_boat") || id.equals("minecraft:bamboo_chest_raft");
            tag(tags, "chest_boats", chestBoat);
            tag(tags, "boats", chestBoat || id.endsWith("_boat") || id.equals("minecraft:bamboo_raft"));
        }
        var grip = bound == null ? family : ToolGrip.vanilla(shape);
        if (grip != null && grip.tag != null) tag(tags, grip.tag, true);
        tag(tags, "skulls", shape instanceof ItemSkull);
        tag(tags, "doors", shape instanceof ItemDoor);
        tag(tags, "signs", shape instanceof ItemSign);
        tag(tags, "beds", shape instanceof ItemBed);
        tag(tags, "music_discs", shape instanceof ItemRecord);
        tag(tags, "nuggets", id.endsWith("_nugget"));
        tag(
            tags,
            "saplings",
            shape instanceof ItemBlock
                && net.minecraft.block.Block.getBlockFromItem(shape) instanceof net.minecraft.block.BlockSapling);
        var frame = program.frame;
        frame.set("mainItem", id);
        frame.set("tags", tags);
        EnumAction action = genericAction != null ? genericAction
            : held == null ? EnumAction.none : stack.getItemUseAction();
        frame.set("action", action.name());
        frame.set("block", LuaValue.valueOf(shape instanceof ItemBlock || DefaultItemModels.basket(id)));
        frame.set("lantern", LuaValue.valueOf(isLantern()));
        frame.set(
            "throwable",
            LuaValue.valueOf(
                shape instanceof ItemSnowball || shape instanceof ItemEgg
                    || shape instanceof ItemEnderPearl
                    || id.equals("minecraft:splash_potion")));
        displayGrip = displayGrip(shape, grip);
        if (displayGrip == null && ("minecraft:bamboo".equals(id) || "minecraft:breeze_rod".equals(id)))
            displayGrip = ToolGrip.HANDHELD;
        boolean handheld = displayGrip != null || shape instanceof ItemTool
            || shape instanceof ItemFishingRod
            || shape instanceof ItemBow
            || shape != null && shape.isFull3D();
        boolean flatMaterial = bound == null && displayGrip == null
            && !(shape instanceof ItemBlock)
            && OreGrip.isMaterial(stack);
        frame.set("translate", LuaValue.valueOf(tool == null && (!handheld || flatMaterial)));
    }

    private static ToolGrip displayGrip(Item item, ToolGrip grip) {
        if (item instanceof ItemShears || item instanceof ItemFlintAndSteel) return null;
        if (grip == null && (item == Items.stick || item == Items.bone || item == Items.blaze_rod))
            return ToolGrip.HANDHELD;
        return grip;
    }

    private static void tag(LuaTable tags, String name, boolean present) {
        if (present) tags.set(name, LuaValue.TRUE);
    }
}
