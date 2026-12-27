package com.xyp.gtneverreset.common.projector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.alignment.constructable.IMultiblockInfoContainer;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.compat.bloodmagic.BloodRitualAdapter;
import com.xyp.gtneverreset.compat.bloodmagic.BloodRitualAdapter.Ritual;
import com.xyp.gtneverreset.compat.forestry.AlvearyAdapter;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import it.unimi.dsi.fastutil.ints.IntArrayList;

/** External controllers and their locally registered structure definitions. */
final class ProjectorControllers {

    static final int EXTERNAL = 1 << 30;
    private static final Map<Integer, ItemStack> ITEMS = new HashMap<>();
    private static final Map<Class<?>, Integer> TILES = new HashMap<>();
    private static final Map<String, Integer> NAMES = new HashMap<>();
    private static final Set<Integer> COLLISIONS = new HashSet<>();
    private static final String RITUAL_TAG = "GTNRRitual";
    private static final Map<Integer, Ritual> RITUALS = new HashMap<>();
    private static final Map<String, Integer> RITUAL_IDS = new HashMap<>();
    private static int enchantingCore = -1;
    private static int infusionMatrix = -1;
    private static int alveary = -1;
    private static Block hint, plainFlower, luminousFlower, functional;
    private static ProjectorStructure.Choice flowerPalette;

    static {
        if (ModList.Forestry.isModLoaded()) {
            ItemStack plain = AlvearyAdapter.plain();
            if (plain != null) alveary = register(plain);
        }
        if (ModList.Thaumcraft.isModLoaded()) {
            ItemStack matrix = InfusionAltarAdapter.matrix();
            register(InfusionAltarAdapter.matrixType(), matrix);
            infusionMatrix = match(matrix);
        }
        for (String type : IMultiblockInfoContainer.MULTIBLOCK_MAP.keySet()) {
            try {
                index(
                    Class.forName(type, false, ProjectorControllers.class.getClassLoader())
                        .asSubclass(TileEntity.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                GTNeverReset.LOG.debug("Skipping unsupported StructureLib anchor {}", type, e);
            }
        }
        if (ModList.BloodMagic.isModLoaded()) indexRituals();
    }

    private ProjectorControllers() {}

    private static void indexRituals() {
        for (Ritual ritual : BloodRitualAdapter.rituals()) {
            // A master stone is shared by every ritual. IDs must not depend on registration order or locale.
            int id = EXTERNAL | (ritual.identifier()
                .hashCode() & (EXTERNAL - 1));
            if (COLLISIONS.contains(id)) continue;
            if (ITEMS.containsKey(id)) {
                // Keep any pre-existing StructureLib controller and reject ambiguous ritual pairs.
                Ritual previous = RITUALS.remove(id);
                if (previous != null) {
                    RITUAL_IDS.remove(previous.key());
                    ITEMS.remove(id);
                }
                COLLISIONS.add(id);
                GTNeverReset.LOG.warn("Ambiguous projector ritual id for {}", ritual.key());
                continue;
            }
            ITEMS.put(id, new ItemStack(BloodRitualAdapter.master()));
            RITUALS.put(id, ritual);
            RITUAL_IDS.put(ritual.key(), id);
        }
    }

    static Ritual ritual(int id) {
        return RITUALS.get(id);
    }

    static int ritualId(String key) {
        return RITUAL_IDS.getOrDefault(key, 0);
    }

    static boolean masterStone(ItemStack stack) {
        return !RITUALS.isEmpty() && stack != null
            && stack.getItem() == Item.getItemFromBlock(BloodRitualAdapter.master());
    }

    private static void index(Class<? extends TileEntity> type) throws ReflectiveOperationException {
        if (TILES.containsKey(type)) return;
        TileEntity probe = type.getDeclaredConstructor()
            .newInstance();
        if (type.getName()
            .startsWith("mods.railcraft.") && !available(probe)) return;
        ProjectorSimulationWorld scene = new ProjectorSimulationWorld();
        probe.setWorldObj(scene);
        probe.yCoord = scene.controllerHeight;
        IMultiblockInfoContainer<TileEntity> info = IMultiblockInfoContainer.get(type);
        info.construct(new ItemStack(StructureLibAPI.getDefaultHologramItem()), false, probe, ExtendedFacing.DEFAULT);
        if (!type.isInstance(scene.getTileEntity(0, scene.controllerHeight, 0))) return;
        Block anchor = scene.getBlock(0, scene.controllerHeight, 0);
        int meta = scene.getBlockMetadata(0, scene.controllerHeight, 0);
        Item item = Item.getItemFromBlock(anchor);
        if (!(item instanceof ItemBlock)) return;
        ItemStack stack = new ItemStack(
            item,
            1,
            ProjectorStructure.damageOf(scene, anchor, meta, 0, scene.controllerHeight, 0));
        register(type, stack);
    }

    private static int register(ItemStack stack) {
        String key = ProjectorPlan.blockKey(stack);
        // Numeric block ids depend on the world. Persist a stable identifier in the existing plan field instead.
        int id = EXTERNAL | (key.hashCode() & (EXTERNAL - 1));
        if (COLLISIONS.contains(id)) return 0;
        if (ITEMS.containsKey(id)) {
            COLLISIONS.add(id);
            ITEMS.remove(id);
            GTNeverReset.LOG.warn("Ambiguous StructureLib projector anchor {}. Both definitions are disabled.", key);
            return 0;
        }
        ITEMS.put(id, stack);
        NAMES.put(key, id);
        return id;
    }

    private static void register(Class<? extends TileEntity> type, ItemStack stack) {
        int id = register(stack);
        if (id == 0) return;
        TILES.put(type, id);
        if (type.getName()
            .equals("vazkii.botania.common.block.tile.TileEnchanter")) {
            enchantingCore = id;
            hint = GameRegistry.findBlock("Botania", "flower_structurelib");
            plainFlower = GameRegistry.findBlock("Botania", "flower");
            luminousFlower = GameRegistry.findBlock("Botania", "shinyFlower");
            functional = GameRegistry.findBlock("Botania", "specialFlower");
            if (plainFlower == null || hint == null) return;
            var palette = new java.util.ArrayList<ItemStack>();
            for (int dye = 0; dye < 16; dye++) {
                palette.add(new ItemStack(plainFlower, 1, dye));
                if (luminousFlower != null) palette.add(new ItemStack(luminousFlower, 1, dye));
            }
            flowerPalette = ProjectorStructure.Choice.of(palette.get(0), palette, false, null, new int[0]);
        }
    }

    private static boolean available(TileEntity machine) throws ReflectiveOperationException {
        Object kind = machine.getClass()
            .getMethod("getMachineType")
            .invoke(machine);
        return kind != null && Boolean.TRUE.equals(
            kind.getClass()
                .getMethod("isAvaliable")
                .invoke(kind));
    }

    static void append(IntArrayList ids) {
        ITEMS.keySet()
            .stream()
            .sorted()
            .forEach(id -> ids.add(id.intValue()));
    }

    static boolean known(int id) {
        return ITEMS.containsKey(id);
    }

    static boolean isInfusion(int id) {
        return id == infusionMatrix && known(id);
    }

    static boolean isAlveary(int id) {
        return id == alveary && known(id);
    }

    static boolean isAlveary(TileEntity tile) {
        return isAlveary(alveary) && AlvearyAdapter.component(tile);
    }

    static boolean isInfusion(TileEntity tile) {
        return tile != null && isInfusion(TILES.getOrDefault(tile.getClass(), 0));
    }

    static ItemStack stack(int id) {
        ItemStack value = ITEMS.get(id);
        if (value == null) return null;
        ItemStack icon = value.copy();
        Ritual ritual = ritual(id);
        if (ritual != null) {
            icon.setStackDisplayName(ritual.name());
            icon.getTagCompound()
                .setString(RITUAL_TAG, ritual.key());
        }
        return icon;
    }

    static int match(ItemStack stack) {
        if (isAlveary(alveary) && AlvearyAdapter.componentItem(stack)) return alveary;
        if (masterStone(stack)) return stack.hasTagCompound() ? ritualId(
            stack.getTagCompound()
                .getString(RITUAL_TAG))
            : 0;
        int id = NAMES.getOrDefault(ProjectorPlan.blockKey(stack), 0);
        return known(id) ? id : 0;
    }

    static int match(TileEntity tile) {
        if (isAlveary(tile)) return alveary;
        int id = TILES.getOrDefault(tile.getClass(), 0);
        if (known(id)) return id;
        var match = identifyRitual(tile);
        return match == null ? 0 : ritualId(match.key());
    }

    static BloodRitualAdapter.Match identifyRitual(TileEntity tile) {
        return RITUALS.isEmpty() || tile == null ? null : BloodRitualAdapter.identify(tile);
    }

    static void normalize(ProjectorSimulationWorld world, TileEntity anchor) {
        if (match(anchor) != enchantingCore) return;
        // The player activates the lapis core after assembly. Never give out the generated controller.
        if (hint != null && plainFlower != null) {
            for (long pos : world.positions.toLongArray()) {
                int x = ProjectorPlan.unpackA(pos), y = ProjectorPlan.unpackB(pos), z = ProjectorPlan.unpackC(pos);
                if (world.getBlock(x, y, z) == hint) world.setBlock(x, y, z, plainFlower, 0, 2);
            }
        }
        world.setBlock(0, world.controllerHeight, 0, Blocks.lapis_block, 0, 2);
    }

    static ProjectorStructure.Choice flowers(int id, Block marker) {
        return id == enchantingCore && marker == hint ? flowerPalette : null;
    }

    static boolean installed(int id, World world, int x, int y, int z, Block expected, Block actual, boolean remove) {
        if (id != enchantingCore) return false;
        if (expected == Blocks.lapis_block) {
            TileEntity core = world.getTileEntity(x, y, z);
            return core != null && match(core) == id;
        }
        if (expected != plainFlower && expected != luminousFlower) return false;
        return actual == plainFlower || actual == luminousFlower || !remove && actual == functional;
    }
}
