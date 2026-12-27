package com.xyp.gtneverreset.common.me.routing.machine;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.multiblock.IntegratedAssembler;
import com.xyp.gtneverreset.common.machine.multiblock.SuperBlastSmelter;
import com.xyp.gtneverreset.common.machine.multiblock.ThreeRingCollider;

import gregtech.api.enums.GTValues;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

/**
 * Can the machine run the recipe at all: enough power (energy and laser hatches, amperage, the machine's EU discount)
 * and whatever else the machine checks itself before it starts a recipe (coil heat with its per-voltage bonus, glass
 * or casing tier, ...). The machine is asked through its own GT processing logic, so every machine applies its own
 * rules; nothing here guesses them. Only machines whose check is known to only read are asked
 * ({@link ReadOnlyRecipeCheck}); for the others the power check is all.
 */
public final class MachineLimits {

    private static final Field LOGIC = field(MTEMultiBlockBase.class, "processingLogic");
    private static final Method VALIDATE = method(ProcessingLogic.class, "validateRecipe", GTRecipe.class);
    private static final Field EU_MODIFIER = field(ProcessingLogic.class, "euModifier");
    private static final Field EU_MOD_SUPPLIER = field(ProcessingLogic.class, "euModSupplier");

    private MachineLimits() {}

    /**
     * Why a machine among these that runs the map can't run the recipe; null if all can (or none could be asked).
     * Every one must: a P2P interface hands the inputs to whichever of its outputs is free.
     */
    public static Reason whyNot(List<IMetaTileEntity> machines, RecipeMap<?> map, GTRecipe recipe) {
        if (recipe == null) return null;
        for (IMetaTileEntity mte : machines) {
            if (map != null && mte instanceof RecipeMapWorkable w
                && !w.getAvailableRecipeMaps()
                    .contains(map))
                continue;
            if (mte instanceof IntegratedAssembler assembler) {
                CheckRecipeResult requirements = assembler.checkAssemblyRequirements(map, recipe);
                if (!requirements.wasSuccessful()) return Reason.machine(requirements);
            }
            if (mte instanceof ThreeRingCollider collider && map != null) {
                CheckRecipeResult required = collider.checkRingRequirements(map, recipe);
                if (!required.wasSuccessful()) return Reason.machine(required);
            }
            if (mte instanceof SuperBlastSmelter smelter && map != null) {
                CheckRecipeResult result = smelter.checkSmeltingRequirements(map, recipe);
                if ("insufficient_heat".equals(result.getID()))
                    return Reason.heat(recipe.mSpecialValue, smelter.getHeatingCapacity());
                if (!result.wasSuccessful()) return Reason.machine(result);
                continue;
            }
            Reason r = check(mte, recipe.mEUt, recipe);
            if (r != null) return r;
        }
        return null;
    }

    /** Power only (the assembly line: its recipes come from data sticks, not from processing logic). */
    public static Reason whyNotPower(List<IMetaTileEntity> machines, Class<?> machineClass, long eut) {
        for (IMetaTileEntity mte : machines) {
            if (!machineClass.isInstance(mte)) continue;
            Reason r = check(mte, eut, null);
            if (r != null) return r;
        }
        return null;
    }

    private static Reason check(IMetaTileEntity mte, long eut, GTRecipe recipe) {
        try {
            if (mte instanceof MTEBasicMachine basic) {
                // A single block runs recipes up to its own voltage.
                long have = GTValues.V[Math.min(basic.mTier, GTValues.V.length - 1)];
                if (eut > have) return Reason.power(eut, have, 1);
                return recipe == null ? null : SingleBlockConditions.check(basic, recipe);
            }
            if (!(mte instanceof MTEMultiBlockBase multi)) return null;
            ProcessingLogic logic = LOGIC == null ? null : (ProcessingLogic) LOGIC.get(multi);
            // Only query public power facts and known read-only validators. Running the controller's processing
            // setup on a live logic instance can mutate recipes and other controller state.
            long voltage = multi.getAverageInputVoltage();
            long amps = multi.getMaxInputAmps();
            long power = multi.getMaxInputEu();
            if (voltage > 0 && amps > 0 && power > 0 && canReadEuModifier(logic)) {
                // The workshop's processing logic only refreshes its module discount when a recipe starts.
                double modifier = multi instanceof IntegratedAssembler assembler ? assembler.getEUtMultiplier()
                    : logic == null || EU_MODIFIER == null ? 1 : EU_MODIFIER.getDouble(logic);
                long need = (long) Math.ceil(eut * (modifier > 0 ? modifier : 1));
                if (need > power) return Reason.power(need, voltage, amps);
            }
            if (logic == null || recipe == null || VALIDATE == null || !ReadOnlyRecipeCheck.mayAsk(logic)) return null;
            CheckRecipeResult result = (CheckRecipeResult) VALIDATE.invoke(logic, recipe);
            if (result == null || result.wasSuccessful()) return null;
            if ("insufficient_heat".equals(result.getID())) {
                int heat = heatOf(multi);
                if (heat >= 0) return Reason.heat(recipe.mSpecialValue, heat);
            }
            return Reason.machine(result);
        } catch (Throwable t) {
            // A machine that can't be asked outside its own tick: say nothing rather than something wrong.
            GTNeverReset.LOG.debug("Machine limit check failed for {}: {}", mte.getClass(), t.toString());
            return null;
        }
    }

    private static boolean canReadEuModifier(ProcessingLogic logic) throws IllegalAccessException {
        // A supplier belongs to the running machine and is not necessarily read-only.
        return logic == null || EU_MOD_SUPPLIER == null || EU_MOD_SUPPLIER.get(logic) == null;
    }

    /**
     * The heat the machine works with, as it computed it (coils plus its own bonuses, e.g. +100 K per voltage tier
     * above MV for the blast furnace); -1 if it keeps it under another name.
     */
    private static int heatOf(MTEMultiBlockBase multi) {
        Field f = HEAT_FIELDS.computeIfAbsent(multi.getClass(), MachineLimits::findHeatField);
        if (f == NO_FIELD) return -1;
        try {
            Object v = f.get(multi);
            return v instanceof Number num ? num.intValue() : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Heat field per machine class, found once ({@link #NO_FIELD} if it has none). */
    private static final java.util.Map<Class<?>, Field> HEAT_FIELDS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Field NO_FIELD = field(MachineLimits.class, "noHeatField");
    /** Sentinel for {@link #NO_FIELD}: a field of our own, so the cache never depends on GT's names. */
    @SuppressWarnings("unused")
    private static int noHeatField;

    private static Field findHeatField(Class<?> type) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                String n = f.getName()
                    .toLowerCase();
                if (!n.contains("heatingcapacity") && !n.equals("mheat") && !n.equals("heat")) continue;
                Class<?> t = f.getType();
                if (t != int.class && t != long.class && t != short.class) continue; // a number, not a flag
                try {
                    f.setAccessible(true);
                    return f;
                } catch (Throwable ignored) {}
            }
        }
        return NO_FIELD;
    }

    private static Method method(Class<?> owner, String name, Class<?>... params) {
        try {
            Method m = owner.getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Why it can't run, as text the client shows in the player's language. */
    public static final class Reason {

        /** "pr:" + chat JSON of our own message, or "gt:" + GT result id + "|" + its NBT (binary, Base64). */
        public final String wire;

        private Reason(String wire) {
            this.wire = wire;
        }

        static Reason power(long need, long voltage, long amps) {
            IChatComponent c = new ChatComponentTranslation(
                // #tr gtnr.terminal.routing.power
                // # Insufficient power. Recipe needs %s EU/t (%s). Machine supplies %s EU/packet (%s) × %s A.
                // # zh_CN 功率不足。配方需要 %s EU/t（%s），机器提供 %s EU/包（%s）× %s A。
                "gtnr.terminal.routing.power",
                num(need),
                tierName(need),
                num(voltage),
                tierName(voltage),
                num(amps));
            return ours(c);
        }

        private static String num(long n) {
            return String.format(java.util.Locale.ROOT, "%,d", n)
                .replace(',', ' ');
        }

        private static String tierName(long eut) {
            int t = Math.max(0, Math.min(GTUtility.getTier(eut), GTValues.VN.length - 1));
            return GTValues.VN[t];
        }

        static Reason heat(int need, int have) {
            // #tr gtnr.terminal.routing.heat
            // # Insufficient heat. The recipe needs %s K and the machine has %s K.
            // # zh_CN 热量不足。配方需要 %s K，机器可提供 %s K。
            return ours(new ChatComponentTranslation("gtnr.terminal.routing.heat", num(need), num(have)));
        }

        static Reason machine(CheckRecipeResult result) {
            return new Reason(
                "gt:" + result.getID() + "|" + encode(result.writeToNBT(new net.minecraft.nbt.NBTTagCompound())));
        }

        /** NBT as Base64 of its binary form: survives the trip exactly, unlike its text form. */
        private static String encode(net.minecraft.nbt.NBTTagCompound nbt) {
            try {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                net.minecraft.nbt.CompressedStreamTools.write(nbt, new java.io.DataOutputStream(bytes));
                return java.util.Base64.getEncoder()
                    .encodeToString(bytes.toByteArray());
            } catch (Throwable t) {
                return "";
            }
        }

        public static Reason ours(IChatComponent c) {
            return new Reason("pr:" + IChatComponent.Serializer.func_150696_a(c));
        }
    }
}
