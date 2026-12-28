package com.xyp.gtnrlib.qa;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;
import com.xyp.gtnrlib.client.animation.HmiFirstPerson;

final class AnimationEquipChecks {

    private AnimationEquipChecks() {}

    static void verify(AnimationClientChecks qa, Minecraft mc) throws Exception {
        var player = mc.thePlayer;
        var actions = FirstPersonItemActions.INSTANCE;
        var previous = player.getHeldItem();
        int tick = player.ticksExisted;
        try {
            qa.equip(mc, null);
            qa.tickPlayer();
            for (var item : new Item[] { Items.filled_map, Items.bow, Items.fishing_rod, Items.boat,
                Items.water_bucket }) {
                qa.equip(mc, new ItemStack(item));
                qa.tickPlayer();
                qa.require(!actions.playing("equip"), "keeps the special grip for " + item.getUnlocalizedName());
            }
            qa.equip(mc, new ItemStack(Items.apple, 5));
            qa.tickPlayer();
            capture(
                qa,
                mc,
                "apple",
                new Vector3f(0, .1875f, .0625f),
                new Vector3f(.09f, -.06f, .08f),
                new Vector3f(0, .39f, .0625f));
            qa.equip(mc, new ItemStack(Blocks.planks));
            qa.tickPlayer();
            capture(
                qa,
                mc,
                "planks",
                new Vector3f(-.15f, .215f, .14f),
                new Vector3f(0, .065f, .11f),
                new Vector3f(-.15f, .365f, .14f));
            qa.equip(mc, new ItemStack(Items.diamond_pickaxe));
            qa.tickPlayer();
            capture(
                qa,
                mc,
                "pickaxe",
                new Vector3f(0, .25f, .03f),
                new Vector3f(0, -.046f, .083f),
                new Vector3f(0, .419f, -.114f));

            checkSword(qa, mc);
            for (int damage : new int[] { 0, 1 }) {
                qa.equip(mc, new ItemStack(Items.fish, 1, damage));
                qa.tickPlayer();
                qa.require(actions.playing("equip"), "fish equip binding selected for metadata " + damage);
                player.ticksExisted += 8;
                qa.tickPlayer();
                qa.require(
                    actions.playing("equip") == (damage == 1),
                    "specific metadata overrides the short wildcard equip clip for " + damage);
            }
            var food = new ItemStack(Items.bread, 3);
            qa.equip(mc, food);
            qa.tickPlayer();
            qa.require(actions.playing("equip"), "default equip follows an interrupted item override");
            player.setItemInUse(food, food.getMaxItemUseDuration());
            qa.tickPlayer();
            qa.require(!actions.playing("equip") && player.isUsingItem(), "eating immediately interrupts equip");
            player.clearItemInUse();
            qa.equip(mc, new ItemStack(Items.iron_ingot));
            qa.tickPlayer();
            qa.require(actions.playing("equip"), "ingots receive the default toss");
            qa.equip(mc, null);
            qa.tickPlayer();
            qa.require(!actions.playing("equip"), "switching to an empty hand cancels the toss");
        } finally {
            player.clearItemInUse();
            player.ticksExisted = tick;
            qa.equip(mc, previous);
            qa.tickPlayer();
            HmiFirstPerson.INSTANCE.detach();
        }
    }

    static void capture(AnimationClientChecks qa, Minecraft mc, String name, Vector3f center, Vector3f grip,
        Vector3f tip) throws Exception {
        var player = mc.thePlayer;
        var actions = FirstPersonItemActions.INSTANCE;
        var hmi = HmiFirstPerson.INSTANCE;
        var tool = player.getHeldItem();
        var saved = tool.copy();
        var model = ((RenderPlayer) RenderManager.instance.getEntityRenderObject(player)).modelBipedMain;
        qa.require(actions.playing("equip"), name + " equip starts automatically");
        try (var arm = new AnimationBlockInspectChecks.ArmProbe(model, false)) {
            int ticks = 18;
            var centers = new Vector3f[ticks];
            var grips = new Vector3f[ticks];
            var hands = new Vector3f[ticks];
            var tips = new Vector3f[ticks];
            for (int frame = 0; frame < ticks * 3; frame++) {
                if (frame > 0 && frame % 3 == 0) {
                    player.ticksExisted++;
                    qa.advanceHands(mc, 1);
                }
                float partial = frame % 3 / 3f;
                drawEquip(qa, mc, String.format(Locale.ROOT, "%s-equip-%02d", name, frame), partial);
                if (frame == 17) {
                    var pose = new Matrix4f(hmi.item);
                    var hand = arm.hand();
                    drawEquip(qa, mc, name + "-equip-repeat", partial);
                    qa.require(
                        pose.equals(hmi.item) && hand.equals(arm.hand()),
                        "extra render passes do not advance the incoming item");
                }
                if (frame % 3 != 0) continue;
                int i = frame / 3;
                centers[i] = hmi.item.transformPosition(new Vector3f(center));
                grips[i] = hmi.item.transformPosition(new Vector3f(grip));
                // The probe includes the renderer's viewport adjustment, while the item pose is still in hand space.
                hands[i] = arm.hand()
                    .add(.4f * Math.max(0, 16f / 9 - (float) mc.displayWidth / mc.displayHeight), 0, .1f);
                tips[i] = hmi.item.transformPosition(new Vector3f(tip));
            }
            qa.require(
                centers[0].y < -.8f && centers[5].y > centers[2].y + .3f && centers[5].y > centers[8].y + .1f,
                name + " enters from below, crests and descends");
            qa.require(tips[4].y < grips[4].y && tips[8].y > grips[8].y, name + " flips back upright for the catch");
            qa.require(
                grips[5].distance(hands[5]) > .4f && grips[6].distance(hands[6]) > .25f,
                name + " remains clear of the reaching hand during flight");
            qa.require(
                hands[8].y > hands[5].y + .25f && hands[8].y > hands[10].y + .06f && grips[8].distance(hands[8]) < .22f,
                "right hand reaches and absorbs the catch for " + name
                    + ", grip distance "
                    + grips[8].distance(hands[8]));
            for (int i = 9; i < ticks; i++) {
                if (grips[i].distance(hands[i]) > .22f) throw new AssertionError(name + " slipped after catch at " + i);
            }
            qa.require(
                !actions.playing("equip") && player.getHeldItem() == tool
                    && ItemStack.areItemStacksEqual(tool, saved)
                    && !player.isSwingInProgress
                    && !player.isUsingItem(),
                "arrival is a single visual action with no tool use");
        }
    }

    private static void checkSword(AnimationClientChecks qa, Minecraft mc) throws Exception {
        var player = mc.thePlayer;
        var actions = FirstPersonItemActions.INSTANCE;
        var hmi = HmiFirstPerson.INSTANCE;
        var stack = new ItemStack(Items.diamond_sword);
        var saved = stack.copy();
        var model = ((RenderPlayer) RenderManager.instance.getEntityRenderObject(player)).modelBipedMain;
        qa.equip(mc, stack);
        qa.tickPlayer();
        qa.require(actions.playing("equip"), "sword equip starts automatically");
        float maxSlip = 0;
        var blade = new Vector3f[66];
        var separation = new float[blade.length];
        try (var arm = new AnimationBlockInspectChecks.ArmProbe(model, false)) {
            for (int i = 0; i < blade.length; i++) {
                if (i > 0 && i % 3 == 0) {
                    player.ticksExisted++;
                    qa.advanceHands(mc, 1);
                }
                drawEquip(qa, mc, String.format(Locale.ROOT, "sword-equip-%02d", i), i % 3 / 3f);
                var fist = arm.hand()
                    .add(.4f * Math.max(0, 16f / 9 - (float) mc.displayWidth / mc.displayHeight), 0, .1f);
                // The mounted sword handle crosses the fist near sprite texel (13, 3).
                var grip = hmi.item.transformPosition(new Vector3f(.0393f, -.1208f, .1066f));
                separation[i] = grip.distance(fist);
                blade[i] = hmi.item.transformDirection(new Vector3f(0, .9848078f, -.1736482f))
                    .normalize();
                if (i >= 21) maxSlip = Math.max(maxSlip, separation[i]);
            }
        }
        qa.require(separation[12] > .4f && separation[18] > .2f, "blade spins freely before the catch");
        qa.require(maxSlip < .04f, "sword hilt stays in the fist throughout the flourish, maximum slip " + maxSlip);
        qa.require(
            blade[21].x < -.4f && blade[33].x > .4f && blade[39].y < -.25f && blade[42].x < -.45f && blade[48].y > .7f,
            "caught blade circles the wrist and recovers point up");
        qa.require(
            !actions.playing("equip") && player.getHeldItem() == stack
                && ItemStack.areItemStacksEqual(stack, saved)
                && !player.isSwingInProgress
                && !player.isUsingItem(),
            "sword draw finishes without a gameplay swing or block");
        var iron = new ItemStack(Items.iron_sword);
        qa.equip(mc, iron);
        qa.tickPlayer();
        player.ticksExisted += 17;
        qa.tickPlayer();
        qa.require(actions.playing("equip"), "iron sword shares the extended sword flourish");
        player.setItemInUse(iron, iron.getMaxItemUseDuration());
        qa.tickPlayer();
        qa.require(!actions.playing("equip") && player.isUsingItem(), "blocking interrupts the flourish");
        player.clearItemInUse();
        qa.equip(mc, stack);
        qa.tickPlayer();
        qa.require(actions.playing("equip"), "switching back replays the sword draw");
        hmi.swing();
        qa.require(!actions.playing("equip"), "attack interrupts the sword draw");
    }

    private static void drawEquip(AnimationClientChecks qa, Minecraft mc, String name, float partial) throws Exception {
        qa.draw(mc, name, partial, () -> mc.entityRenderer.renderWorld(partial, 0));
    }
}
