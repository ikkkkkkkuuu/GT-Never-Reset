package com.xyp.gtnrlib.client.animation;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import com.xyp.gtnrlib.GTNRLib;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Client-thread bindings from legacy stacks to the item identities used by the local HMI release. */
@SideOnly(Side.CLIENT)
public final class HmiItemBindings {

    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Map<Item, Function<ItemStack, Profile>> bindings = new IdentityHashMap<>();

    private static final Map<Item, List<HandheldTool>> tools = new IdentityHashMap<>();

    /** Opt in a Forge handheld renderer. Called on the client thread. */
    public interface HandheldTool {

        boolean matches(ItemStack stack, IItemRenderer renderer);

        /** Opt in a stack that has no active Forge first-person renderer. Existing renderer adapters stay opt-out. */
        default boolean matchesVanilla(ItemStack stack) {
            return false;
        }

        /** Whether a single-hand adapter can also render in Backhand's independent mirrored pass. */
        default boolean supportsOffhand() {
            return false;
        }

        /** Optional default equip binding for this model. Explicit item bindings take precedence. */
        default String equipGroup() {
            return null;
        }

        /** Optional complete mount for a native Forge model, before Forge applies its equipped render helper. */
        default Matrix4fc equippedMount(ItemStack stack) {
            return null;
        }

        /** Optional alignment in Forge's unit sprite coordinates (X points towards the texture's left edge, Y up). */
        default Matrix4fc spriteMount() {
            return null;
        }

        /** True when the owner provides a separate, confirmed block-use motion. */
        default boolean handlesBlockUseSwing() {
            return false;
        }

        /** Write an optional wrist motion in HMI item space. The arm and item receive the same rigid transform. */
        default boolean pose(ItemStack stack, float partial, Matrix4f motion) {
            return false;
        }
    }

    /** A model and two hand grips drawn together in the player's moving first-person frame. */
    public interface TwoHandedModel extends HandheldTool {

        /** Whether the current tool state permits an inspection pose. */
        default boolean canInspect(ItemStack stack) {
            return true;
        }

        void renderGripped(ItemStack stack, IItemRenderer renderer, float partial, GripHands hands);
    }

    /** A two-handed tool driven by accepted swing strokes. */
    public interface TwoHandedTool extends TwoHandedModel {

        /** Positive duration of one accepted first-person swing in seconds. */
        double strokeDuration();

        /** Draw the tool and both hands. Time is zero at rest. The current matrix already includes shared inertia. */
        void render(ItemStack stack, IItemRenderer renderer, double strokeSeconds, GripHands hands);

        @Override
        default void renderGripped(ItemStack stack, IItemRenderer renderer, float partial, GripHands hands) {
            render(stack, renderer, HmiFirstPerson.INSTANCE.strokeSeconds(), hands);
        }
    }

    @FunctionalInterface
    public interface GripHands {

        /** Draw the player's skinned arm with the fist centered at the origin and the elbow pointing along -Y. */
        void draw(boolean left);
    }

    public static void registerTool(Item item, HandheldTool adapter) {
        var entries = tools.computeIfAbsent(Objects.requireNonNull(item), unused -> new ArrayList<>());
        if (!entries.contains(Objects.requireNonNull(adapter))) entries.add(adapter);
    }

    public static void unregisterTool(Item item, HandheldTool adapter) {
        var entries = tools.get(item);
        if (entries != null && entries.remove(adapter) && entries.isEmpty()) tools.remove(item);
    }

    static HandheldTool tool(ItemStack stack, IItemRenderer renderer) {
        var entries = tools.get(stack.getItem());
        if (entries != null) for (var it = entries.iterator(); it.hasNext();) {
            var entry = it.next();
            try {
                if (renderer == null ? entry.matchesVanilla(stack) : entry.matches(stack, renderer)) return entry;
            } catch (RuntimeException ex) {
                it.remove();
                GTNRLib.LOG.error("Disabled failing HMI tool matcher for {}", stack, ex);
            }
        }
        return null;
    }

    /**
     * The optional variant selects a value in an upstream component selector, for example "blue" for axolotl buckets.
     */
    public record Profile(String itemId, String variant) {

        public Profile {
            Objects.requireNonNull(itemId);
            Objects.requireNonNull(variant);
            if (!ITEM_ID.matcher(itemId)
                .matches()) throw new IllegalArgumentException("Invalid namespaced HMI item id: " + itemId);
        }

        public Profile(String itemId) {
            this(itemId, "");
        }
    }

    /** A resolver can inspect damage and NBT and return null to use normal identification for this stack. */
    public static void register(Item item, Function<ItemStack, Profile> resolver) {
        if (bindings.putIfAbsent(Objects.requireNonNull(item), Objects.requireNonNull(resolver)) != null)
            throw new IllegalArgumentException("HMI item already bound: " + Item.itemRegistry.getNameForObject(item));
    }

    public static void unregister(Item item) {
        bindings.remove(item);
    }

    static Profile resolve(ItemStack stack) {
        if (stack == null) return null;
        var resolver = bindings.get(stack.getItem());
        if (resolver == null) return null;
        try {
            return resolver.apply(stack);
        } catch (RuntimeException ex) {
            bindings.remove(stack.getItem(), resolver);
            GTNRLib.LOG
                .error("Disabled failing HMI binding for {}", Item.itemRegistry.getNameForObject(stack.getItem()), ex);
            return null;
        }
    }

    private HmiItemBindings() {}
}
