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
            for (var item : new Item[] { Items.filled_map, Items.fishing_rod, Items.boat, Items.water_bucket }) {
                qa.equip(mc, new ItemStack(item));
                qa.tickPlayer();
                qa.require(!actions.playing("equip"), "keeps the special grip for " + item.getUnlocalizedName());
            }
            qa.equip(mc, new ItemStack(Items.emerald, 5));
            qa.tickPlayer();
            capture(
                qa,
                mc,
                "emerald",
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
            checkArrivals(qa, mc);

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

    private record Frame(Matrix4f item, Vector3f hand, Vector3f support) {

        Vector3f point(float x, float y, float z) {
            return item.transformPosition(new Vector3f(x, y, z));
        }

        Vector3f grip() {
            return point(.0393f, -.1208f, .1066f);
        }

        Vector3f head() {
            return point(.0393f, .66f, -.031f);
        }

        Vector3f center() {
            return point(0, .1875f, .0625f);
        }
    }

    static Frame[] record(AnimationClientChecks qa, Minecraft mc, String name, int count) throws Exception {
        var player = mc.thePlayer;
        var stack = player.getHeldItem();
        var saved = stack.copy();
        var actions = FirstPersonItemActions.INSTANCE;
        var hmi = HmiFirstPerson.INSTANCE;
        var model = ((RenderPlayer) RenderManager.instance.getEntityRenderObject(player)).modelBipedMain;
        String clip = "gtnrlib:" + (name.equals("tic-hammer") ? "hammer" : name) + "_equip";
        qa.require(actions.equipTime(clip, 0) == 0, name + " selects its equip clip");
        Frame[] frames = new Frame[count];
        float inset = .4f * Math.max(0, 16f / 9 - (float) mc.displayWidth / mc.displayHeight);
        try (var right = new AnimationBlockInspectChecks.ArmProbe(model, false);
            var left = new AnimationBlockInspectChecks.ArmProbe(model, true)) {
            for (int i = 0; i < count; i++) {
                if (i > 0 && i % 3 == 0) {
                    player.ticksExisted++;
                    qa.advanceHands(mc, 1);
                }
                float partial = i % 3 / 3f;
                drawEquip(qa, mc, String.format(Locale.ROOT, "%s-equip-%02d", name, i), partial);
                frames[i] = new Frame(
                    new Matrix4f(hmi.item),
                    right.hand()
                        .add(inset, 0, .1f),
                    left.hand()
                        .add(inset, 0, .1f));
                if (!hmi.item.isFinite() || !hmi.right.isFinite() || !hmi.left.isFinite())
                    throw new AssertionError("invalid " + name + " pose at " + i);
            }
        }
        qa.require(
            !actions.playing("equip") && player.getHeldItem() == stack
                && ItemStack.areItemStacksEqual(stack, saved)
                && !player.isSwingInProgress
                && !player.isUsingItem(),
            name + " finishes without using or consuming the stack");
        return frames;
    }

    private static Frame[] equip(AnimationClientChecks qa, Minecraft mc, ItemStack stack, String name, int count)
        throws Exception {
        qa.equip(mc, stack);
        qa.tickPlayer();
        return AnimationEquipChecks.record(qa, mc, name, count);
    }

    private static void checkArrivals(AnimationClientChecks qa, Minecraft mc) throws Exception {
        var food = equip(qa, mc, new ItemStack(Items.apple, 5), "food", 66);
        qa.require(
            food[16].center().y > food[9].center().y + .15f && food[16].center().y > food[24].center().y + .15f
                && food[39].center().y > food[30].center().y + .2f
                && food[39].center().y > food[48].center().y + .2f,
            "food leaves the hand twice and lands after both arcs");
        var axe = equip(qa, mc, new ItemStack(Items.iron_axe), "axe", 60);
        qa.require(
            axe[0].hand.x > axe[18].hand.x + .24f && axe[6].head().x > axe[6].grip().x + .36f
                && axe[21].head().x < axe[21].grip().x - .55f
                && axe[21].hand.y > axe[30].hand.y + .2f,
            "axe comes forward from the shoulder, sweeps across the hand and pulls the fist down");
        var pick = equip(qa, mc, new ItemStack(Items.diamond_pickaxe), "pickaxe", 60);
        qa.require(
            pick[0].grip().x > pick[18].grip().x + .65f && pick[9].grip()
                .distance(pick[9].hand) > .22f
                && pick[18].grip()
                    .distance(pick[18].hand) < .08f
                && pick[18].head().x < pick[18].hand.x
                && pick[30].head().x > pick[30].hand.x + .15f,
            "pickaxe spins in from the right, seats its handle and flicks outward");
        var book = equip(qa, mc, new ItemStack(Items.book), "book", 78);
        qa.require(book[0].center().x > book[26].center().x + .35f, "book enters from the side");
        var bottle = equip(qa, mc, new ItemStack(Items.potionitem, 1, 8197), "potion", 60);
        qa.require(
            bottle[15].center().y > bottle[24].center().y + .1f && bottle[12].item.m11() < 0
                && bottle[24].item.m11() > 0,
            "potion flips in the air and lands upright");
        for (var variant : new ItemStack[] { new ItemStack(Items.writable_book), new ItemStack(Items.written_book),
            new ItemStack(Items.enchanted_book), new ItemStack(Items.potionitem, 1, 16389) }) {
            qa.equip(mc, variant);
            qa.tickPlayer();
            String id = variant.getItem() == Items.potionitem ? "potion" : "book";
            mc.thePlayer.ticksExisted += 11;
            drawEquip(
                qa,
                mc,
                "equip-variant-" + variant.getItem()
                    .getUnlocalizedName(),
                .5f);
            qa.require(
                FirstPersonItemActions.INSTANCE.equipTime("gtnrlib:" + id + "_equip", .5f) > .5,
                "also renders " + variant.getItem()
                    .getUnlocalizedName() + " during " + id + " equip");
        }
        var bow = equip(qa, mc, new ItemStack(Items.bow), "bow", 63);
        var launch = bow[9].point(-.0601f, -.1109f, -.0022f);
        var flight = bow[18].point(-.0601f, -.1109f, -.0022f);
        var arrive = bow[27].point(-.0601f, -.1109f, -.0022f);
        qa.require(
            launch.distance(bow[9].support) < .14f && arrive.distance(bow[27].hand) < .14f
                && flight.distance(bow[18].hand) > .18f
                && flight.distance(bow[18].support) > .18f,
            "bow arcs between hands, left to right");
        qa.require(
            bow[42].support.distance(bow[36].support) > .07f && bow[42].hand.distance(bow[36].hand) < .10f,
            "the left hand pulls the string while the right holds the grip");
    }

    static void hammer(AnimationClientChecks qa, Minecraft mc, ItemStack hammer, String name) throws Exception {
        int tick = mc.thePlayer.ticksExisted;
        var previous = mc.thePlayer.getHeldItem();
        try {
            var frames = equip(qa, mc, hammer, name, 60);
            var caught = frames[15];
            qa.require(
                frames[6].grip().y > caught.grip().y + .25f && caught.point(0, -.1585f, .103f)
                    .distance(caught.hand) < .14f
                    && caught.point(0, .2618f, .0292f)
                        .distance(caught.support) < .14f,
                name + " drops into both palms");
            qa.require(
                frames[21].hand.y < caught.hand.y - .1f && frames[21].support.y < caught.support.y - .1f,
                name + " drives both hands down after the catch");
        } finally {
            qa.equip(mc, previous);
            qa.tickPlayer();
            qa.settleEquip(mc);
            mc.thePlayer.ticksExisted = tick;
            HmiFirstPerson.INSTANCE.detach();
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
