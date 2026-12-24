package com.xyp.gtneverreset.common.machine.multiblock;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;

import java.math.BigInteger;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants.NBT;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OrbitalMoltenRecipes;

public final class OrbitalRingMilestones {

    private static final Milestone[] MILESTONES = Milestone.values();
    private static final Upgrade[] UPGRADES = Upgrade.values();

    private final Set<String> metals = new HashSet<>();
    private final EnumMap<Upgrade, Integer> ranks = new EnumMap<>(Upgrade.class);
    private BigInteger volume = BigInteger.ZERO;
    private BigInteger energy = BigInteger.ZERO;

    void recordEnergy(BigInteger amount) {
        energy = energy.add(amount);
    }

    void recordCompletion(RecipeThreadOutputs outputs) {
        outputs.visitOutputs((item, count) -> {}, (id, amount) -> {
            var fluid = id.getFluidStack()
                .getFluid();
            if (!OrbitalMoltenRecipes.isMetal(fluid)) return;
            volume = volume.add(amount);
            metals.add(fluid.getName());
        });
    }

    public BigInteger progress(Milestone milestone) {
        return switch (milestone) {
            case VOLUME -> volume;
            case METALS -> BigInteger.valueOf(metals.size());
            case ENERGY -> energy;
        };
    }

    public int rank(Upgrade upgrade) {
        return ranks.getOrDefault(upgrade, 0);
    }

    public int value(Upgrade upgrade) {
        return upgrade.value(rank(upgrade));
    }

    public int points() {
        int points = 0;
        for (Milestone milestone : MILESTONES) points += milestone.earned(progress(milestone));
        for (Upgrade upgrade : UPGRADES) points -= cumulative(rank(upgrade));
        return Math.max(0, points);
    }

    private static int cumulative(int rank) {
        return rank * (rank + 1) / 2;
    }

    boolean purchase(Upgrade upgrade, int next) {
        if (next != rank(upgrade) + 1 || next > upgrade.maxRank() || points() < next) return false;
        if (upgrade.parent != null && rank(upgrade.parent) < Upgrade.BRANCH_RANK) return false;
        ranks.put(upgrade, next);
        return true;
    }

    NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setByteArray("volume", volume.toByteArray());
        tag.setByteArray("energy", energy.toByteArray());
        NBTTagList types = new NBTTagList();
        for (String metal : metals) types.appendTag(new NBTTagString(metal));
        tag.setTag("metals", types);
        for (Upgrade upgrade : UPGRADES) tag.setInteger(upgrade.name(), rank(upgrade));
        return tag;
    }

    void load(NBTTagCompound tag) {
        volume = readCounter(tag, "volume");
        energy = readCounter(tag, "energy");
        metals.clear();
        NBTTagList types = tag.getTagList("metals", NBT.TAG_STRING);
        for (int i = 0; i < types.tagCount(); i++) metals.add(types.getStringTagAt(i));
        ranks.clear();
        for (Upgrade upgrade : UPGRADES) {
            int rank = tag.getInteger(upgrade.name());
            if (rank > 0) ranks.put(upgrade, Math.min(rank, upgrade.maxRank()));
        }
    }

    private static BigInteger readCounter(NBTTagCompound tag, String key) {
        byte[] value = tag.getByteArray(key);
        return value.length == 0 ? BigInteger.ZERO : new BigInteger(value).max(BigInteger.ZERO);
    }

    // Level n earns n points. The three tracks together fund every upgrade exactly once.
    public enum Milestone {

        VOLUME(9, INGOTS, 32),
        METALS(6, 1, 2),
        ENERGY(9, 1_000_000, 100);

        private final BigInteger[] thresholds;

        Milestone(int levels, int first, int factor) {
            thresholds = new BigInteger[levels];
            thresholds[0] = BigInteger.valueOf(first);
            for (int i = 1; i < levels; i++) thresholds[i] = thresholds[i - 1].multiply(BigInteger.valueOf(factor));
        }

        public int earned(BigInteger progress) {
            return cumulative(level(progress));
        }

        public int level(BigInteger progress) {
            int level = 0;
            while (level < thresholds.length && progress.compareTo(thresholds[level]) >= 0) level++;
            return level;
        }

        public int maxLevel() {
            return thresholds.length;
        }

        public BigInteger threshold(int level) {
            return thresholds[level - 1];
        }
    }

    public enum Upgrade {

        THREADS(null, 8, 16, 32, 64, 128, 256, 512, 1_024, 2_000),
        SPEED(THREADS, 32, 36, 40, 44, 48),
        HEAT(null, 0, 450, 900, 1_350, 1_800),
        EFFICIENCY(HEAT, 60, 55, 50, 45, 40),
        PARALLELS(null, 16, 32, 64, 128, 256, 512, 1_024, 2_048, 4_096, 6_400);

        public static final int BRANCH_RANK = 2;
        public final Upgrade parent;
        private final int[] values;

        Upgrade(Upgrade parent, int... values) {
            this.parent = parent;
            this.values = values;
        }

        public int maxRank() {
            return values.length - 1;
        }

        public int value(int rank) {
            return values[rank];
        }

        public int maximum() {
            return value(maxRank());
        }
    }
}
