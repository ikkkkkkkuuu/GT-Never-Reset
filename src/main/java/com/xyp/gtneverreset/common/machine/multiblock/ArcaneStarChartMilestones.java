package com.xyp.gtneverreset.common.machine.multiblock;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants.NBT;

import gtneioreplugin.plugin.block.BlockDimensionDisplay;

public final class ArcaneStarChartMilestones {

    public static final int FORMATION_POINTS = 2;
    public static final int FUEL_RECOVERY_PERCENT = 20;
    public static final int ENRICHMENT_PERCENT = 10;
    public static final int MAX_RECIPE_DIMENSION_TIER = 10;

    private static final int THREAD_SLOTS = 8;
    private static final int LEGACY_PARALLEL_RANK = 6;
    private static final String NBT_TREE_ACTIVATED = "treeActivated";
    private static final String NBT_RECIPE_DIMENSION_TIER = "recipeDimensionTier";
    private static final long[] RECIPE_DIMENSION_THRESHOLDS = { 0, 1, 16, 64, 256, 512, 4_096, 32_768, 262_144,
        1_048_576, 4_194_304 };
    private static final Milestone[] MILESTONES = Milestone.values();
    private static final Upgrade[] UPGRADES = Upgrade.values();
    private static final Ability[] ABILITIES = Ability.values();

    private final Set<String> surveyedDimensions = new LinkedHashSet<>();
    private final EnumSet<Ability> abilities = EnumSet.noneOf(Ability.class);
    private final int[] ranks = new int[UPGRADES.length];
    private final String[] pendingDimensions = new String[THREAD_SLOTS];
    private BigInteger energySpent = BigInteger.ZERO;
    private int recipeDimensionTier;
    private boolean formationReward;
    private boolean treeActivated;
    private boolean legacy;

    public static long minimumSimulationsForDimensionTier(int tier) {
        return RECIPE_DIMENSION_THRESHOLDS[tier];
    }

    public boolean hasFormationReward() {
        return formationReward;
    }

    boolean isTreeActivated() {
        return treeActivated;
    }

    boolean canActivateTree() {
        return formationReward && !treeActivated;
    }

    boolean activateTree() {
        if (!canActivateTree()) return false;
        treeActivated = true;
        return true;
    }

    int recipeDimensionTier() {
        return recipeDimensionTier;
    }

    boolean canUnlockRecipeDimensionTier(int tier, long completedParallels) {
        return treeActivated && tier == recipeDimensionTier + 1
            && tier <= MAX_RECIPE_DIMENSION_TIER
            && completedParallels >= minimumSimulationsForDimensionTier(tier);
    }

    boolean unlockRecipeDimensionTier(int tier, long completedParallels) {
        if (!canUnlockRecipeDimensionTier(tier, completedParallels)) return false;
        recipeDimensionTier = tier;
        return true;
    }

    public int points(long completedParallels) {
        int earned = formationReward ? FORMATION_POINTS : 0;
        for (Milestone milestone : MILESTONES) {
            int level = milestone.level(progress(milestone, completedParallels));
            earned += level * (level + 1) / 2;
        }
        int spent = 0;
        for (Upgrade upgrade : UPGRADES) {
            spent += upgradeCost(upgrade, rank(upgrade));
        }
        for (Ability ability : abilities) spent += ability.cost();
        if (legacy) {
            spent -= upgradeCost(Upgrade.THREADS, Upgrade.THREADS.maxRank())
                + upgradeCost(Upgrade.PARALLEL, LEGACY_PARALLEL_RANK)
                + upgradeCost(Upgrade.OVERCLOCK, Upgrade.OVERCLOCK.maxRank());
        }
        return Math.max(0, earned - spent);
    }

    public BigInteger progress(Milestone milestone, long completedParallels) {
        return switch (milestone) {
            case PARALLELS -> BigInteger.valueOf(Math.max(0, completedParallels));
            case DIMENSIONS -> BigInteger.valueOf(surveyedDimensions.size());
            case ENERGY -> energySpent;
        };
    }

    public int rank(Upgrade upgrade) {
        return ranks[upgrade.ordinal()];
    }

    boolean canPurchase(Upgrade upgrade, int targetRank, long completedParallels) {
        int currentRank = rank(upgrade);
        if (!treeActivated || targetRank != currentRank + 1
            || targetRank > upgrade.maxRank()
            || points(completedParallels) < upgrade.cost(currentRank)) return false;

        return rank(Upgrade.THREADS) > 0 && rank(Upgrade.PARALLEL) > 0
            || currentRank == 0 && (upgrade == Upgrade.THREADS || upgrade == Upgrade.PARALLEL);
    }

    boolean purchase(Upgrade upgrade, int targetRank, long completedParallels) {
        if (!canPurchase(upgrade, targetRank, completedParallels)) return false;

        ranks[upgrade.ordinal()] = targetRank;
        return true;
    }

    boolean hasAbility(Ability ability) {
        return abilities.contains(ability);
    }

    boolean canPurchaseAbility(Ability ability, long completedParallels) {
        if (!treeActivated || hasAbility(ability) || points(completedParallels) < ability.cost()) return false;
        Upgrade prerequisite = ability.prerequisiteUpgrade();
        return prerequisite == null ? hasAbility(ability.prerequisiteAbility())
            : rank(prerequisite) >= ability.prerequisiteRank();
    }

    boolean purchaseAbility(Ability ability, long completedParallels) {
        return canPurchaseAbility(ability, completedParallels) && abilities.add(ability);
    }

    boolean recordFormation() {
        if (formationReward) return false;

        formationReward = true;
        return true;
    }

    void migrateLegacy() {
        legacy = true;
        treeActivated = true;
        ranks[Upgrade.THREADS.ordinal()] = Upgrade.THREADS.maxRank();
        ranks[Upgrade.PARALLEL.ordinal()] = Math.max(rank(Upgrade.PARALLEL), LEGACY_PARALLEL_RANK);
        ranks[Upgrade.OVERCLOCK.ordinal()] = Upgrade.OVERCLOCK.maxRank();
    }

    boolean hasSurveyedDimension(String dimension) {
        return surveyedDimensions.contains(dimension);
    }

    boolean hasPendingDimension(String dimension) {
        if (dimension == null) return false;
        for (String pending : pendingDimensions) {
            if (dimension.equals(pending)) return true;
        }
        return false;
    }

    void retainPendingDimensions(int threadMask) {
        for (int thread = 0; thread < pendingDimensions.length; thread++) {
            if ((threadMask & 1 << thread) == 0) pendingDimensions[thread] = null;
        }
    }

    void recordStart(int thread, BigInteger cost, String dimension) {
        if (thread < 0 || thread >= pendingDimensions.length) return;

        if (cost.signum() > 0) energySpent = energySpent.add(cost);
        pendingDimensions[thread] = dimension == null || dimension.isEmpty() ? null : dimension;
    }

    void recordDelivery(int thread) {
        if (thread < 0 || thread >= pendingDimensions.length) return;

        String dimension = pendingDimensions[thread];
        if (dimension != null) {
            surveyedDimensions.add(dimension);
            pendingDimensions[thread] = null;
        }
    }

    NBTTagCompound save(boolean includePending) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setByteArray("energy", energySpent.toByteArray());
        tag.setBoolean("formationReward", formationReward);
        tag.setBoolean(NBT_TREE_ACTIVATED, treeActivated);
        tag.setInteger(NBT_RECIPE_DIMENSION_TIER, recipeDimensionTier);
        tag.setBoolean("legacy", legacy);

        NBTTagList dimensionsTag = new NBTTagList();
        for (String dimension : surveyedDimensions) {
            dimensionsTag.appendTag(new NBTTagString(dimension));
        }
        tag.setTag("dimensions", dimensionsTag);

        NBTTagCompound ranksTag = new NBTTagCompound();
        for (Upgrade upgrade : UPGRADES) {
            ranksTag.setInteger(upgrade.name(), rank(upgrade));
        }
        tag.setTag("ranks", ranksTag);

        NBTTagCompound abilitiesTag = new NBTTagCompound();
        for (Ability ability : abilities) abilitiesTag.setBoolean(ability.name(), true);
        tag.setTag("abilities", abilitiesTag);

        if (includePending) {
            NBTTagList pendingTag = new NBTTagList();
            for (String dimension : pendingDimensions) {
                pendingTag.appendTag(new NBTTagString(dimension == null ? "" : dimension));
            }
            tag.setTag("pending", pendingTag);
        }
        return tag;
    }

    void load(NBTTagCompound tag) {
        formationReward = tag.getBoolean("formationReward");
        legacy = tag.getBoolean("legacy");
        byte[] savedEnergy = tag.getByteArray("energy");
        energySpent = savedEnergy.length == 0 ? BigInteger.ZERO : new BigInteger(savedEnergy).max(BigInteger.ZERO);

        boolean hasSavedRecipeTier = tag.hasKey(NBT_RECIPE_DIMENSION_TIER, NBT.TAG_ANY_NUMERIC);
        recipeDimensionTier = Math
            .max(0, Math.min(MAX_RECIPE_DIMENSION_TIER, tag.getInteger(NBT_RECIPE_DIMENSION_TIER)));
        surveyedDimensions.clear();
        NBTTagList dimensionsTag = tag.getTagList("dimensions", NBT.TAG_STRING);
        for (int i = 0; i < dimensionsTag.tagCount(); i++) {
            String dimension = dimensionsTag.getStringTagAt(i);
            if (dimension.isEmpty()) continue;
            surveyedDimensions.add(dimension);
            if (!hasSavedRecipeTier && Block.getBlockFromName(dimension) instanceof BlockDimensionDisplay display) {
                // Completed dimensions from an older save establish previously available tiers.
                recipeDimensionTier = (int) Math
                    .max(recipeDimensionTier, Math.min(MAX_RECIPE_DIMENSION_TIER, display.getDimensionRocketTier()));
            }
        }

        NBTTagCompound ranksTag = tag.getCompoundTag("ranks");
        for (Upgrade upgrade : UPGRADES) {
            ranks[upgrade.ordinal()] = Math.max(0, Math.min(upgrade.maxRank(), ranksTag.getInteger(upgrade.name())));
        }
        treeActivated = tag.hasKey(NBT_TREE_ACTIVATED) ? tag.getBoolean(NBT_TREE_ACTIVATED)
            : Arrays.stream(ranks)
                .anyMatch(rank -> rank > 0);
        if (legacy) migrateLegacy();

        abilities.clear();
        NBTTagCompound abilitiesTag = tag.getCompoundTag("abilities");
        for (Ability ability : ABILITIES) {
            if (abilitiesTag.getBoolean(ability.name())) abilities.add(ability);
        }

        Arrays.fill(pendingDimensions, null);
        NBTTagList pendingTag = tag.getTagList("pending", NBT.TAG_STRING);
        for (int i = 0; i < pendingTag.tagCount() && i < pendingDimensions.length; i++) {
            String dimension = pendingTag.getStringTagAt(i);
            if (!dimension.isEmpty()) pendingDimensions[i] = dimension;
        }
    }

    private static int upgradeCost(Upgrade upgrade, int rank) {
        int cost = 0;
        for (int i = 0; i < rank; i++) {
            cost += upgrade.cost(i);
        }
        return cost;
    }

    public enum Milestone {

        PARALLELS(1, 64, 512, 4_096, 32_768, 262_144, 1_048_576, 4_194_304),
        DIMENSIONS(1, 3, 6, 10, 20, 30),
        ENERGY(BigInteger.TEN.pow(12), BigInteger.TEN.pow(14), BigInteger.TEN.pow(16), BigInteger.TEN.pow(18),
            BigInteger.TEN.pow(20), BigInteger.TEN.pow(22));

        private final BigInteger[] thresholds;

        Milestone(long... thresholds) {
            this(
                Arrays.stream(thresholds)
                    .mapToObj(BigInteger::valueOf)
                    .toArray(BigInteger[]::new));
        }

        Milestone(BigInteger... thresholds) {
            this.thresholds = thresholds;
        }

        public int level(BigInteger progress) {
            int level = 0;
            while (level < thresholds.length && progress.compareTo(thresholds[level]) >= 0) {
                level++;
            }
            return level;
        }

        public int maxLevel() {
            return thresholds.length;
        }

        public BigInteger nextThreshold(int level) {
            return thresholds[Math.max(0, Math.min(level, thresholds.length - 1))];
        }
    }

    public enum Ability {

        SURVEY_PRIORITY(1, Upgrade.THREADS, 2),
        SURVEY_DISTRIBUTION(2, SURVEY_PRIORITY),
        HYDROGEN_RECOVERY(1, Upgrade.EFFICIENCY, 3),
        HELIUM_RECOVERY(2, HYDROGEN_RECOVERY),
        ITEM_ENRICHMENT(2, Upgrade.PARALLEL, 2),
        FLUID_ENRICHMENT(2, ITEM_ENRICHMENT);

        private final int cost;
        private final Upgrade prerequisiteUpgrade;
        private final int prerequisiteRank;
        private final Ability prerequisiteAbility;

        Ability(int cost, Upgrade upgrade, int rank) {
            this.cost = cost;
            prerequisiteUpgrade = upgrade;
            prerequisiteRank = rank;
            prerequisiteAbility = null;
        }

        Ability(int cost, Ability ability) {
            this.cost = cost;
            prerequisiteUpgrade = null;
            prerequisiteRank = 0;
            prerequisiteAbility = ability;
        }

        public int cost() {
            return cost;
        }

        public Upgrade prerequisiteUpgrade() {
            return prerequisiteUpgrade;
        }

        public int prerequisiteRank() {
            return prerequisiteRank;
        }

        public Ability prerequisiteAbility() {
            return prerequisiteAbility;
        }
    }

    public enum Upgrade {

        THREADS(new int[] { 0, 1, 2, 3, 4, 5, 6, 7, 8 }, 1, 1, 2, 2, 3, 3, 4, 4),
        PARALLEL(new int[] { 0, 1, 4, 16, 64, 256, 1_024, 4_096, 16_384 }, 1, 1, 2, 2, 3, 4, 5, 6),
        SPEED(new int[] { 0, 10, 20, 30, 40 }, 1, 2, 3, 4),
        EFFICIENCY(new int[] { 0, 5, 10, 15 }, 1, 2, 3),
        OVERCLOCK(new int[] { 0, 6, 12, 18, 24 }, 1, 2, 3, 4);

        private final int[] values;
        private final int[] costs;

        Upgrade(int[] values, int... costs) {
            this.values = values;
            this.costs = costs;
        }

        public int value(int rank) {
            return values[Math.max(0, Math.min(rank, maxRank()))];
        }

        public int maxRank() {
            return costs.length;
        }

        public int cost(int currentRank) {
            return currentRank >= 0 && currentRank < maxRank() ? costs[currentRank] : 0;
        }
    }
}
